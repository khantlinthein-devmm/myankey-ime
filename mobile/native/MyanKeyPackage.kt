package com.myankey.ime

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.uimanager.ViewManager

class MyanKeyPackage : ReactPackage {
    override fun createNativeModules(context: ReactApplicationContext): List<NativeModule> =
        listOf(MyanKeyModule(context))

    override fun createViewManagers(context: ReactApplicationContext): List<ViewManager<*, *>> =
        emptyList()
}

class MyanKeyModule(private val context: ReactApplicationContext) : ReactContextBaseJavaModule(context) {
    override fun getName() = "MyanKey"

    private val preferences = context.getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)
    private val toggles = mapOf(
        BurmeseKeyboardService.PREF_HAPTIC to true,
        BurmeseKeyboardService.PREF_SOUND to false,
        BurmeseKeyboardService.PREF_SWIPE_TYPING to true,
        BurmeseKeyboardService.PREF_NUMBER_ROW to true
    )

    @ReactMethod
    fun readSettings(promise: Promise) {
        val manager = context.getSystemService(InputMethodManager::class.java)
        val values = Arguments.createMap()
        values.putBoolean(
            "enabled",
            manager?.enabledInputMethodList?.any { it.packageName == context.packageName } == true
        )
        for ((key, defaultValue) in toggles) {
            values.putBoolean(key, preferences.getBoolean(key, defaultValue))
        }
        promise.resolve(values)
    }

    @ReactMethod
    fun setToggle(key: String, value: Boolean) {
        if (key in toggles) preferences.edit().putBoolean(key, value).apply()
    }

    @ReactMethod
    fun openKeyboardSettings() {
        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @ReactMethod
    fun showKeyboardPicker() {
        context.runOnUiQueueThread {
            context.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
        }
    }

    @ReactMethod
    fun openAdvancedSettings() {
        context.startActivity(Intent(context, NativeSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
