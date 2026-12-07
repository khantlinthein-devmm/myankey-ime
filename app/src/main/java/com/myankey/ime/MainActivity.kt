package com.myankey.ime

import android.content.Context
import android.content.Intent
import android.graphics.Color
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
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var txtStatus: TextView
    private lateinit var shortcutListLayout: LinearLayout
    private lateinit var repo: UserLearningRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repo = UserLearningRepository(UserLearningDatabase.getInstance(applicationContext))

        txtStatus = findViewById(R.id.txt_status)
        shortcutListLayout = findViewById(R.id.shortcut_list)
        val btnEnable = findViewById<Button>(R.id.btn_enable_ime)
        val btnSelect = findViewById<Button>(R.id.btn_select_ime)
        val rgTheme = findViewById<RadioGroup>(R.id.rg_theme)
        val rgHeight = findViewById<RadioGroup>(R.id.rg_height)
        val rgOneHanded = findViewById<RadioGroup>(R.id.rg_one_handed)
        val switchHaptic = findViewById<MaterialSwitch>(R.id.switch_haptic)
        val switchPopup = findViewById<MaterialSwitch>(R.id.switch_popup)
        val switchNumberRow = findViewById<MaterialSwitch>(R.id.switch_number_row)
        val switchSpaceChip = findViewById<MaterialSwitch>(R.id.switch_space_chip)
        val editShortcutKey = findViewById<EditText>(R.id.edit_shortcut_key)
        val editShortcutVal = findViewById<EditText>(R.id.edit_shortcut_val)
        val btnAddShortcut = findViewById<Button>(R.id.btn_add_shortcut)
        val btnClearLearned = findViewById<Button>(R.id.btn_clear_learned)

        val prefs = getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)

        when (prefs.getString(BurmeseKeyboardService.PREF_THEME, "auto")) {
            "light" -> rgTheme.check(R.id.rb_theme_light)
            "dark" -> rgTheme.check(R.id.rb_theme_dark)
            "amoled" -> rgTheme.check(R.id.rb_theme_amoled)
            "teal" -> rgTheme.check(R.id.rb_theme_teal)
            else -> rgTheme.check(R.id.rb_theme_auto)
        }
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                R.id.rb_theme_light -> "light"
                R.id.rb_theme_dark -> "dark"
                R.id.rb_theme_amoled -> "amoled"
                R.id.rb_theme_teal -> "teal"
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

        switchHaptic.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_HAPTIC, true)
        switchPopup.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_KEY_POPUP, true)
        switchNumberRow.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_NUMBER_ROW, true)
        switchSpaceChip.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_SPACE_AFTER_CHIP, false)

        switchHaptic.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_HAPTIC, checked).apply()
        }
        switchPopup.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_KEY_POPUP, checked).apply()
        }
        switchNumberRow.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_NUMBER_ROW, checked).apply()
        }
        switchSpaceChip.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_SPACE_AFTER_CHIP, checked).apply()
        }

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
                    setTextColor(Color.parseColor("#64748B"))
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
                    setTextColor(Color.parseColor("#1E293B"))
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
