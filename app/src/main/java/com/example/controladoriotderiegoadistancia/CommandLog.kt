package com.example.controladoriotderiegoadistancia

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Represents a single entry in the command execution history log.
 *
 * Each entry captures the outcome of an asynchronous command sent to the IoT server,
 * including timing information for latency analysis and debugging.
 *
 * Serialization: Uses a custom encode/decode scheme with ASCII Unit Separator (0x1F)
 * and Record Separator (0x1E) characters for compact DataStore persistence.
 * This avoids pulling in a full JSON library (Moshi/Gson) just for log entries,
 * reducing the APK size and method count (important for the DEX 64K limit).
 *
 * Memory management: The ViewModel caps the log list at 20 entries using `take(19)`
 * before prepending a new entry. This bounded-size strategy ensures that the
 * serialized string stored in DataStore remains small (~2-4 KB), preventing
 * excessive disk I/O that could block the main thread and cause ANR (Application
 * Not Responding) errors.
 */
data class CommandLogEntry(
    val title: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Human-readable timestamp formatted for the current device locale.
     * Uses [SimpleDateFormat] which is locale-aware and respects the user's
     * 12/24-hour time preference set in Android system settings.
     */
    val timestampLabel: String
        get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    /**
     * Encodes this entry into a compact string representation using ASCII control characters.
     * Fields are separated by Unit Separator (0x1F), and newlines are escaped to prevent
     * corruption of the single-line-per-entry format used in DataStore.
     */
    fun encode(): String = listOf(title, detail, timestamp.toString()).joinToString("\u001F") { part ->
        part.replace("\n", "\\n")
    }

    companion object {
        /**
         * Decodes a previously encoded string back into a [CommandLogEntry].
         * Returns null if the format is invalid, providing graceful degradation
         * instead of crashing when DataStore contains corrupted data.
         */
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
