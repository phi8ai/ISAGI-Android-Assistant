package ai.isagi.assistant

import android.content.Context

/** Private, user-controlled notes stored only in this app's local preferences. */
class MemoryStore(context: Context) {
    private val preferences = context.getSharedPreferences("isagi_private_memory", Context.MODE_PRIVATE)

    fun all(): List<String> = preferences.getString("notes", "")
        .orEmpty()
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun add(note: String): Boolean {
        val clean = note.trim().replace('\n', ' ')
        if (clean.isBlank() || clean.length > 500) return false
        val notes = all().toMutableList()
        if (notes.any { it.equals(clean, ignoreCase = true) }) return true
        notes.add(clean)
        preferences.edit().putString("notes", notes.joinToString("\n")).apply()
        return true
    }

    fun clear() {
        preferences.edit().remove("notes").apply()
    }
}
