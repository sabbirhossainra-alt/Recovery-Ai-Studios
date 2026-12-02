package com.example.core.ui

import java.util.Locale
import kotlin.math.roundToInt

object TimecodeFormatter {
    fun formatTimecode(ms: Long, fps: Int = 30, showFrames: Boolean = true): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val millis = clamped % 1000L

        return if (showFrames) {
            val safeFps = fps.coerceAtLeast(1)
            val frames = ((millis / 1000.0) * safeFps).roundToInt().coerceIn(0, safeFps - 1)
            if (hours > 0L) {
                String.format(Locale.US, "%02d:%02d:%02d:%02d", hours, minutes, seconds, frames)
            } else {
                String.format(Locale.US, "%02d:%02d:%02d", minutes, seconds, frames)
            }
        } else {
            val centis = (millis / 10L).coerceIn(0L, 99L)
            if (hours > 0L) {
                String.format(Locale.US, "%02d:%02d:%02d.%02d", hours, minutes, seconds, centis)
            } else {
                String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
            }
        }
    }

    fun formatDurationBadge(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun formatRelativeTime(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffMs = (nowMs - epochMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 7L -> "${days}d ago"
            else -> "${days / 7L}w ago"
        }
    }
}
