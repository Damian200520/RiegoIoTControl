package com.example.controladoriotderiegoadistancia

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CommandLogEntry(
    val title: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val timestampLabel: String
        get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    fun encode(): String = listOf(title, detail, timestamp.toString()).joinToString("\u001F") { part ->
        part.replace("\n", "\\n")
    }

    companion object {
        fun decode(raw: String): CommandLogEntry? {
            val parts = raw.split("\u001F")
            if (parts.size != 3) return null

            return CommandLogEntry(
                title = parts[0].replace("\\n", "\n"),
                detail = parts[1].replace("\\n", "\n"),
                timestamp = parts[2].toLongOrNull() ?: return null
            )
        }
    }
}
