package com.myankey.ime

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.PopupWindow
import android.widget.Space
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

enum class KeyboardMode {
    MYANGLISH,
    MYANMAR_UNICODE,
    ENGLISH
}

private enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK
}

private enum class ActivePanel {
    KEYS,
    NUMPAD,
    EDIT,
    EMOJI,
    CLIPBOARD
}

class BurmeseKeyboardService : InputMethodService() {

    companion object {
        const val PREFS_NAME = "myankey_prefs"
        const val PREF_HAPTIC = "pref_haptic"
        const val PREF_SOUND = "pref_sound"
        const val PREF_NUMBER_ROW = "pref_number_row"
        const val PREF_SPACE_AFTER_CHIP = "pref_space_after_chip"
        const val PREF_KEY_POPUP = "pref_key_popup"
        const val PREF_AUTO_CAP = "pref_auto_cap"
        const val PREF_DOUBLE_SPACE_PERIOD = "pref_double_space_period"
        const val PREF_SWIPE_TYPING = "pref_swipe_typing"
        const val PREF_USE_WALLPAPER = "pref_use_wallpaper"
        const val PREF_THEME = "pref_theme"
        const val PREF_HEIGHT = "pref_height"
        const val PREF_ONE_HANDED = "pref_one_handed"
        const val WALLPAPER_FILENAME = "keyboard_wallpaper.jpg"
        private const val PREF_RECENT_EMOJIS = "pref_recent_emojis"
    }

    private var mode: KeyboardMode = KeyboardMode.MYANGLISH
    private var shiftState: ShiftState = ShiftState.OFF
    private var isSymbolMode: Boolean = false
    private var symbolPage: Int = 0
    private var activePanel: ActivePanel = ActivePanel.KEYS
    private var selectedEmojiTab: Int = 1 // 0 = recent, 1..5 = categories
    private var lastShiftTapTime: Long = 0L
    private var lastSpaceTapTime: Long = 0L
    private var isEditSelecting: Boolean = false

    private val composingBuffer = StringBuilder()
    private var lastCommittedWord: String = ""
    private var lastUndoRaw: String = ""
    private var lastUndoCommittedText: String = ""
    private var lastSwipeAlternatives: List<String> = emptyList()
    private var lastSwipeCommittedLen: Int = 0
    private var isPasswordInput: Boolean = false

    private var hapticEnabled: Boolean = true
    private var soundEnabled: Boolean = false
    private var numberRowEnabled: Boolean = true
    private var spaceAfterChipEnabled: Boolean = false
    private var keyPopupEnabled: Boolean = true
    private var autoCapEnabled: Boolean = true
    private var doubleSpacePeriodEnabled: Boolean = true
    private var swipeTypingEnabled: Boolean = true
    private var useWallpaper: Boolean = false
    private var themeKey: String = "auto"
    private var heightKey: String = "normal"
    private var oneHandedMode: String = "off"

    private lateinit var themeColors: KeyboardThemeColors
    private lateinit var prefs: SharedPreferences
    private lateinit var clipboardStore: ClipboardStore
    private var clipboardManager: ClipboardManager? = null
    private var audioManager: AudioManager? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var learningRepo: UserLearningRepository

