package com.myankey.ime

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ClipboardItem(
    val text: String,
    val pinned: Boolean,
    val timestamp: Long
)

class ClipboardStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getItems(): List<ClipboardItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<ClipboardItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val text = obj.optString("text", "")
                if (text.isNotEmpty()) {
                    list.add(
                        ClipboardItem(
                            text = text,
                            pinned = obj.optBoolean("pinned", false),
                            timestamp = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }
            list.sortedWith(compareByDescending<ClipboardItem> { it.pinned }.thenByDescending { it.timestamp })
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addClip(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = getItems().toMutableList()
        val existingIdx = current.indexOfFirst { it.text == clean }
        val wasPinned = if (existingIdx >= 0) current.removeAt(existingIdx).pinned else false
        current.add(0, ClipboardItem(clean, wasPinned, System.currentTimeMillis()))

        val pinned = current.filter { it.pinned }
        val unpinned = current.filter { !it.pinned }.take(MAX_RECENT)
        saveItems(pinned + unpinned)
    }

    fun togglePin(text: String) {
        val current = getItems().map {
            if (it.text == text) it.copy(pinned = !it.pinned) else it
        }
        saveItems(current)
    }

    fun deleteItem(text: String) {
        val current = getItems().filterNot { it.text == text }
        saveItems(current)
    }

    fun clearUnpinned() {
        val current = getItems().filter { it.pinned }
        saveItems(current)
    }

    private fun saveItems(items: List<ClipboardItem>) {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("text", item.text)
            obj.put("pinned", item.pinned)
            obj.put("timestamp", item.timestamp)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "myankey_clipboard"
        private const val KEY_ITEMS = "clip_items"
        private const val MAX_RECENT = 15
    }
}
