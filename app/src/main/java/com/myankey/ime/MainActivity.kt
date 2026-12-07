package com.myankey.ime

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtStatus = findViewById(R.id.txt_status)
        val btnEnable = findViewById<Button>(R.id.btn_enable_ime)
        val btnSelect = findViewById<Button>(R.id.btn_select_ime)
        val switchHaptic = findViewById<MaterialSwitch>(R.id.switch_haptic)
        val switchNumberRow = findViewById<MaterialSwitch>(R.id.switch_number_row)
        val switchSpaceChip = findViewById<MaterialSwitch>(R.id.switch_space_chip)
        val btnClearLearned = findViewById<Button>(R.id.btn_clear_learned)

        val prefs = getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)
        switchHaptic.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_HAPTIC, true)
        switchNumberRow.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_NUMBER_ROW, true)
        switchSpaceChip.isChecked = prefs.getBoolean(BurmeseKeyboardService.PREF_SPACE_AFTER_CHIP, false)

        switchHaptic.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(BurmeseKeyboardService.PREF_HAPTIC, checked).apply()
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

        btnClearLearned.setOnClickListener {
            uiScope.launch {
                withContext(Dispatchers.IO) {
                    val repo = UserLearningRepository(UserLearningDatabase.getInstance(applicationContext))
                    repo.clearAll()
                }
                Toast.makeText(this@MainActivity, "Learned words cleared", Toast.LENGTH_SHORT).show()
            }
        }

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