    private val handler = Handler(Looper.getMainLooper())
    private var isBackspaceHeld = false
    private var isWordDeleteHeld = false

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (!isBackspaceHeld || isWordDeleteHeld) return
            handleBackspace(fromRepeat = true)
            handler.postDelayed(this, 55L)
        }
    }

    private val wordDeleteRepeatRunnable = object : Runnable {
        override fun run() {
            if (!isWordDeleteHeld) return
            deleteWordBeforeCursor()
            handler.postDelayed(this, 140L)
        }
    }

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentPrimaryClip()
        if (::clipboardPanel.isInitialized && activePanel == ActivePanel.CLIPBOARD) {
            renderClipboardList()
        }
    }

    private var keyPopupWindow: PopupWindow? = null
    private var popupCard: LinearLayout? = null
    private var popupPrimary: TextView? = null
    private var popupHint: TextView? = null

    private lateinit var rootView: View
    private lateinit var wallpaperBg: ImageView
    private lateinit var rootBg: LinearLayout
    private lateinit var railLeft: LinearLayout
    private lateinit var railRight: LinearLayout
    private lateinit var btnExpandFromLeft: ImageButton
    private lateinit var btnSwitchToLeft: ImageButton
    private lateinit var btnExpandFromRight: ImageButton
    private lateinit var btnSwitchToRight: ImageButton
    private lateinit var swipeContainer: SwipeKeyboardContainer
    private lateinit var keysContainer: LinearLayout
    private lateinit var numpadPanel: LinearLayout
    private lateinit var editPanel: LinearLayout
    private lateinit var emojiPanel: LinearLayout
    private lateinit var emojiTabs: LinearLayout
    private lateinit var emojiGrid: LinearLayout
    private lateinit var btnEmojiClose: TextView
    private lateinit var btnEmojiBackspace: ImageButton
    private lateinit var clipboardPanel: LinearLayout
    private lateinit var clipboardList: LinearLayout
    private lateinit var txtClipTitle: TextView
    private lateinit var btnClipClear: TextView
    private lateinit var btnClipClose: TextView

    private lateinit var rowNumbers: LinearLayout
    private lateinit var row1: LinearLayout
    private lateinit var row2: LinearLayout
    private lateinit var row3: LinearLayout
    private lateinit var rowBottom: LinearLayout
    private lateinit var toolbarActions: LinearLayout
    private lateinit var btnEmojiPanel: ImageButton
    private lateinit var btnClipboardPanel: ImageButton
    private lateinit var btnEditPanel: ImageButton
    private lateinit var btnVoiceInput: ImageButton
    private lateinit var btnOneHanded: ImageButton

    private lateinit var candidateContainer: LinearLayout
    private var candidateSearch: Job? = null
    private var lastTransliteration: Pair<String, List<PhoneticCandidate>>? = null
    private var visibleChipCount = 0
    private var englishSelectionActive = false
    private lateinit var modeBadge: TextView
    private lateinit var btnShift: FrameLayout
    private lateinit var imgShift: ImageView
    private lateinit var txtShift: TextView
    private lateinit var btnSymbols: TextView
    private lateinit var btnGlobe: ImageButton
    private lateinit var btnComma: TextView
    private lateinit var btnSpace: TextView
    private lateinit var btnPeriod: TextView
    private lateinit var btnEnter: ImageButton
    private lateinit var btnBackspace: ImageButton
    private lateinit var row2LeftSpacer: Space
    private lateinit var row2RightSpacer: Space
    private lateinit var keySemi: TextView
    private lateinit var keyDot: TextView

    // Numpad & Edit panel controls
    private lateinit var numDot: TextView
    private lateinit var numDash: TextView
    private lateinit var numAbc: TextView
    private lateinit var numSpace: ImageButton
    private lateinit var numBackspace: ImageButton
    private lateinit var numEnter: ImageButton
    private lateinit var btnEditSelectToggle: TextView
    private lateinit var btnEditClose: TextView
    private lateinit var btnEditSelectAll: TextView
    private lateinit var btnEditCut: TextView
    private lateinit var btnEditCopy: TextView
    private lateinit var btnEditPaste: TextView
    private lateinit var btnEditHome: TextView
    private lateinit var btnEditEnd: TextView
    private lateinit var btnEditUp: ImageButton
    private lateinit var btnEditDown: ImageButton
    private lateinit var btnEditLeft: ImageButton
    private lateinit var btnEditRight: ImageButton
    private lateinit var btnEditBackspace: ImageButton

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        clipboardStore = ClipboardStore(applicationContext)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        loadPreferences()

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipChangedListener)
        captureCurrentPrimaryClip()

        learningRepo = UserLearningRepository(UserLearningDatabase.getInstance(applicationContext))
        serviceScope.launch {
            withContext(Dispatchers.IO) {
                learningRepo.loadInitialCache()
            }
            if (::candidateContainer.isInitialized) {
                updateCandidates()
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        keyPopupWindow?.dismiss()
        clipboardManager?.removePrimaryClipChangedListener(clipChangedListener)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun loadPreferences() {
        hapticEnabled = prefs.getBoolean(PREF_HAPTIC, true)
        soundEnabled = prefs.getBoolean(PREF_SOUND, false)
        numberRowEnabled = prefs.getBoolean(PREF_NUMBER_ROW, true)
        spaceAfterChipEnabled = prefs.getBoolean(PREF_SPACE_AFTER_CHIP, false)
        keyPopupEnabled = prefs.getBoolean(PREF_KEY_POPUP, true)
        autoCapEnabled = prefs.getBoolean(PREF_AUTO_CAP, true)
        doubleSpacePeriodEnabled = prefs.getBoolean(PREF_DOUBLE_SPACE_PERIOD, true)
        swipeTypingEnabled = prefs.getBoolean(PREF_SWIPE_TYPING, true)
        useWallpaper = prefs.getBoolean(PREF_USE_WALLPAPER, false)
        themeKey = prefs.getString(PREF_THEME, "auto") ?: "auto"
        heightKey = prefs.getString(PREF_HEIGHT, "normal") ?: "normal"
        oneHandedMode = prefs.getString(PREF_ONE_HANDED, "off") ?: "off"
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        ).toInt()
    }

    private fun dpF(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }

    private fun performKeyFeedback(view: View, soundEffect: Int = AudioManager.FX_KEYPRESS_STANDARD) {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (soundEnabled) {
            audioManager?.playSoundEffect(soundEffect, -1f)
        }
    }

    private fun captureCurrentPrimaryClip() {
        try {
            val clip: ClipData? = clipboardManager?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(this)?.toString()
                if (!text.isNullOrBlank() && text.length <= 2000) {
                    clipboardStore.addClip(text)
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onCreateInputView(): View {
        rootView = layoutInflater.inflate(R.layout.keyboard_view, null)
        wallpaperBg = rootView.findViewById(R.id.wallpaper_bg)
        rootBg = rootView.findViewById(R.id.keyboard_root_bg)
        railLeft = rootView.findViewById(R.id.rail_left)
        railRight = rootView.findViewById(R.id.rail_right)
        btnExpandFromLeft = rootView.findViewById(R.id.btn_expand_from_left)
        btnSwitchToLeft = rootView.findViewById(R.id.btn_switch_to_left)
        btnExpandFromRight = rootView.findViewById(R.id.btn_expand_from_right)
        btnSwitchToRight = rootView.findViewById(R.id.btn_switch_to_right)

        swipeContainer = rootView.findViewById(R.id.swipe_container)
        keysContainer = rootView.findViewById(R.id.keys_container)
        numpadPanel = rootView.findViewById(R.id.numpad_panel)
        editPanel = rootView.findViewById(R.id.edit_panel)
        emojiPanel = rootView.findViewById(R.id.emoji_panel)
        emojiTabs = rootView.findViewById(R.id.emoji_tabs)
        emojiGrid = rootView.findViewById(R.id.emoji_grid)
        btnEmojiClose = rootView.findViewById(R.id.btn_emoji_close)
        btnEmojiBackspace = rootView.findViewById(R.id.btn_emoji_backspace)

        clipboardPanel = rootView.findViewById(R.id.clipboard_panel)
        clipboardList = rootView.findViewById(R.id.clipboard_list)
        txtClipTitle = rootView.findViewById(R.id.txt_clip_title)
        btnClipClear = rootView.findViewById(R.id.btn_clip_clear)
        btnClipClose = rootView.findViewById(R.id.btn_clip_close)

        rowNumbers = rootView.findViewById(R.id.row_numbers)
        row1 = rootView.findViewById(R.id.row_1)
        row2 = rootView.findViewById(R.id.row_2)
        row3 = rootView.findViewById(R.id.row_3)
        rowBottom = rootView.findViewById(R.id.row_bottom)
        toolbarActions = rootView.findViewById(R.id.toolbar_actions)
        btnEmojiPanel = rootView.findViewById(R.id.btn_emoji_panel)
        btnClipboardPanel = rootView.findViewById(R.id.btn_clipboard_panel)
        btnEditPanel = rootView.findViewById(R.id.btn_edit_panel)
        btnVoiceInput = rootView.findViewById(R.id.btn_voice_input)
        btnOneHanded = rootView.findViewById(R.id.btn_one_handed)

        candidateContainer = rootView.findViewById(R.id.candidate_container)
        modeBadge = rootView.findViewById(R.id.mode_indicator)
        btnShift = rootView.findViewById(R.id.btn_shift)
        imgShift = rootView.findViewById(R.id.img_shift)
        txtShift = rootView.findViewById(R.id.txt_shift)
        btnSymbols = rootView.findViewById(R.id.btn_symbols)
        btnGlobe = rootView.findViewById(R.id.btn_globe)
        btnComma = rootView.findViewById(R.id.btn_comma)
        btnSpace = rootView.findViewById(R.id.btn_space)
        btnPeriod = rootView.findViewById(R.id.btn_period)
        btnEnter = rootView.findViewById(R.id.btn_enter)
        btnBackspace = rootView.findViewById(R.id.btn_backspace)
        row2LeftSpacer = rootView.findViewById(R.id.row2_left_spacer)
        row2RightSpacer = rootView.findViewById(R.id.row2_right_spacer)
        keySemi = rootView.findViewById(R.id.key_semi)
        keyDot = rootView.findViewById(R.id.key_dot)

        numDot = rootView.findViewById(R.id.num_dot)
        numDash = rootView.findViewById(R.id.num_dash)
        numAbc = rootView.findViewById(R.id.num_abc)
        numSpace = rootView.findViewById(R.id.num_space)
        numBackspace = rootView.findViewById(R.id.num_backspace)
        numEnter = rootView.findViewById(R.id.num_enter)

        btnEditSelectToggle = rootView.findViewById(R.id.btn_edit_select_toggle)
        btnEditClose = rootView.findViewById(R.id.btn_edit_close)
        btnEditSelectAll = rootView.findViewById(R.id.btn_edit_select_all)
        btnEditCut = rootView.findViewById(R.id.btn_edit_cut)
        btnEditCopy = rootView.findViewById(R.id.btn_edit_copy)
        btnEditPaste = rootView.findViewById(R.id.btn_edit_paste)
        btnEditHome = rootView.findViewById(R.id.btn_edit_home)
        btnEditEnd = rootView.findViewById(R.id.btn_edit_end)
        btnEditUp = rootView.findViewById(R.id.btn_edit_up)
        btnEditDown = rootView.findViewById(R.id.btn_edit_down)
        btnEditLeft = rootView.findViewById(R.id.btn_edit_left)
        btnEditRight = rootView.findViewById(R.id.btn_edit_right)
        btnEditBackspace = rootView.findViewById(R.id.btn_edit_backspace)

        initPopupWindow()

        modeBadge.setOnClickListener {
            performKeyFeedback(it)
            showLanguageMenu(it)
        }

        btnGlobe.setOnClickListener {
            performKeyFeedback(it)
            showLanguageMenu(it)
        }
        btnGlobe.setOnLongClickListener {
            performKeyFeedback(it)
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
            true
        }

        btnEmojiPanel.setOnClickListener {
            performKeyFeedback(it)
            togglePanel(if (activePanel == ActivePanel.EMOJI) ActivePanel.KEYS else ActivePanel.EMOJI)
        }
        btnEmojiClose.setOnClickListener {
            performKeyFeedback(it)
            togglePanel(ActivePanel.KEYS)
        }
        btnEmojiBackspace.setOnClickListener {
            performKeyFeedback(it, AudioManager.FX_KEYPRESS_DELETE)
            handleBackspace(fromRepeat = false)
        }

        btnClipboardPanel.setOnClickListener {
            performKeyFeedback(it)
            captureCurrentPrimaryClip()
            togglePanel(if (activePanel == ActivePanel.CLIPBOARD) ActivePanel.KEYS else ActivePanel.CLIPBOARD)
        }
        btnClipClose.setOnClickListener {
            performKeyFeedback(it)
            togglePanel(ActivePanel.KEYS)
        }
        btnClipClear.setOnClickListener {
            performKeyFeedback(it)
            clipboardStore.clearUnpinned()
            renderClipboardList()
        }

        btnEditPanel.setOnClickListener {
            performKeyFeedback(it)
            isEditSelecting = false
            togglePanel(if (activePanel == ActivePanel.EDIT) ActivePanel.KEYS else ActivePanel.EDIT)
        }

        btnVoiceInput.setOnClickListener {
            performKeyFeedback(it)
            launchVoiceInput()
        }

        btnOneHanded.setOnClickListener {
            performKeyFeedback(it)
            val next = when (oneHandedMode) {
                "off" -> "right"
                "right" -> "left"
                else -> "off"
            }
            setOneHandedMode(next)
        }
        btnExpandFromLeft.setOnClickListener {
            performKeyFeedback(it)
            setOneHandedMode("off")
        }
        btnExpandFromRight.setOnClickListener {
            performKeyFeedback(it)
            setOneHandedMode("off")
        }
        btnSwitchToLeft.setOnClickListener {
            performKeyFeedback(it)
            setOneHandedMode("left")
        }
        btnSwitchToRight.setOnClickListener {
            performKeyFeedback(it)
            setOneHandedMode("right")
        }

        btnSymbols.setOnClickListener {
            performKeyFeedback(it)
            activePanel = ActivePanel.KEYS
            isSymbolMode = !isSymbolMode
            symbolPage = 0
            shiftState = ShiftState.OFF
            updatePanelVisibility()
            updateModeUi()
        }

        setupBackspaceGestures(btnBackspace)
        setupSpacebarGestures()
        wireNumpadPanel()
        wireEditPanel()

        btnEnter.setOnClickListener {
            performKeyFeedback(it, AudioManager.FX_KEYPRESS_RETURN)
            handleEnter()
        }
        btnComma.setOnClickListener {
            performKeyFeedback(it)
            onCharacterKey(btnComma.text.toString())
        }
        btnPeriod.setOnClickListener {
            performKeyFeedback(it)
            onCharacterKey(btnPeriod.text.toString())
        }
        btnPeriod.setOnLongClickListener {
            performKeyFeedback(it)
            onCharacterKey("?")
            true
        }

        swipeContainer.onSwipeCompleted = { keys ->
            handleSwipeInput(keys)
        }

        wireLetterKeys()
        applyVisualSettings()
        updateModeUi()
        updateEnterKey(currentInputEditorInfo)
        updateCandidates()
        return rootView
    }

    private fun handleSwipeInput(keys: List<Char>) {
        val ic = currentInputConnection ?: return
        val decoded = SwipeDecoder.decode(keys, mode)
        if (decoded.isEmpty()) return

        commitComposingIfNeeded()
        val top = decoded.first()
        val out = "$top "
        ic.commitText(out, 1)
        lastSwipeAlternatives = decoded
        lastSwipeCommittedLen = out.length
        lastCommittedWord = top
        lastUndoRaw = keys.joinToString("")
        lastUndoCommittedText = out

        if (!isPasswordInput) {
            serviceScope.launch(Dispatchers.IO) {
                learningRepo.recordSelection("", top, keys.joinToString(""))
            }
        }
        updateCandidates()
    }

    private fun wireNumpadPanel() {
        val numIds = listOf(
            R.id.num_1 to "1", R.id.num_2 to "2", R.id.num_3 to "3",
            R.id.num_4 to "4", R.id.num_5 to "5", R.id.num_6 to "6",
            R.id.num_7 to "7", R.id.num_8 to "8", R.id.num_9 to "9",
            R.id.num_0 to "0"
        )
        for ((id, digit) in numIds) {
            rootView.findViewById<TextView>(id)?.setOnClickListener {
                performKeyFeedback(it)
                currentInputConnection?.commitText(digit, 1)
            }
        }
        numDash.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.commitText(numDash.text.toString(), 1)
        }
        numDot.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.commitText(numDot.text.toString(), 1)
        }
        numSpace.setOnClickListener {
            performKeyFeedback(it, AudioManager.FX_KEYPRESS_SPACEBAR)
            currentInputConnection?.commitText(" ", 1)
        }
        setupBackspaceGestures(numBackspace)
        numAbc.setOnClickListener {
            performKeyFeedback(it)
            togglePanel(ActivePanel.KEYS)
        }
        numEnter.setOnClickListener {
            performKeyFeedback(it, AudioManager.FX_KEYPRESS_RETURN)
            handleEnter()
        }
    }

    private fun wireEditPanel() {
        btnEditClose.setOnClickListener {
            performKeyFeedback(it)
            isEditSelecting = false
            togglePanel(ActivePanel.KEYS)
        }
        btnEditSelectAll.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        }
        btnEditCut.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.cut)
        }
        btnEditCopy.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.copy)
        }
        btnEditPaste.setOnClickListener {
            performKeyFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.paste)
        }
        btnEditSelectToggle.setOnClickListener {
            performKeyFeedback(it)
            isEditSelecting = !isEditSelecting
            updateEditSelectVisual()
        }
        btnEditLeft.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_DPAD_LEFT)
        }
        btnEditRight.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        btnEditUp.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_DPAD_UP)
        }
        btnEditDown.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_DPAD_DOWN)
        }
        btnEditHome.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_MOVE_HOME)
        }
        btnEditEnd.setOnClickListener {
            performKeyFeedback(it)
            sendCursorMove(KeyEvent.KEYCODE_MOVE_END)
        }
        setupBackspaceGestures(btnEditBackspace)
    }

    private fun sendCursorMove(keyCode: Int) {
        val ic = currentInputConnection ?: return
        if (isEditSelecting) {
            val now = android.os.SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, KeyEvent.META_SHIFT_ON))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, KeyEvent.META_SHIFT_ON))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0))
        } else {
            sendDownUpKeyEvents(keyCode)
        }
    }

    private fun updateEditSelectVisual() {
        if (!::themeColors.isInitialized || !::btnEditSelectToggle.isInitialized) return
        val radius = dpF(6f)
        if (isEditSelecting) {
            btnEditSelectToggle.background = ThemePalette.makeKeyDrawable(
                themeColors.actionFace, themeColors.actionShadow, themeColors.actionPressed, radius, dp(2.5f)
            )
            btnEditSelectToggle.setTextColor(themeColors.actionText)
        } else {
            btnEditSelectToggle.background = ThemePalette.makeKeyDrawable(
                themeColors.modifierFace, themeColors.modifierShadow, themeColors.modifierPressed, radius, dp(2.5f)
            )
            btnEditSelectToggle.setTextColor(themeColors.modifierText)
        }
    }

    private fun initPopupWindow() {
        val view = layoutInflater.inflate(R.layout.key_popup, null)
        popupCard = view.findViewById(R.id.popup_card)
        popupPrimary = view.findViewById(R.id.popup_primary)
        popupHint = view.findViewById(R.id.popup_hint)
        keyPopupWindow = PopupWindow(
            view,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isTouchable = false
            isClippingEnabled = false
        }
    }

    private fun showKeyPopup(anchor: View, primary: String, hint: String?) {
        if (!keyPopupEnabled) return
        val popup = keyPopupWindow ?: return
        val card = popupCard ?: return
        val tvPrimary = popupPrimary ?: return
        val tvHint = popupHint ?: return

        tvPrimary.text = primary
        tvPrimary.setTextColor(themeColors.popupText)
        if (!hint.isNullOrEmpty()) {
            tvHint.text = hint
            tvHint.setTextColor(themeColors.subText)
            tvHint.visibility = View.VISIBLE
        } else {
            tvHint.visibility = View.GONE
        }

        card.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(8f)
            setColor(themeColors.popupBg)
            setStroke(dp(1f), themeColors.popupBorder)
        }

        card.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupW = card.measuredWidth
        val popupH = card.measuredHeight
        val xOff = (anchor.width - popupW) / 2
        val yOff = -(anchor.height + popupH + dp(6f))

        if (popup.isShowing) {
            popup.update(anchor, xOff, yOff, -1, -1)
        } else if (anchor.windowToken != null) {
            popup.showAsDropDown(anchor, xOff, yOff)
        }
    }

    private fun dismissKeyPopup() {
        try {
            if (keyPopupWindow?.isShowing == true) {
                keyPopupWindow?.dismiss()
            }
        } catch (_: Exception) {
        }
    }

    private fun setOneHandedMode(newMode: String) {
        oneHandedMode = newMode
        prefs.edit().putString(PREF_ONE_HANDED, newMode).apply()
        applyVisualSettings()
    }

    private fun applyVisualSettings() {
        if (!::rootView.isInitialized) return
        val wallpaperFile = File(filesDir, WALLPAPER_FILENAME)
        val hasWallpaper = useWallpaper && wallpaperFile.exists()
        if (hasWallpaper) {
            val bmp = BitmapFactory.decodeFile(wallpaperFile.absolutePath)
            if (bmp != null) {
                wallpaperBg.setImageBitmap(bmp)
                wallpaperBg.visibility = View.VISIBLE
            } else {
                wallpaperBg.visibility = View.GONE
            }
        } else {
            wallpaperBg.visibility = View.GONE
        }

        themeColors = ThemePalette.resolve(this, themeKey, translucentForWallpaper = hasWallpaper && wallpaperBg.visibility == View.VISIBLE)
        val radius = dpF(6f)

        rootBg.setBackgroundColor(themeColors.background)
        swipeContainer.trailColor = themeColors.swipeTrail
        modeBadge.setTextColor(themeColors.badgeText)
        modeBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(12f)
            setColor(themeColors.badgeBg)
        }

        for (tb in listOf(btnEmojiPanel, btnClipboardPanel, btnEditPanel, btnVoiceInput, btnOneHanded)) {
            tb.setColorFilter(themeColors.subText)
        }
        txtClipTitle.setTextColor(themeColors.letterText)

        for (nm in numberMappings) {
            rootView.findViewById<TextView>(nm.viewId)?.let { tv ->
                tv.background = ThemePalette.makeKeyDrawable(
                    themeColors.letterFace,
                    themeColors.letterShadow,
                    themeColors.letterPressed,
                    radius, dp(2.5f)
                )
                tv.setTextColor(themeColors.numberText)
            }
        }

        for (m in keyMappings) {
            rootView.findViewById<TextView>(m.viewId)?.let { tv ->
                tv.background = ThemePalette.makeKeyDrawable(
                    themeColors.letterFace,
                    themeColors.letterShadow,
                    themeColors.letterPressed,
                    radius, dp(2.5f)
                )
                tv.setTextColor(themeColors.letterText)
            }
        }

        val numDigitIds = listOf(
            R.id.num_1, R.id.num_2, R.id.num_3,
            R.id.num_4, R.id.num_5, R.id.num_6,
            R.id.num_7, R.id.num_8, R.id.num_9, R.id.num_0
        )
        for (id in numDigitIds) {
            rootView.findViewById<TextView>(id)?.let { tv ->
                tv.background = ThemePalette.makeKeyDrawable(
                    themeColors.letterFace, themeColors.letterShadow, themeColors.letterPressed, radius, dp(2.5f)
                )
                tv.setTextColor(themeColors.letterText)
            }
        }

        btnSpace.background = ThemePalette.makeKeyDrawable(
            themeColors.letterFace,
            themeColors.letterShadow,
            themeColors.letterPressed,
            radius, dp(2.5f)
        )
        btnSpace.setTextColor(themeColors.subText)

        val modTextViews = listOf(
            btnSymbols, btnComma, btnPeriod, btnEmojiClose,
            numDash, numDot, numAbc,
            btnEditSelectAll, btnEditCut, btnEditCopy, btnEditPaste, btnEditHome, btnEditEnd
        )
        for (v in modTextViews) {
            v.background = ThemePalette.makeKeyDrawable(
                themeColors.modifierFace,
                themeColors.modifierShadow,
                themeColors.modifierPressed,
                radius, dp(2.5f)
            )
            v.setTextColor(themeColors.modifierText)
        }

        val letterEditArrows = listOf(btnEditUp, btnEditDown, btnEditLeft, btnEditRight)
        for (ib in letterEditArrows) {
            ib.background = ThemePalette.makeKeyDrawable(
                themeColors.letterFace, themeColors.letterShadow, themeColors.letterPressed, radius, dp(2.5f)
            )
            ib.setColorFilter(themeColors.letterText)
        }

        val modImageButtons = listOf(
            btnBackspace, btnEmojiBackspace, btnGlobe,
            btnExpandFromLeft, btnSwitchToLeft, btnExpandFromRight, btnSwitchToRight,
            numSpace, numBackspace, btnEditBackspace
        )
        for (ib in modImageButtons) {
            ib.background = ThemePalette.makeKeyDrawable(
                themeColors.modifierFace,
                themeColors.modifierShadow,
                themeColors.modifierPressed,
                radius, dp(2.5f)
            )
            ib.setColorFilter(themeColors.modifierText)
        }

        for (actBtn in listOf(btnEnter, numEnter)) {
            actBtn.background = ThemePalette.makeKeyDrawable(
                themeColors.actionFace,
                themeColors.actionShadow,
                themeColors.actionPressed,
                radius, dp(2.5f)
            )
            actBtn.setColorFilter(themeColors.actionText)
        }
        btnEditClose.background = ThemePalette.makeKeyDrawable(
            themeColors.actionFace, themeColors.actionShadow, themeColors.actionPressed, radius, dp(2.5f)
        )
        btnEditClose.setTextColor(themeColors.actionText)

        val rowHeightDp = when (heightKey) {
            "compact" -> 39f
            "tall" -> 53f
            else -> 46f
        }
        val numHeightDp = when (heightKey) {
            "compact" -> 33f
            "tall" -> 43f
            else -> 38f
        }
        val rowPx = dp(rowHeightDp)
        val numPx = dp(numHeightDp)
        rowNumbers.layoutParams = rowNumbers.layoutParams.apply { height = numPx }
        for (row in listOf(row1, row2, row3, rowBottom)) {
            row.layoutParams = row.layoutParams.apply { height = rowPx }
        }

        railLeft.visibility = if (oneHandedMode == "right") View.VISIBLE else View.GONE
        railRight.visibility = if (oneHandedMode == "left") View.VISIBLE else View.GONE

        updateShiftVisual()
        updateEditSelectVisual()
    }

    private fun togglePanel(target: ActivePanel) {
        activePanel = target
        updatePanelVisibility()
        updateSwipeState()
        if (target == ActivePanel.EMOJI) {
            renderEmojiTabs()
            renderEmojiGrid()
        } else if (target == ActivePanel.CLIPBOARD) {
            renderClipboardList()
        } else if (target == ActivePanel.EDIT) {
            updateEditSelectVisual()
        }
    }

    private fun updatePanelVisibility() {
        swipeContainer.visibility = if (activePanel == ActivePanel.KEYS) View.VISIBLE else View.GONE
        numpadPanel.visibility = if (activePanel == ActivePanel.NUMPAD) View.VISIBLE else View.GONE
        editPanel.visibility = if (activePanel == ActivePanel.EDIT) View.VISIBLE else View.GONE
        emojiPanel.visibility = if (activePanel == ActivePanel.EMOJI) View.VISIBLE else View.GONE
        clipboardPanel.visibility = if (activePanel == ActivePanel.CLIPBOARD) View.VISIBLE else View.GONE
    }

    private fun updateSwipeState() {
        swipeContainer.isSwipeEnabled = swipeTypingEnabled &&
            activePanel == ActivePanel.KEYS &&
            !isSymbolMode &&
            mode != KeyboardMode.MYANMAR_UNICODE
    }

    private fun getRecentEmojis(): List<String> {
        val raw = prefs.getString(PREF_RECENT_EMOJIS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    private fun recordRecentEmoji(emoji: String) {
        val current = getRecentEmojis().toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val trimmed = current.take(28).joinToString(",")
        prefs.edit().putString(PREF_RECENT_EMOJIS, trimmed).apply()
    }

    private fun renderEmojiTabs() {
        emojiTabs.removeAllViews()
        val tabIcons = listOf(
            R.drawable.ic_recent,
            R.drawable.ic_emoji,
            R.drawable.ic_hand,
            R.drawable.ic_heart,
            R.drawable.ic_food,
            R.drawable.ic_sparkles
        )
        tabIcons.forEachIndexed { idx, iconRes ->
            val tab = ImageView(this).apply {
                setImageResource(iconRes)
                scaleType = ImageView.ScaleType.CENTER
                setColorFilter(if (idx == selectedEmojiTab) themeColors.badgeText else themeColors.subText)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginEnd = dp(2f)
                }
                if (idx == selectedEmojiTab) {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpF(8f)
                        setColor(themeColors.badgeBg)
                    }
                }
                setOnClickListener {
                    performKeyFeedback(it)
                    selectedEmojiTab = idx
                    renderEmojiTabs()
                    renderEmojiGrid()
                }
            }
            emojiTabs.addView(tab)
        }
    }

    private fun renderEmojiGrid() {
        emojiGrid.removeAllViews()
        val emojis = if (selectedEmojiTab == 0) {
            val recent = getRecentEmojis()
            if (recent.isEmpty()) EmojiData.categories.first().emojis.take(14) else recent
        } else {
            EmojiData.categories.getOrNull(selectedEmojiTab - 1)?.emojis.orEmpty()
        }

        val cols = 7
        val rows = emojis.chunked(cols)
        for (rowList in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(42f)
                )
            }
            for (i in 0 until cols) {
                val emoji = rowList.getOrNull(i)
                val cell = TextView(this).apply {
                    text = emoji ?: ""
                    textSize = 22f
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    if (emoji != null) {
                        setOnClickListener {
                            performKeyFeedback(it)
                            commitEmoji(emoji)
                        }
                    }
                }
                rowLayout.addView(cell)
            }
            emojiGrid.addView(rowLayout)
        }
    }

    private fun commitEmoji(emoji: String) {
        val ic = currentInputConnection ?: return
        commitComposingIfNeeded()
        clearUndoState()
        ic.commitText(emoji, 1)
        recordRecentEmoji(emoji)
    }

    private fun renderClipboardList() {
        clipboardList.removeAllViews()
        val items = clipboardStore.getItems()
        if (items.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Clipboard is empty. Copy text to see it here."
                textSize = 13f
                setTextColor(themeColors.subText)
                setPadding(dp(12f), dp(24f), dp(12f), dp(24f))
                gravity = Gravity.CENTER
            }
            clipboardList.addView(empty)
            return
        }

        for (item in items) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ThemePalette.makePillDrawable(
                    themeColors.chipBg,
                    themeColors.chipPressed,
                    themeColors.chipBorder,
                    dpF(10f)
                )
                setPadding(dp(10f), dp(8f), dp(8f), dp(8f))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(6f)
                }
            }

            if (item.pinned) {
                val pinBadge = ImageView(this).apply {
                    setImageResource(R.drawable.ic_pin)
                    setColorFilter(themeColors.badgeText)
                    layoutParams = LinearLayout.LayoutParams(dp(16f), dp(16f)).apply {
                        marginEnd = dp(6f)
                    }
                }
                row.addView(pinBadge)
            }

            val textTv = TextView(this).apply {
                text = item.text
                textSize = 13.5f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(themeColors.chipText)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    performKeyFeedback(it)
                    pasteText(item.text)
                }
            }
            row.addView(textTv)

            if (ZawgyiConverter.isLikelyZawgyi(item.text)) {
                val zgBtn = TextView(this).apply {
                    text = "Z→U"
                    textSize = 11f
                    setTextColor(themeColors.badgeText)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpF(8f)
                        setColor(themeColors.badgeBg)
                    }
                    setPadding(dp(8f), dp(5f), dp(8f), dp(5f))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = dp(6f)
                    }
                    setOnClickListener {
                        performKeyFeedback(it)
                        pasteText(ZawgyiConverter.zg2uni(item.text))
                    }
                }
                row.addView(zgBtn)
            }

            val pinBtn = ImageButton(this).apply {
                setImageResource(R.drawable.ic_pin)
                setColorFilter(if (item.pinned) themeColors.badgeText else themeColors.subText)
                background = null
                setPadding(dp(8f), dp(6f), dp(6f), dp(6f))
                contentDescription = "Pin clip"
                setOnClickListener {
                    performKeyFeedback(it)
                    clipboardStore.togglePin(item.text)
                    renderClipboardList()
                }
            }
            row.addView(pinBtn)

            val delBtn = ImageButton(this).apply {
                setImageResource(R.drawable.ic_delete)
                setColorFilter(themeColors.subText)
                background = null
                setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
                contentDescription = "Delete clip"
                setOnClickListener {
                    performKeyFeedback(it)
                    clipboardStore.deleteItem(item.text)
                    renderClipboardList()
                }
            }
            row.addView(delBtn)

            clipboardList.addView(row)
        }
    }

    private fun pasteText(text: String) {
        val ic = currentInputConnection ?: return
        commitComposingIfNeeded()
        clearUndoState()
        ic.commitText(text, 1)
        togglePanel(ActivePanel.KEYS)
    }

    private fun launchVoiceInput() {
        commitComposingIfNeeded()
        clearUndoState()
        val lang = if (mode == KeyboardMode.ENGLISH) "en-US" else "my-MM"
        val intent = Intent(this, VoiceInputActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(VoiceInputActivity.EXTRA_LANG, lang)
        }
        startActivity(intent)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSpacebarGestures() {
        val touchSlopPx = dpF(10f)
        val stepPx = dpF(16f)
        var downX = 0f
        var lastStepX = 0f
        var isDraggingCursor = false

        btnSpace.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    downX = event.rawX
                    lastStepX = event.rawX
                    isDraggingCursor = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val totalDx = event.rawX - downX
                    if (!isDraggingCursor && abs(totalDx) > touchSlopPx) {
                        isDraggingCursor = true
                        commitComposingIfNeeded()
                        clearUndoState()
                        lastStepX = event.rawX
                    }
                    if (isDraggingCursor) {
                        val delta = event.rawX - lastStepX
                        if (abs(delta) >= stepPx) {
                            val steps = (delta / stepPx).toInt()
                            val keyCode = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                            for (i in 0 until abs(steps)) {
                                sendDownUpKeyEvents(keyCode)
                            }
                            if (hapticEnabled) {
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            lastStepX += steps * stepPx
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    if (!isDraggingCursor) {
                        performKeyFeedback(v, AudioManager.FX_KEYPRESS_SPACEBAR)
                        handleSpace()
                    }
                    isDraggingCursor = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    isDraggingCursor = false
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBackspaceGestures(targetView: View) {
        val swipeLeftThreshold = dpF(28f)
        var downX = 0f

        targetView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    downX = event.rawX
                    performKeyFeedback(v, AudioManager.FX_KEYPRESS_DELETE)
                    isBackspaceHeld = true
                    isWordDeleteHeld = false
                    handleBackspace(fromRepeat = false)
                    handler.removeCallbacks(backspaceRepeatRunnable)
                    handler.removeCallbacks(wordDeleteRepeatRunnable)
                    handler.postDelayed(backspaceRepeatRunnable, 380L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isWordDeleteHeld && (event.rawX - downX) < -swipeLeftThreshold) {
                        isWordDeleteHeld = true
                        handler.removeCallbacks(backspaceRepeatRunnable)
                        deleteWordBeforeCursor()
                        handler.postDelayed(wordDeleteRepeatRunnable, 180L)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    isBackspaceHeld = false
                    isWordDeleteHeld = false
                    handler.removeCallbacks(backspaceRepeatRunnable)
                    handler.removeCallbacks(wordDeleteRepeatRunnable)
                    true
                }
                else -> false
            }
        }
    }

    private fun deleteWordBeforeCursor() {
        val ic = currentInputConnection ?: return
        if (composingBuffer.isNotEmpty()) {
            composingBuffer.clear()
            ic.setComposingText("", 0)
            updateCandidates()
            return
        }
        val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
        if (before.isEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return
        }
        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
        val deleteCount = (before.length - idx).coerceAtLeast(1)
        ic.deleteSurroundingText(deleteCount, 0)
        if (hapticEnabled && ::btnBackspace.isInitialized) {
            btnBackspace.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        englishSelectionActive = attribute != null && attribute.initialSelStart != attribute.initialSelEnd
        composingBuffer.clear()
        lastCommittedWord = ""
        clearUndoState()
        isPasswordInput = isPasswordType(attribute)
        if (isPasswordInput && mode == KeyboardMode.MYANGLISH) {
            mode = KeyboardMode.ENGLISH
        }
        if (::candidateContainer.isInitialized) {
            updateCandidates()
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        loadPreferences()
        isPasswordInput = isPasswordType(info)
        isSymbolMode = false
        symbolPage = 0
        isEditSelecting = false
        activePanel = if (isNumericType(info)) ActivePanel.NUMPAD else ActivePanel.KEYS
        shiftState = ShiftState.OFF
        clearUndoState()
        if (isPasswordInput && mode == KeyboardMode.MYANGLISH) {
            mode = KeyboardMode.ENGLISH
        }

        serviceScope.launch(Dispatchers.IO) {
            learningRepo.refreshShortcuts()
        }

        if (::rootView.isInitialized) {
            applyVisualSettings()
            updatePanelVisibility()
            updateNumpadForInputType(info)
            updateModeUi()
            updateEnterKey(info)

            val pendingVoice = PendingVoiceResult.text
            if (!pendingVoice.isNullOrEmpty()) {
                PendingVoiceResult.text = null
                currentInputConnection?.commitText("$pendingVoice ", 1)
            }
            checkAutoCap()
            updateSwipeState()
            updateCandidates()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (composingBuffer.isNotEmpty() && candidatesStart == -1 && candidatesEnd == -1) {
            composingBuffer.clear()
            updateCandidates()
        } else if (mode == KeyboardMode.ENGLISH) {
            englishSelectionActive = newSelStart != newSelEnd
            if (!isPasswordInput && !isSymbolMode && activePanel == ActivePanel.KEYS &&
                (oldSelStart != newSelStart || oldSelEnd != newSelEnd)
            ) {
                updateCandidates()
            }
        }
    }

    private fun clearUndoState() {
        lastUndoRaw = ""
        lastUndoCommittedText = ""
        lastSwipeAlternatives = emptyList()
        lastSwipeCommittedLen = 0
    }

    private fun isNumericType(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        return inputClass == InputType.TYPE_CLASS_NUMBER ||
            inputClass == InputType.TYPE_CLASS_PHONE ||
            inputClass == InputType.TYPE_CLASS_DATETIME
    }

    private fun updateNumpadForInputType(info: EditorInfo?) {
        if (!::numDot.isInitialized) return
        val inputClass = info?.inputType?.and(InputType.TYPE_MASK_CLASS) ?: 0
        if (inputClass == InputType.TYPE_CLASS_PHONE) {
            numDash.text = "*"
            numDot.text = "#"
        } else {
            numDash.text = "-"
            numDot.text = "."
        }
    }

    private fun isPasswordType(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun checkAutoCap() {
        if (!autoCapEnabled || mode != KeyboardMode.ENGLISH || isSymbolMode || isPasswordInput) return
        if (shiftState == ShiftState.CAPS_LOCK) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(4, 0)?.toString() ?: ""
        val shouldCap = before.isEmpty() ||
            before.endsWith("\n") ||
            before.endsWith(". ") ||
            before.endsWith("! ") ||
            before.endsWith("? ")
        val target = if (shouldCap) ShiftState.SHIFTED else ShiftState.OFF
        if (shiftState != target) {
            shiftState = target
            updateShiftVisual()
            refreshKeyLabels()
        }
    }

    private fun showLanguageMenu(anchor: View) {
        val labels = mapOf(
            KeyboardMode.MYANGLISH to R.string.subtype_myanglish,
            KeyboardMode.MYANMAR_UNICODE to R.string.subtype_myanmar,
            KeyboardMode.ENGLISH to R.string.subtype_english
        )
        PopupMenu(this, anchor).apply {
            labels.forEach { (option, label) ->
                menu.add(0, option.ordinal, option.ordinal, label).apply {
                    isCheckable = true
                    isChecked = option == mode
                    isEnabled = !isPasswordInput || option != KeyboardMode.MYANGLISH
                }
            }
            setOnMenuItemClickListener { item ->
                switchLanguageMode(KeyboardMode.entries[item.itemId])
                true
            }
            show()
        }
    }

    private fun switchLanguageMode(newMode: KeyboardMode) {
        if (newMode == mode) return
        commitComposingIfNeeded()
        clearUndoState()
        activePanel = ActivePanel.KEYS
        isSymbolMode = false
        symbolPage = 0
        shiftState = ShiftState.OFF
        mode = newMode
        updatePanelVisibility()
        updateModeUi()
        checkAutoCap()
        updateSwipeState()
        updateCandidates()
    }

    private fun updateModeUi() {
        if (!::modeBadge.isInitialized) return
        rowNumbers.visibility = if (numberRowEnabled || isSymbolMode) View.VISIBLE else View.GONE

        modeBadge.text = when (mode) {
            KeyboardMode.MYANGLISH -> "MYANGLISH"
            KeyboardMode.MYANMAR_UNICODE -> "MY (UNI)"
            KeyboardMode.ENGLISH -> "EN"
        }
        btnSymbols.text = when {
            isSymbolMode && mode == KeyboardMode.MYANMAR_UNICODE -> "ကခ"
            isSymbolMode -> "ABC"
            mode == KeyboardMode.MYANMAR_UNICODE -> "၁၂၃"
            else -> "?123"
        }
        btnComma.text = if (mode == KeyboardMode.MYANMAR_UNICODE) "၊" else ","
        btnPeriod.text = if (mode == KeyboardMode.ENGLISH) "." else "။"
        btnSpace.text = when (mode) {
            KeyboardMode.MYANGLISH -> "Myanglish"
            KeyboardMode.MYANMAR_UNICODE -> "မြန်မာ (Unicode)"
            KeyboardMode.ENGLISH -> "English"
        }

        val showTenColumnLetters = isSymbolMode || mode == KeyboardMode.MYANMAR_UNICODE
        row2LeftSpacer.visibility = if (showTenColumnLetters) View.GONE else View.VISIBLE
        row2RightSpacer.visibility = if (showTenColumnLetters) View.GONE else View.VISIBLE
        keySemi.visibility = if (showTenColumnLetters) View.VISIBLE else View.GONE
        keyDot.visibility = if (showTenColumnLetters) View.VISIBLE else View.GONE

        val edgeWeight = if (showTenColumnLetters) 1.35f else 1.5f
        (btnShift.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.weight = edgeWeight
            btnShift.layoutParams = it
        }
        (btnBackspace.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.weight = edgeWeight
            btnBackspace.layoutParams = it
        }

        updateShiftVisual()
        refreshKeyLabels()
        updateSwipeState()
    }

    private fun updateShiftVisual() {
        if (!::themeColors.isInitialized) return
        val radius = dpF(6f)
        if (isSymbolMode) {
            imgShift.visibility = View.GONE
            txtShift.visibility = View.VISIBLE
            txtShift.text = if (symbolPage == 0) "=\\<" else "?123"
            txtShift.setTextColor(themeColors.modifierText)
            btnShift.background = ThemePalette.makeKeyDrawable(
                themeColors.modifierFace,
                themeColors.modifierShadow,
                themeColors.modifierPressed,
                radius, dp(2.5f)
            )
            return
        }

        txtShift.visibility = View.GONE
        imgShift.visibility = View.VISIBLE
        when (shiftState) {
            ShiftState.OFF -> {
                imgShift.setImageResource(R.drawable.ic_shift)
                imgShift.setColorFilter(themeColors.modifierText)
                btnShift.background = ThemePalette.makeKeyDrawable(
                    themeColors.modifierFace,
                    themeColors.modifierShadow,
                    themeColors.modifierPressed,
                    radius, dp(2.5f)
                )
            }
            ShiftState.SHIFTED -> {
                imgShift.setImageResource(R.drawable.ic_shift_filled)
                imgShift.setColorFilter(themeColors.actionText)
                btnShift.background = ThemePalette.makeKeyDrawable(
                    themeColors.actionFace,
                    themeColors.actionShadow,
                    themeColors.actionPressed,
                    radius, dp(2.5f)
                )
            }
            ShiftState.CAPS_LOCK -> {
                imgShift.setImageResource(R.drawable.ic_caps_lock)
                imgShift.setColorFilter(themeColors.actionText)
                btnShift.background = ThemePalette.makeKeyDrawable(
                    themeColors.actionFace,
                    themeColors.actionShadow,
                    themeColors.actionPressed,
                    radius, dp(2.5f)
                )
            }
        }
    }

    private fun updateEnterKey(info: EditorInfo?) {
        if (!::btnEnter.isInitialized) return
        val noActionFlag = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (noActionFlag) {
            btnEnter.setImageResource(R.drawable.ic_enter)
            numEnter.setImageResource(R.drawable.ic_enter)
            return
        }
        val iconRes = when (action) {
            EditorInfo.IME_ACTION_SEARCH -> R.drawable.ic_search
            EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> R.drawable.ic_arrow_forward
            EditorInfo.IME_ACTION_SEND -> R.drawable.ic_send
            EditorInfo.IME_ACTION_DONE -> R.drawable.ic_check
            else -> R.drawable.ic_enter
        }
        btnEnter.setImageResource(iconRes)
        numEnter.setImageResource(iconRes)
    }

    fun onCharacterKey(ch: String) {
        val ic = currentInputConnection ?: return
        clearUndoState()
        if (!isSymbolMode && mode == KeyboardMode.MYANGLISH && ch.length == 1 && ch[0].isLetter()) {
            composingBuffer.append(ch)
            ic.setComposingText(composingBuffer.toString(), 1)
            updateCandidates()
        } else {
            commitComposingIfNeeded()
            if (mode == KeyboardMode.MYANMAR_UNICODE && !isSymbolMode) {
                val before = ic.getTextBeforeCursor(8, 0)?.toString() ?: ""
                val edit = BurmeseUnicodeHelper.computeSmartInsert(before, ch)
                if (edit.deleteBeforeCount > 0) {
                    ic.deleteSurroundingText(edit.deleteBeforeCount, 0)
                }
                ic.commitText(edit.insertText, 1)
            } else {
                ic.commitText(ch, 1)
            }
            if (mode == KeyboardMode.ENGLISH && ch in listOf(".", "!", "?")) {
                // Keep shift ready after space
            } else if (mode == KeyboardMode.ENGLISH) {
                checkAutoCap()
            }
        }
    }

    private fun commitWordWithLearning(
        word: String,
        appendSpace: Boolean,
        rawInput: String = "",
        allowUndo: Boolean = false
    ) {
        val ic = currentInputConnection ?: return
        val out = if (appendSpace) "$word " else word
        ic.commitText(out, 1)

        if (allowUndo && rawInput.isNotEmpty() && word != rawInput) {
            lastUndoRaw = rawInput
            lastUndoCommittedText = out
        } else {
            clearUndoState()
        }

        val cleanWord = word.trim()
        val prev = lastCommittedWord
        lastCommittedWord = cleanWord
        if (!isPasswordInput && cleanWord.isNotEmpty()) {
            serviceScope.launch(Dispatchers.IO) {
                learningRepo.recordSelection(prev, cleanWord, rawInput)
            }
        }
        composingBuffer.clear()
        updateCandidates()
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        if (mode == KeyboardMode.MYANGLISH && composingBuffer.isNotEmpty()) {
            val raw = composingBuffer.toString()
            val ranked = getRankedCandidates(raw)
            val top = ranked.firstOrNull()?.text ?: raw
            commitWordWithLearning(top, appendSpace = true, rawInput = raw, allowUndo = true)
            return
        }

        clearUndoState()
        val now = System.currentTimeMillis()
        if (mode == KeyboardMode.ENGLISH && doubleSpacePeriodEnabled && (now - lastSpaceTapTime) < 450L) {
            val before = ic.getTextBeforeCursor(3, 0)?.toString() ?: ""
            if (before.length >= 2 && before.endsWith(" ") && before[before.length - 2].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTapTime = 0L
                checkAutoCap()
                return
            }
        }
        lastSpaceTapTime = now
        val finishedEnglishWord = if (mode == KeyboardMode.ENGLISH) englishCompletionPrefix() else null
        ic.commitText(" ", 1)
        if (mode == KeyboardMode.ENGLISH) {
            if (finishedEnglishWord != null) lastCommittedWord = finishedEnglishWord
            checkAutoCap()
        }
    }

    private fun handleBackspace(fromRepeat: Boolean = false) {
        val ic = currentInputConnection ?: return
        if (composingBuffer.isNotEmpty()) {
            composingBuffer.deleteCharAt(composingBuffer.length - 1)
            if (composingBuffer.isEmpty()) {
                ic.setComposingText("", 0)
            } else {
                ic.setComposingText(composingBuffer.toString(), 1)
            }
            updateCandidates()
            return
        }

        if (!fromRepeat && lastUndoRaw.isNotEmpty() && lastUndoCommittedText.isNotEmpty() && lastSwipeAlternatives.isEmpty()) {
            val before = ic.getTextBeforeCursor(lastUndoCommittedText.length, 0)?.toString()
            if (before == lastUndoCommittedText) {
                ic.deleteSurroundingText(lastUndoCommittedText.length, 0)
                composingBuffer.clear()
                composingBuffer.append(lastUndoRaw)
                ic.setComposingText(lastUndoRaw, 1)
                clearUndoState()
                updateCandidates()
                return
            }
        }
        clearUndoState()

        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        if (mode == KeyboardMode.ENGLISH) {
            checkAutoCap()
        }
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        commitComposingIfNeeded()
        clearUndoState()

        val info = currentInputEditorInfo
        val noActionFlag = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (!noActionFlag && action in listOf(
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE
            )
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
            if (mode == KeyboardMode.ENGLISH) {
                checkAutoCap()
            }
        }
        lastCommittedWord = ""
        updateCandidates()
    }

    private fun commitComposingIfNeeded() {
        if (composingBuffer.isNotEmpty()) {
            val raw = composingBuffer.toString()
            val ranked = getRankedCandidates(raw)
            val top = ranked.firstOrNull()?.text ?: raw
            commitWordWithLearning(top, appendSpace = false, rawInput = raw, allowUndo = false)
        }
    }

    private fun getRankedCandidates(
        raw: String,
        base: List<PhoneticCandidate> = lastTransliteration
            ?.takeIf { it.first == raw }?.second ?: MyanglishTransliterator.transliterate(raw)
    ): List<PhoneticCandidate> {
        val cleanRoman = MyanglishTransliterator.normalize(raw)
        val unigramCounts = learningRepo.cachedUnigrams
        val bigramCounts = learningRepo.cachedBigrams[lastCommittedWord].orEmpty()
        val mappingCounts = learningRepo.cachedMappings[cleanRoman].orEmpty()

        val merged = LinkedHashMap<String, PhoneticCandidate>()

        learningRepo.cachedShortcuts[raw.trim().lowercase()]?.let { expansion ->
            merged[expansion] = PhoneticCandidate(expansion, "Shortcut", 150)
        }

        for (cand in base) {
            val uBoost = (unigramCounts[cand.text] ?: 0) * 3
            val bBoost = (bigramCounts[cand.text] ?: 0) * 5
            val mBoost = (mappingCounts[cand.text] ?: 0) * 20
            val totalScore = cand.score +
                uBoost.coerceAtMost(24) +
                bBoost.coerceAtMost(20) +
                mBoost.coerceAtMost(60)
            merged[cand.text] = cand.copy(score = totalScore)
        }

        for ((myText, count) in mappingCounts) {
            if (!merged.containsKey(myText)) {
                merged[myText] = PhoneticCandidate(
                    text = myText,
                    note = "Learned",
                    score = 92 + (count * 20).coerceAtMost(60)
                )
            }
        }

        val keepEnglish = merged.values.firstOrNull { it.note == "Keep English" }
        val ranked = merged.values
            .filter { it.note != "Keep English" }
            .sortedByDescending { it.score }
            .take(6)
            .toMutableList()
        if (keepEnglish != null) {
            ranked.add(keepEnglish)
        }
        return ranked
    }

    private fun updateCandidates() {
        if (!::candidateContainer.isInitialized) return
        candidateSearch?.cancel()
        candidateSearch = null

        if (!isPasswordInput && mode == KeyboardMode.MYANGLISH && composingBuffer.isNotEmpty()) {
            val raw = composingBuffer.toString()
            val cached = lastTransliteration?.takeIf { it.first == raw }
            if (cached != null) {
                renderCandidates(raw, getRankedCandidates(raw, cached.second))
                return
            }

            toolbarActions.visibility = View.GONE
            for (index in 0 until candidateContainer.childCount) {
                candidateContainer.getChildAt(index).isEnabled = false
            }
            candidateSearch = serviceScope.launch {
                val base = withContext(Dispatchers.Default) { MyanglishTransliterator.transliterate(raw) }
                if (!isPasswordInput && mode == KeyboardMode.MYANGLISH && raw == composingBuffer.toString()) {
                    lastTransliteration = raw to base
                    renderCandidates(raw, getRankedCandidates(raw, base))
                }
            }
        } else {
            renderCandidates()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        candidateSearch?.cancel()
        candidateSearch = null
        super.onFinishInputView(finishingInput)
    }

    private fun englishCompletionPrefix(): String? {
        val inputType = currentInputEditorInfo?.inputType ?: return null
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT ||
            inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 || isPasswordInput || isSymbolMode ||
            activePanel != ActivePanel.KEYS || englishSelectionActive
        ) return null
        when (inputType and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER -> return null
        }

        val ic = currentInputConnection ?: return null
        val before: CharSequence
        val next: Char?
        val surrounding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ic.getSurroundingText(33, 1, 0)
        } else {
            null
        }
        if (surrounding != null) {
            if (surrounding.selectionStart != surrounding.selectionEnd) return null
            val text = surrounding.text
            before = text.subSequence(0, surrounding.selectionStart)
            next = text.getOrNull(surrounding.selectionEnd)
        } else {
            before = ic.getTextBeforeCursor(33, 0) ?: return null
            next = ic.getTextAfterCursor(1, 0)?.firstOrNull()
        }
        val prefix = EnglishDictionary.trailingPrefix(before) ?: return null
        return prefix.takeUnless { next != null && (next.isLetterOrDigit() || next in "_-'’@") }
    }

    private fun renderCandidates(raw: String? = null, candidates: List<PhoneticCandidate> = emptyList()) {
        visibleChipCount = 0
        if (isPasswordInput) {
            toolbarActions.visibility = View.GONE
            hideUnusedChips()
            return
        }

        if (lastSwipeAlternatives.size > 1 && composingBuffer.isEmpty()) {
            toolbarActions.visibility = View.GONE
            for (alt in lastSwipeAlternatives) {
                addSuggestionChip(alt) {
                    val ic = currentInputConnection ?: return@addSuggestionChip
                    if (lastSwipeCommittedLen > 0) {
                        ic.deleteSurroundingText(lastSwipeCommittedLen, 0)
                    }
                    val out = "$alt "
                    ic.commitText(out, 1)
                    lastCommittedWord = alt
                    lastSwipeCommittedLen = out.length
                    clearUndoState()
                    updateCandidates()
                }
            }
            hideUnusedChips()
            return
        }

        val englishPrefix = if (mode == KeyboardMode.ENGLISH) englishCompletionPrefix() else null
        val englishCompletions = englishPrefix?.let(EnglishDictionary::suggest).orEmpty()
        toolbarActions.visibility = if (raw != null || englishCompletions.isNotEmpty()) View.GONE else View.VISIBLE

        if (englishPrefix != null) {
            for (word in englishCompletions) {
                addSuggestionChip(word) {
                    val ic = currentInputConnection ?: return@addSuggestionChip
                    if (!ic.getSelectedText(0).isNullOrEmpty() || englishCompletionPrefix() != englishPrefix) {
                        updateCandidates()
                        return@addSuggestionChip
                    }
                    val suffix = word.substring(englishPrefix.length)
                    val out = if (spaceAfterChipEnabled) "$suffix " else suffix
                    if (ic.commitText(out, 1)) {
                        val previousWord = lastCommittedWord
                        lastCommittedWord = word
                        val options = currentInputEditorInfo?.imeOptions ?: 0
                        if (options and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0) {
                            serviceScope.launch(Dispatchers.IO) {
                                learningRepo.recordSelection(previousWord, word)
                            }
                        }
                        checkAutoCap()
                        updateCandidates()
                    }
                }
            }
        } else if (raw != null) {
            val emojiAdded = LinkedHashSet<String>()
            for (candidate in candidates) {
                val entry = MyanglishTransliterator.dictionaryEntry(candidate.text)
                val displayLabel = when {
                    candidate.note == "Keep English" -> "EN: ${candidate.text}"
                    entry != null -> "${candidate.text} · ${entry.englishMeaning} · ${entry.spelling}"
                    else -> candidate.text
                }
                addSuggestionChip(displayLabel) {
                    val appendSpace = spaceAfterChipEnabled || candidate.note == "Keep English"
                    commitWordWithLearning(
                        word = candidate.text,
                        appendSpace = appendSpace,
                        rawInput = raw,
                        allowUndo = true
                    )
                }
                if (emojiAdded.isEmpty() && candidate.note != "Keep English") {
                    EmojiData.suggestForText(candidate.text).forEach { emojiAdded.add(it) }
                }
            }
            EmojiData.suggestForText(raw).forEach { emojiAdded.add(it) }
            emojiAdded.take(2).forEach { emoji ->
                addSuggestionChip(emoji) {
                    commitComposingIfNeeded()
                    commitEmoji(emoji)
                }
            }
        } else {
            val nextWords = BigramPredictor.predictNext(
                prevWord = lastCommittedWord,
                mode = mode,
                learnedBigrams = learningRepo.cachedBigrams,
                learnedUnigrams = learningRepo.cachedUnigrams
            )
            for (word in nextWords) {
                addSuggestionChip(word) {
                    val appendSpace = spaceAfterChipEnabled || mode == KeyboardMode.ENGLISH
                    commitWordWithLearning(word, appendSpace = appendSpace)
                }
            }
            if (lastCommittedWord.isNotEmpty()) {
                EmojiData.suggestForText(lastCommittedWord).take(2).forEach { emoji ->
                    addSuggestionChip(emoji) {
                        commitEmoji(emoji)
                    }
                }
            }
        }
        hideUnusedChips()
    }

    private fun hideUnusedChips() {
        for (index in visibleChipCount until candidateContainer.childCount) {
            candidateContainer.getChildAt(index).apply {
                visibility = View.GONE
                setOnClickListener(null)
            }
        }
    }

    private fun addSuggestionChip(label: String, onClick: () -> Unit) {
        val chip = candidateContainer.getChildAt(visibleChipCount) as? TextView
            ?: TextView(this).apply {
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4f) }
                candidateContainer.addView(this)
            }
        visibleChipCount++
        if (chip.text.toString() != label) chip.text = label
        if (chip.tag != themeColors) {
            chip.tag = themeColors
            chip.setTextColor(themeColors.chipText)
            chip.background = ThemePalette.makePillDrawable(
                themeColors.chipBg,
                themeColors.chipPressed,
                themeColors.chipBorder,
                dpF(16f)
            )
            chip.setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
        }
        chip.isEnabled = true
        chip.visibility = View.VISIBLE
        chip.setOnClickListener {
            performKeyFeedback(it)
            onClick()
        }
    }

    private data class KeyMapping(
        val viewId: Int,
        val en: String,
        val myNormal: String,
        val myShift: String,
        val symPage1: String,
        val symPage2: String,
        val enLong: String,
        val myLong: String
    )

    private data class NumberKeyMapping(
        val viewId: Int,
        val enDigit: String,
        val myDigit: String
    )

    private val numberMappings = listOf(
        NumberKeyMapping(R.id.key_1, "1", "၁"),
        NumberKeyMapping(R.id.key_2, "2", "၂"),
        NumberKeyMapping(R.id.key_3, "3", "၃"),
        NumberKeyMapping(R.id.key_4, "4", "၄"),
        NumberKeyMapping(R.id.key_5, "5", "၅"),
        NumberKeyMapping(R.id.key_6, "6", "၆"),
        NumberKeyMapping(R.id.key_7, "7", "၇"),
        NumberKeyMapping(R.id.key_8, "8", "၈"),
        NumberKeyMapping(R.id.key_9, "9", "၉"),
        NumberKeyMapping(R.id.key_0, "0", "၀")
    )

    private val keyMappings = listOf(
        KeyMapping(R.id.key_q, "q", "ဆ", "ဈ", "@", "ဋ", "1", "၁"),
        KeyMapping(R.id.key_w, "w", "တ", "ဝ", "#", "ဍ", "2", "၂"),
        KeyMapping(R.id.key_e, "e", "န", "ဣ", "$", "ဎ", "3", "၃"),
        KeyMapping(R.id.key_r, "r", "မ", "၎", "_", "ဧ", "4", "၄"),
        KeyMapping(R.id.key_t, "t", "အ", "ဤ", "&", "ဩ", "5", "၅"),
        KeyMapping(R.id.key_y, "y", "ပ", "၌", "-", "ဪ", "6", "၆"),
        KeyMapping(R.id.key_u, "u", "က", "ဥ", "+", "၌", "7", "၇"),
        KeyMapping(R.id.key_i, "i", "င", "၍", "(", "၍", "8", "၈"),
        KeyMapping(R.id.key_o, "o", "သ", "ဿ", ")", "၎", "9", "၉"),
        KeyMapping(R.id.key_p, "p", "စ", "ဏ", "/", "ဿ", "0", "၀"),
        KeyMapping(R.id.key_a, "a", "ေ", "ဗ", "*", "€", "@", "ဗ"),
        KeyMapping(R.id.key_s, "s", "ျ", "ှ", "\"", "£", "#", "ှ"),
        KeyMapping(R.id.key_d, "d", "ိ", "ီ", "'", "¥", "$", "ီ"),
        KeyMapping(R.id.key_f, "f", "်", "္", ":", "°", "_", "္"),
        KeyMapping(R.id.key_g, "g", "ါ", "ွ", ";", "•", "&", "ွ"),
        KeyMapping(R.id.key_h, "h", "့", "ံ", "!", "|", "-", "ံ"),
        KeyMapping(R.id.key_j, "j", "ြ", "ဲ", "?", "÷", "+", "ဲ"),
        KeyMapping(R.id.key_k, "k", "ု", "ဒ", "~", "×", "(", "ဒ"),
        KeyMapping(R.id.key_l, "l", "ူ", "ဓ", "\\", "§", ")", "ဓ"),
        KeyMapping(R.id.key_semi, ";", "း", "ဂ", "=", "¶", ":", "ဂ"),
        KeyMapping(R.id.key_z, "z", "ဖ", "ဇ", "%", "၏", "*", "ဇ"),
        KeyMapping(R.id.key_x, "x", "ထ", "ဌ", "^", "၊", "\"", "ဌ"),
        KeyMapping(R.id.key_c, "c", "ခ", "ဃ", "[", "။", "'", "ဃ"),
        KeyMapping(R.id.key_v, "v", "လ", "ဠ", "]", "ဦ", ":", "ဠ"),
        KeyMapping(R.id.key_b, "b", "ဘ", "ဦ", "{", "ဥ", ";", "ဦ"),
        KeyMapping(R.id.key_n, "n", "ည", "ဉ", "}", "ဤ", "!", "ဉ"),
        KeyMapping(R.id.key_m, "m", "ာ", "ရ", "<", "ဣ", "?", "ရ"),
        KeyMapping(R.id.key_dot, ".", "ယ", "၏", ">", "…", "/", "၏")
    )

    private fun refreshKeyLabels() {
        val useMyanmarDigits = (isSymbolMode && symbolPage == 1) ||
            (!isSymbolMode && mode == KeyboardMode.MYANMAR_UNICODE)
        for (nm in numberMappings) {
            val tv = rootView.findViewById<TextView>(nm.viewId) ?: continue
            tv.text = if (useMyanmarDigits) nm.myDigit else nm.enDigit
        }

        val isShifted = shiftState != ShiftState.OFF
        for (m in keyMappings) {
            val tv = rootView.findViewById<TextView>(m.viewId) ?: continue
            tv.text = if (isSymbolMode) {
                if (symbolPage == 0) m.symPage1 else m.symPage2
            } else {
                when (mode) {
                    KeyboardMode.MYANMAR_UNICODE -> if (isShifted) m.myShift else m.myNormal
                    KeyboardMode.ENGLISH, KeyboardMode.MYANGLISH -> if (isShifted) m.en.uppercase() else m.en
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachKeyTouchHandler(
        tv: TextView,
        primaryProvider: () -> String,
        longPressProvider: () -> String?,
        onEmit: (String, Boolean) -> Unit
    ) {
        val cancelSlop = dpF(28f)
        var longTriggered = false
        var cancelled = false
        var longRunnable: Runnable? = null

        tv.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    longTriggered = false
                    cancelled = false
                    performKeyFeedback(v)
                    val primary = primaryProvider()
                    val alt = longPressProvider()
                    showKeyPopup(v, primary, alt)

                    if (!alt.isNullOrEmpty()) {
                        val r = Runnable {
                            if (!cancelled && v.isPressed) {
                                longTriggered = true
                                performKeyFeedback(v)
                                showKeyPopup(v, alt, null)
                            }
                        }
                        longRunnable = r
                        handler.postDelayed(r, 420L)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val outOfBounds = event.x < -cancelSlop || event.x > v.width + cancelSlop ||
                        event.y < -cancelSlop || event.y > v.height + cancelSlop
                    if (outOfBounds && !cancelled) {
                        cancelled = true
                        v.isPressed = false
                        longRunnable?.let { handler.removeCallbacks(it) }
                        dismissKeyPopup()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    longRunnable?.let { handler.removeCallbacks(it) }
                    dismissKeyPopup()
                    if (!cancelled) {
                        val out = if (longTriggered) {
                            longPressProvider() ?: primaryProvider()
                        } else {
                            primaryProvider()
                        }
                        onEmit(out, longTriggered)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    cancelled = true
                    v.isPressed = false
                    longRunnable?.let { handler.removeCallbacks(it) }
                    dismissKeyPopup()
                    true
                }
                else -> false
            }
        }
    }

    private fun wireLetterKeys() {
        btnShift.setOnClickListener {
            performKeyFeedback(it)
            if (isSymbolMode) {
                symbolPage = if (symbolPage == 0) 1 else 0
                updateShiftVisual()
                refreshKeyLabels()
                return@setOnClickListener
            }

            val now = System.currentTimeMillis()
            shiftState = when {
                mode == KeyboardMode.ENGLISH && shiftState == ShiftState.SHIFTED && (now - lastShiftTapTime) < 350L -> {
                    ShiftState.CAPS_LOCK
                }
                shiftState == ShiftState.OFF -> ShiftState.SHIFTED
                else -> ShiftState.OFF
            }
            lastShiftTapTime = now
            updateShiftVisual()
            refreshKeyLabels()
        }

        for (nm in numberMappings) {
            val tv = rootView.findViewById<TextView>(nm.viewId) ?: continue
            attachKeyTouchHandler(
                tv = tv,
                primaryProvider = { tv.text.toString() },
                longPressProvider = { null },
                onEmit = { out, _ -> onCharacterKey(out) }
            )
        }

        swipeContainer.clearRegisteredKeys()
        for (m in keyMappings) {
            val tv = rootView.findViewById<TextView>(m.viewId) ?: continue
            if (m.en.length == 1 && m.en[0].isLetter()) {
                swipeContainer.registerLetterKey(tv) { m.en[0] }
            }
            attachKeyTouchHandler(
                tv = tv,
                primaryProvider = {
                    val isShifted = shiftState != ShiftState.OFF
                    if (isSymbolMode) {
                        if (symbolPage == 0) m.symPage1 else m.symPage2
                    } else {
                        when (mode) {
                            KeyboardMode.MYANMAR_UNICODE -> if (isShifted) m.myShift else m.myNormal
                            KeyboardMode.ENGLISH, KeyboardMode.MYANGLISH -> if (isShifted) m.en.uppercase() else m.en
                        }
                    }
                },
                longPressProvider = {
                    if (isSymbolMode) {
                        null
                    } else if (mode == KeyboardMode.MYANMAR_UNICODE) {
                        m.myLong
                    } else {
                        m.enLong
                    }
                },
                onEmit = { out, wasLongPress ->
                    onCharacterKey(out)
                    if (!wasLongPress && !isSymbolMode && shiftState == ShiftState.SHIFTED) {
                        shiftState = ShiftState.OFF
                        updateShiftVisual()
                        refreshKeyLabels()
                    }
                }
            )
        }
        refreshKeyLabels()
    }
}
