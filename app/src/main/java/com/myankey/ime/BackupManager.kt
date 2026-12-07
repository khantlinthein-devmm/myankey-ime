package com.myankey.ime

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    suspend fun exportJson(
        context: Context,
        repo: UserLearningRepository,
        clipboardStore: ClipboardStore
    ): String {
        val root = JSONObject()
        root.put("version", 1)

        val prefs = context.getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)
        val prefsJson = JSONObject()
        for ((k, v) in prefs.all) {
            prefsJson.put(k, v)
        }
        root.put("prefs", prefsJson)

        val shortcutsArr = JSONArray()
        for (item in repo.refreshShortcuts()) {
            shortcutsArr.put(JSONObject().apply {
                put("shortcut", item.shortcut)
                put("expansion", item.expansion)
            })
        }
        root.put("shortcuts", shortcutsArr)

        val wordsArr = JSONArray()
        for ((word, freq) in repo.cachedUnigrams) {
            wordsArr.put(JSONObject().apply {
                put("word", word)
                put("frequency", freq)
            })
        }
        root.put("words", wordsArr)

        val mappingsArr = JSONArray()
        for ((roman, targets) in repo.cachedMappings) {
            for ((myanmar, freq) in targets) {
                mappingsArr.put(JSONObject().apply {
                    put("roman", roman)
                    put("myanmar", myanmar)
                    put("frequency", freq)
                })
            }
        }
        root.put("mappings", mappingsArr)

        val clipsArr = JSONArray()
        for (clip in clipboardStore.getItems()) {
            clipsArr.put(JSONObject().apply {
                put("text", clip.text)
                put("pinned", clip.pinned)
                put("timestamp", clip.timestamp)
            })
        }
        root.put("clipboard", clipsArr)

        return root.toString(2)
    }

    suspend fun importJson(
        context: Context,
        jsonStr: String,
        repo: UserLearningRepository,
        clipboardStore: ClipboardStore
    ) {
        val root = JSONObject(jsonStr)

        root.optJSONObject("prefs")?.let { prefsJson ->
            val prefs = context.getSharedPreferences(BurmeseKeyboardService.PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            val keys = prefsJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                when (val v = prefsJson.opt(k)) {
                    is Boolean -> editor.putBoolean(k, v)
                    is String -> editor.putString(k, v)
                    is Int -> editor.putInt(k, v)
                    is Long -> editor.putLong(k, v)
                }
            }
            editor.apply()
        }

        root.optJSONArray("shortcuts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                repo.saveShortcut(obj.optString("shortcut"), obj.optString("expansion"))
            }
        }

        root.optJSONArray("mappings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val roman = obj.optString("roman")
                val myanmar = obj.optString("myanmar")
                if (roman.isNotEmpty() && myanmar.isNotEmpty()) {
                    repo.recordSelection("", myanmar, roman)
                }
            }
        }

        root.optJSONArray("clipboard")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val text = obj.optString("text")
                if (text.isNotEmpty()) {
                    clipboardStore.addClip(text)
                    if (obj.optBoolean("pinned", false)) {
                        clipboardStore.togglePin(text)
                    }
                }
            }
        }
    }
}
