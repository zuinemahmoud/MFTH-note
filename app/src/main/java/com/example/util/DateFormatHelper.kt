package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateFormatHelper {
    private val french = Locale.FRANCE
    private val shortFmt = SimpleDateFormat("dd/MM HH:mm", french)
    private val dayFmt = SimpleDateFormat("dd MMM", french)

    fun formatShort(timestamp: Long): String = shortFmt.format(Date(timestamp))

    fun formatRelative(timestamp: Long): String {
        val diff = System.currentTimeMillis() - timestamp
        val minutes = diff / 60_000L
        return when {
            minutes < 1 -> "À l'instant"
            minutes < 60 -> "Il y a ${minutes} min"
            minutes < 60 * 24 -> "Il y a ${minutes / 60} h"
            minutes < 60 * 24 * 7 -> "Il y a ${minutes / (60 * 24)} j"
            else -> dayFmt.format(Date(timestamp))
        }
    }
}
