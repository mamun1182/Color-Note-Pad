package com.example.colornotepad

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject

data class Note(
    val id: Long,
    var title: String,
    var htmlContent: String,
    var pageColor: Int,
    var fontName: String,
    var alarmTimeMillis: Long = 0L,
    var updatedAt: Long = System.currentTimeMillis()
)

object FontHelper {
    val fontNames = listOf("Normal", "Serif", "Monospace", "Cursive", "Casual", "Bold")

    fun getTypeface(fontName: String): Typeface {
        return when (fontName) {
            "Serif" -> Typeface.SERIF
            "Monospace" -> Typeface.MONOSPACE
            "Cursive" -> Typeface.create("cursive", Typeface.NORMAL)
            "Casual" -> Typeface.create("casual", Typeface.NORMAL)
            "Bold" -> Typeface.DEFAULT_BOLD
            else -> Typeface.DEFAULT
        }
    }
}

object NoteStorage {
    private const val PREF_NAME = "color_notepad_prefs"
    private const val KEY_NOTES = "notes_json"

    fun getAllNotes(context: Context): MutableList<Note> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_NOTES, "[]") ?: "[]"
        val list = mutableListOf<Note>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    Note(
                        id = obj.getLong("id"),
                        title = obj.optString("title", ""),
                        htmlContent = obj.optString("htmlContent", ""),
                        pageColor = obj.optInt("pageColor", Color.parseColor("#FFF9C4")),
                        fontName = obj.optString("fontName", "Normal"),
                        alarmTimeMillis = obj.optLong("alarmTimeMillis", 0L),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list.sortedByDescending { it.updatedAt }.toMutableList()
    }

    fun getNoteById(context: Context, id: Long): Note? {
        return getAllNotes(context).find { it.id == id }
    }

    fun saveNote(context: Context, note: Note) {
        val notes = getAllNotes(context)
        val index = notes.indexOfFirst { it.id == note.id }
        if (index >= 0) {
            notes[index] = note
        } else {
            notes.add(0, note)
        }
        saveAll(context, notes)
    }

    fun deleteNote(context: Context, id: Long) {
        val notes = getAllNotes(context).filter { it.id != id }
        saveAll(context, notes)
    }

    private fun saveAll(context: Context, notes: List<Note>) {
        val array = JSONArray()
        for (note in notes) {
            val obj = JSONObject()
            obj.put("id", note.id)
            obj.put("title", note.title)
            obj.put("htmlContent", note.htmlContent)
            obj.put("pageColor", note.pageColor)
            obj.put("fontName", note.fontName)
            obj.put("alarmTimeMillis", note.alarmTimeMillis)
            obj.put("updatedAt", note.updatedAt)
            array.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, array.toString())
            .apply()
    }
}
