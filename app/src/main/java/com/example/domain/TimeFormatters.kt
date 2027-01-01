package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatters {
    private fun timeFormat(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private fun shortTime24Format(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private fun dateFormat(): SimpleDateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    private fun dayShortFormat(): SimpleDateFormat = SimpleDateFormat("EEE", Locale.getDefault())

    fun formatTime(epochMs: Long): String = timeFormat().format(Date(epochMs))

    fun formatHourMinute(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$displayHour:${minute.toString().padStart(2, '0')} $period"
    }

    fun formatDate(epochMs: Long): String = dateFormat().format(Date(epochMs))

    fun formatDayShort(epochMs: Long): String = dayShortFormat().format(Date(epochMs))

    fun formatTime24(epochMs: Long): String = shortTime24Format().format(Date(epochMs))

    fun formatDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours == 0 -> "${mins}m"
            mins == 0 -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }

    fun formatDurationCompact(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return "${hours}h ${mins.toString().padStart(2, '0')}m"
    }
}
