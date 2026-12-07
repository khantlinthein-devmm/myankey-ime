package com.myankey.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

class BurmeseKeyboardService : InputMethodService() {

    companion object {
        const val PREFS_NAME = "myankey_prefs"
        const val PREF_HAPTIC = "pref_haptic"
        const val PREF_NUMBER_ROW = "pref_number_row"
        const val PREF_SPACE_AFTER_CHIP = "pref_space_after_chip"
    }

    private var mode: KeyboardMode = KeyboardMode.MYANGLISH
    private var shiftState: ShiftState = ShiftState.OFF
    private var isSymbolMode: Boolean = false
    private var symbolPage: Int = 0
    private var lastShiftTapTime: Long = 0L

    private val composingBuffer = StringBuilder()
    private var lastCommittedWord: String = ""
    private var lastUndoRaw: String = ""
    private var lastUndoCommittedText: String = ""
    private var isPasswordInput: Boolean = false

    private var hapticEnabled: Boolean = true
    private var numberRowEnabled: Boolean = true
    private var spaceAfterChipEnabled: Boolean = false

    private lateinit var prefs: SharedPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var learningRepo: UserLearningRepository

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isBackspaceHeld = false
    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (!isBackspaceHeld) return
            handleBackspace(fromRepeat = true)
            repeatHandler.postDelayed(this, 55L)
        }
    }

    private lateinit var rootView: View
    private lateinit var rowNumbers: LinearLayout
    private lateinit var candidateContainer: LinearLayout
    private lateinit var modeBadge: TextView
    private lateinit var btnShift: TextView
    private lateinit var btnSymbols: TextView
    private lateinit var btnComma: TextView
    private lateinit var btnSpace: TextView
    private lateinit var btnPeriod: TextView
    private lateinit var btnEnter: TextView
    private lateinit var btnBackspace: TextView
    private lateinit var row2LeftSpacer: Space
    private lateinit var row2RightSpacer: Space
    private lateinit var keySemi: TextView
    private lateinit var keyDot: TextView

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadPreferences()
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
        repeatHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun loadPreferences() {
        hapticEnabled = prefs.getBoolean(PREF_HAPTIC, true)
        numberRowEnabled = prefs.getBoolean(PREF_NUMBER_ROW, true)
        spaceAfterChipEnabled = prefs.getBoolean(PREF_SPACE_AFTER_CHIP, false)
    }

    private fun performKeyHaptic(view: View) {
        if (hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    override fun onCreateInputView(): View {
        rootView = layoutInflater.inflate(R.layout.keyboard_view, null)
        rowNumbers = rootView.findViewById(R.id.row_numbers)
        candidateContainer = rootView.findViewById(R.id.candidate_container)
        modeBadge = rootView.findViewById(R.id.mode_indicator)
        btnShift = rootView.findViewById(R.id.btn_shift)
        btnSymbols = rootView.findViewById(R.id.btn_symbols)
        btnComma = rootView.findViewById(R.id.btn_comma)
        btnSpace = rootView.findViewById(R.id.btn_space)
        btnPeriod = rootView.findViewById(R.id.btn_period)
        btnEnter = rootView.findViewById(R.id.btn_enter)
        btnBackspace = rootView.findViewById(R.id.btn_backspace)
        row2LeftSpacer = rootView.findViewById(R.id.row2_left_spacer)
        row2RightSpacer = rootView.findViewById(R.id.row2_right_spacer)
        keySemi = rootView.findViewById(R.id.key_semi)
        keyDot = rootView.findViewById(R.id.key_dot)

        modeBadge.setOnClickListener {
            performKeyHaptic(it)
            cycleLanguageMode()
        }

        val globeBtn = rootView.findViewById<ImageButton>(R.id.btn_globe)
        globeBtn.setOnClickListener {
            performKeyHaptic(it)
            cycleLanguageMode()
        }
        globeBtn.setOnLongClickListener {
            performKeyHaptic(it)
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
            true
        }

        btnSymbols.setOnClickListener {
            performKeyHaptic(it)
            isSymbolMode = !isSymbolMode
            symbolPage = 0
            shiftState = ShiftState.OFF
            updateModeUi()
        }

        setupBackspaceRepeater()

        btnSpace.setOnClickListener {
            performKeyHaptic(it)
            handleSpace()
        }
        btnEnter.setOnClickListener {
            performKeyHaptic(it)
            handleEnter()
        }
        btnComma.setOnClickListener {
            performKeyHaptic(it)
            onCharacterKey(btnComma.text.toString())
        }
        btnPeriod.setOnClickListener {
            performKeyHaptic(it)
            onCharacterKey(btnPeriod.text.toString())
        }

        wireLetterKeys()
        updateModeUi()
        updateEnterKey(currentInputEditorInfo)
        updateCandidates()
        return rootView
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBackspaceRepeater() {
        btnBackspace.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    performKeyHaptic(v)
                    isBackspaceHeld = true
                    handleBackspace(fromRepeat = false)
                    repeatHandler.removeCallbacks(backspaceRepeatRunnable)
                    repeatHandler.postDelayed(backspaceRepeatRunnable, 380L)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    isBackspaceHeld = false
                    repeatHandler.removeCallbacks(backspaceRepeatRunnable)
                    true
                }
                else -> false
            }
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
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
        shiftState = ShiftState.OFF
        clearUndoState()
        if (isPasswordInput && mode == KeyboardMode.MYANGLISH) {
            mode = KeyboardMode.ENGLISH
        }
        if (::rootView.isInitialized) {
            updateModeUi()
            updateEnterKey(info)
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
        }
    }

    private fun clearUndoState() {
        lastUndoRaw = ""
        lastUndoCommittedText = ""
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

    private fun cycleLanguageMode() {
        commitComposingIfNeeded()
        clearUndoState()
        isSymbolMode = false
        symbolPage = 0
        shiftState = ShiftState.OFF
        mode = when (mode) {
            KeyboardMode.MYANGLISH -> KeyboardMode.MYANMAR_UNICODE
            KeyboardMode.MYANMAR_UNICODE -> KeyboardMode.ENGLISH
            KeyboardMode.ENGLISH -> KeyboardMode.MYANGLISH
        }
        updateModeUi()
        updateCandidates()
    }

    private fun updateModeUi() {
        if (!::modeBadge.isInitialized) return
        rowNumbers.visibility = if (numberRowEnabled || isSymbolMode) View.VISIBLE else View.GONE

        modeBadge.text = when (mode) {
            KeyboardMode.MYANGLISH -> "MYANGLISH"
            KeyboardMode.MYANMAR_UNICODE -> "MY (UNICODE)"
            KeyboardMode.ENGLISH -> "EN (QWERTY)"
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
    }

    private fun updateShiftVisual() {
        if (isSymbolMode) {
            btnShift.text = if (symbolPage == 0) "=\\<" else "?123"
            btnShift.setBackgroundResource(R.drawable.key_bg_modifier)
            btnShift.setTextColor(Color.parseColor("#1E293B"))
            btnShift.textSize = 13f
            return
        }

        btnShift.textSize = 18f
        when (shiftState) {
            ShiftState.OFF -> {
                btnShift.text = "⇧"
                btnShift.setBackgroundResource(R.drawable.key_bg_modifier)
                btnShift.setTextColor(Color.parseColor("#1E293B"))
            }
            ShiftState.SHIFTED -> {
                btnShift.text = "⇧"
                btnShift.setBackgroundResource(R.drawable.key_bg_action)
                btnShift.setTextColor(Color.WHITE)
            }
            ShiftState.CAPS_LOCK -> {
                btnShift.text = "⇪"
                btnShift.setBackgroundResource(R.drawable.key_bg_action)
                btnShift.setTextColor(Color.WHITE)
            }
        }
    }

    private fun updateEnterKey(info: EditorInfo?) {
        if (!::btnEnter.isInitialized) return
        val noActionFlag = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (noActionFlag) {
            btnEnter.text = "↵"
            btnEnter.textSize = 19f
            return
        }
        when (action) {
            EditorInfo.IME_ACTION_SEARCH -> {
                btnEnter.text = "🔍"
                btnEnter.textSize = 16f
            }
            EditorInfo.IME_ACTION_GO -> {
                btnEnter.text = "Go"
                btnEnter.textSize = 14f
            }
            EditorInfo.IME_ACTION_SEND -> {
                btnEnter.text = "Send"
                btnEnter.textSize = 13f
            }
            EditorInfo.IME_ACTION_NEXT -> {
                btnEnter.text = "Next"
                btnEnter.textSize = 13f
            }
            EditorInfo.IME_ACTION_DONE -> {
                btnEnter.text = "Done"
                btnEnter.textSize = 13f
            }
            else -> {
                btnEnter.text = "↵"
                btnEnter.textSize = 19f
            }
        }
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
            ic.commitText(ch, 1)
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
        } else {
            clearUndoState()
            ic.commitText(" ", 1)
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

        if (!fromRepeat && lastUndoRaw.isNotEmpty() && lastUndoCommittedText.isNotEmpty()) {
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

    private fun getRankedCandidates(raw: String): List<PhoneticCandidate> {
        val base = MyanglishTransliterator.transliterate(raw)
        val cleanRoman = raw.trim().lowercase().replace(Regex("[^a-z]"), "")
        val unigramCounts = learningRepo.cachedUnigrams
        val bigramCounts = learningRepo.cachedBigrams[lastCommittedWord].orEmpty()
        val mappingCounts = learningRepo.cachedMappings[cleanRoman].orEmpty()

        val merged = LinkedHashMap<String, PhoneticCandidate>()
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

        // Inject previously learned personal mapping if not already in base candidates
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
        candidateContainer.removeAllViews()
        if (isPasswordInput) return

        if (composingBuffer.isNotEmpty() && mode == KeyboardMode.MYANGLISH) {
            val raw = composingBuffer.toString()
            val candidates = getRankedCandidates(raw)
            for (candidate in candidates) {
                val displayLabel = if (candidate.note == "Keep English") {
                    "EN: ${candidate.text}"
                } else {
                    candidate.text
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
        }
    }

    private fun addSuggestionChip(label: String, onClick: () -> Unit) {
        val chip = TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.parseColor("#1E293B"))
            setBackgroundResource(R.drawable.chip_bg)
            setPadding(28, 10, 28, 10)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 8
            }
            layoutParams = params
            setOnClickListener {
                performKeyHaptic(it)
                onClick()
            }
        }
        candidateContainer.addView(chip)
    }

    private data class KeyMapping(
        val viewId: Int,
        val en: String,
        val myNormal: String,
        val myShift: String,
        val symPage1: String,
        val symPage2: String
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
        KeyMapping(R.id.key_q, "q", "ဆ", "ဈ", "@", "ဋ"),
        KeyMapping(R.id.key_w, "w", "တ", "ဝ", "#", "ဍ"),
        KeyMapping(R.id.key_e, "e", "န", "ဣ", "$", "ဎ"),
        KeyMapping(R.id.key_r, "r", "မ", "၎", "_", "ဧ"),
        KeyMapping(R.id.key_t, "t", "အ", "ဤ", "&", "ဩ"),
        KeyMapping(R.id.key_y, "y", "ပ", "၌", "-", "ဪ"),
        KeyMapping(R.id.key_u, "u", "က", "ဥ", "+", "၌"),
        KeyMapping(R.id.key_i, "i", "င", "၍", "(", "၍"),
        KeyMapping(R.id.key_o, "o", "သ", "ဿ", ")", "၎"),
        KeyMapping(R.id.key_p, "p", "စ", "ဏ", "/", "ဿ"),
        KeyMapping(R.id.key_a, "a", "ေ", "ဗ", "*", "€"),
        KeyMapping(R.id.key_s, "s", "ျ", "ှ", "\"", "£"),
        KeyMapping(R.id.key_d, "d", "ိ", "ီ", "'", "¥"),
        KeyMapping(R.id.key_f, "f", "်", "္", ":", "°"),
        KeyMapping(R.id.key_g, "g", "ါ", "ွ", ";", "•"),
        KeyMapping(R.id.key_h, "h", "့", "ံ", "!", "|"),
        KeyMapping(R.id.key_j, "j", "ြ", "ဲ", "?", "÷"),
        KeyMapping(R.id.key_k, "k", "ု", "ဒ", "~", "×"),
        KeyMapping(R.id.key_l, "l", "ူ", "ဓ", "\\", "§"),
        KeyMapping(R.id.key_semi, ";", "း", "ဂ", "=", "¶"),
        KeyMapping(R.id.key_z, "z", "ဖ", "ဇ", "%", "၏"),
        KeyMapping(R.id.key_x, "x", "ထ", "ဌ", "^", "၊"),
        KeyMapping(R.id.key_c, "c", "ခ", "ဃ", "[", "။"),
        KeyMapping(R.id.key_v, "v", "လ", "ဠ", "]", "ဦ"),
        KeyMapping(R.id.key_b, "b", "ဘ", "ဦ", "{", "ဥ"),
        KeyMapping(R.id.key_n, "n", "ည", "ဉ", "}", "ဤ"),
        KeyMapping(R.id.key_m, "m", "ာ", "ရ", "<", "ဣ"),
        KeyMapping(R.id.key_dot, ".", "ယ", "၏", ">", "…")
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

    private fun wireLetterKeys() {
        btnShift.setOnClickListener {
            performKeyHaptic(it)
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
            rootView.findViewById<TextView>(nm.viewId)?.setOnClickListener { tv ->
                performKeyHaptic(tv)
                val label = (tv as TextView).text.toString()
                onCharacterKey(label)
            }
        }

        for (m in keyMappings) {
            rootView.findViewById<TextView>(m.viewId)?.setOnClickListener { tv ->
                performKeyHaptic(tv)
                val isShifted = shiftState != ShiftState.OFF
                val out = if (isSymbolMode) {
                    if (symbolPage == 0) m.symPage1 else m.symPage2
                } else {
                    when (mode) {
                        KeyboardMode.MYANMAR_UNICODE -> if (isShifted) m.myShift else m.myNormal
                        KeyboardMode.ENGLISH, KeyboardMode.MYANGLISH -> if (isShifted) m.en.uppercase() else m.en
                    }
                }
                onCharacterKey(out)
                if (!isSymbolMode && shiftState == ShiftState.SHIFTED) {
                    shiftState = ShiftState.OFF
                    updateShiftVisual()
                    refreshKeyLabels()
                }
            }
        }
        refreshKeyLabels()
    }
}
