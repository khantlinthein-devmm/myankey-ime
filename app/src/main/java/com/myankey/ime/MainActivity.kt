package com.myankey.ime

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var txtStatus: TextView
    private lateinit var shortcutListLayout: LinearLayout
    private lateinit var repo: UserLearningRepository
    private lateinit var clipboardStore: ClipboardStore

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            saveWallpaperFromUri(uri)
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            uiScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        BackupManager.exportJson(applicationContext, repo, clipboardStore)
                    }
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(this@MainActivity, "Backup exported", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Export failed", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            uiScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                    }
                    if (json.isNotBlank()) {
                        withContext(Dispatchers.IO) {
                            BackupManager.importJson(applicationContext, json, repo, clipboardStore)
                        }
                        loadAndRenderShortcuts()
                        Toast.makeText(this@MainActivity, "Backup restored", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Invalid backup file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repo = UserLearningRepository(UserLearningDatabase.getInstance(applicationContext))
        clipboardStore = ClipboardStore(applicationContext)

        txtStatus = findViewById(R.id.txt_status)
        shortcutListLayout = findViewById(R.id.shortcut_list)
        val btnEnable = findViewById<Button>(R.id.btn_enable_ime)
        val btnSelect = findViewById<Button>(R.id.btn_select_ime)
        val rgTheme = findViewById<RadioGroup>(R.id.rg_theme)
        val rgHeight = findViewById<RadioGroup>(R.id.rg_height)
        val rgOneHanded = findViewById<RadioGroup>(R.id.rg_one_handed)
        val btnPickWallpaper = findViewById<Button>(R.id.btn_pick_wallpaper)
        val btnClearWallpaper = findViewById<Button>(R.id.btn_clear_wallpaper)

        val switchSwipe = findViewById<MaterialSwitch>(R.id.switch_swipe)
        val switchAutoCap = findViewById<MaterialSwitch>(R.id.switch_auto_cap)
        val switchDoubleSpace = findViewById<MaterialSwitch>(R.id.switch_double_space)
        val switchHaptic = findViewById<MaterialSwitch>(R.id.switch_haptic)
        val switchSound = findViewById<MaterialSwitch>(R.id.switch_sound)
        val switchPopup = findViewById<MaterialSwitch>(R.id.switch_popup)
        val switchNumberRow = findViewById<MaterialSwitch>(R.id.switch_number_row)
        val switchSpaceChip = findViewById<MaterialSwitch>(R.id.switch_space_chip)

        val editShortcutKey = findViewById<EditText>(R.id.edit_shortcut_key)
        val editShortcutVal = findViewById<EditText>(R.id.edit_shortcut_val)
        val btnAddShortcut = findViewById<Button>(R.id.btn_add_shortcut)
        val btnExport = findViewById<Button>(R.id.btn_export_backup)
        val btnImport = findViewById<Button>(R.id.btn_import_backup)
        val btnClearLearned = findViewById<Button>(R.id.btn_clear_learned)

        val prefs = getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)

        when (prefs.getString(BurmeseKeyboardService.PREF_THEME, "auto")) {
            "light" -> rgTheme.check(R.id.rb_theme_light)
            "dark" -> rgTheme.check(R.id.rb_theme_dark)
            "amoled" -> rgTheme.check(R.id.rb_theme_amoled)
            "blue" -> rgTheme.check(R.id.rb_theme_blue)
            else -> rgTheme.check(R.id.rb_theme_auto)
        }
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                R.id.rb_theme_light -> "light"
                R.id.rb_theme_dark -> "dark"
                R.id.rb_theme_amoled -> "amoled"
                R.id.rb_theme_blue -> "blue"
                else -> "auto"
            }
            prefs.edit().putString(BurmeseKeyboardService.PREF_THEME, value).apply()
        }

        when (prefs.getString(BurmeseKeyboardService.PREF_HEIGHT, "normal")) {
            "compact" -> rgHeight.check(R.id.rb_height_compact)
            "tall" -> rgHeight.check(R.id.rb_height_tall)
            else -> rgHeight.check(R.id.rb_height_normal)
        }
        rgHeight.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                R.id.rb_height_compact -> "compact"
                R.id.rb_height_tall -> "tall"
                else -> "normal"
            }
            prefs.edit().putString(BurmeseKeyboardService.PREF_HEIGHT, value).apply()
        }

        when (prefs.getString(BurmeseKeyboardService.PREF_ONE_HANDED, "off")) {
            "left" -> rgOneHanded.check(R.id.rb_hand_left)
            "right" -> rgOneHanded.check(R.id.rb_hand_right)
            else -> rgOneHanded.check(R.id.rb_hand_off)
        }
        rgOneHanded.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                R.id.rb_hand_left -> "left"
                R.id.rb_hand_right -> "right"
                else -> "off"
            }
            prefs.edit().putString(BurmeseKeyboardService.PREF_ONE_HANDED, value).apply()
        }

        btnPickWallpaper.setOnClickListener {
            pickWallpaperLauncher.launch("image/*")
        }
        btnClearWallpaper.setOnClickListener {
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_USE_WALLPAPER, false).apply()
            File(filesDir, BurmeseKeyboardService.WALLPAPER_FILENAME).delete()
            Toast.makeText(this, "Wallpaper removed", Toast.LENGTH_SHORT).show()
        }

        switchSwipe.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_SWIPE_TYPING, true)
        switchAutoCap.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_AUTO_CAP, true)
        switchDoubleSpace.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_DOUBLE_SPACE_PERIOD, true)
        switchHaptic.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_HAPTIC, true)
        switchSound.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_SOUND, false)
        switchPopup.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_KEY_POPUP, true)
        switchNumberRow.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_NUMBER_ROW, true)
        switchSpaceChip.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_SPACE_AFTER_CHIP, false)

        switchSwipe.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_SWIPE_TYPING, c).apply() }
        switchAutoCap.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_AUTO_CAP, c).apply() }
        switchDoubleSpace.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_DOUBLE_SPACE_PERIOD, c).apply() }
        switchHaptic.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_HAPTIC, c).apply() }
        switchSound.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_SOUND, c).apply() }
        switchPopup.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_KEY_POPUP, c).apply() }
        switchNumberRow.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_NUMBER_ROW, c).apply() }
        switchSpaceChip.setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(BurmeseKeyboardService.PREF_SPACE_AFTER_CHIP, c).apply() }

        btnEnable.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        btnSelect.setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        btnAddShortcut.setOnClickListener {
            val key = editShortcutKey.text.toString().trim().lowercase()
            val value = editShortcutVal.text.toString().trim()
            if (key.isEmpty() || value.isEmpty()) {
                Toast.makeText(this, "Enter both shortcut and expansion", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            uiScope.launch {
                withContext(Dispatchers.IO) {
                    repo.saveShortcut(key, value)
                }
                editShortcutKey.setText("")
                editShortcutVal.setText("")
                loadAndRenderShortcuts()
            }
        }

        btnExport.setOnClickListener {
            exportBackupLauncher.launch("myankey_backup.json")
        }
        btnImport.setOnClickListener {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
        }

        btnClearLearned.setOnClickListener {
            uiScope.launch {
                withContext(Dispatchers.IO) {
                    repo.clearAll()
                }
                Toast.makeText(this@MainActivity, "Learned words cleared", Toast.LENGTH_SHORT).show()
            }
        }

        loadAndRenderShortcuts()
        refreshImeStatus()
    }

    private fun saveWallpaperFromUri(uri: Uri) {
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: return@withContext false
                    val maxDim = 1080
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height))
                    val target = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        bmp
                    }
                    FileOutputStream(File(filesDir, BurmeseKeyboardService.WALLPAPER_FILENAME)).use { fos ->
                        target.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                    }
                    if (target !== bmp) target.recycle()
                    bmp.recycle()
                    true
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(BurmeseKeyboardService.PREF_USE_WALLPAPER, true)
                    .apply()
                Toast.makeText(this@MainActivity, "Keyboard wallpaper updated", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "Could not load image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshImeStatus()
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }

    private fun loadAndRenderShortcuts() {
        uiScope.launch {
            val shortcuts = withContext(Dispatchers.IO) { repo.refreshShortcuts() }
            shortcutListLayout.removeAllViews()
            if (shortcuts.isEmpty()) {
                val empty = TextView(this@MainActivity).apply {
                    text = "No custom shortcuts yet."
                    textSize = 12.5f
                    setTextColor(Color.parseColor("#4B668C"))
                }
                shortcutListLayout.addView(empty)
                return@launch
            }

            for (item in shortcuts) {
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 6, 0, 6)
                }
                val label = TextView(this@MainActivity).apply {
                    text = "${item.shortcut}  →  ${item.expansion}"
                    textSize = 13.5f
                    setTextColor(Color.parseColor("#0B1F3A"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val del = TextView(this@MainActivity).apply {
                    text = "Delete"
                    textSize = 12.5f
                    setTextColor(Color.parseColor("#DC2626"))
                    setPadding(16, 6, 8, 6)
                    setOnClickListener {
                        uiScope.launch {
                            withContext(Dispatchers.IO) { repo.removeShortcut(item.shortcut) }
                            loadAndRenderShortcuts()
                        }
                    }
                }
                row.addView(label)
                row.addView(del)
                shortcutListLayout.addView(row)
            }
        }
    }

    private fun refreshImeStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val isSelected = defaultIme.startsWith("$packageName/")

        txtStatus.text = when {
            isSelected -> "Status: MyanKey is enabled and active"
            isEnabled -> "Status: Enabled — tap Step 2 to select MyanKey"
            else -> "Status: Not enabled yet — tap Step 1 to enable MyanKey"
        }
    }
}
