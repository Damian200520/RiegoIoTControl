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
}
