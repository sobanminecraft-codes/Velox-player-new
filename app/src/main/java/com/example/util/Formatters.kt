package com.example.util

import java.util.Locale
import kotlin.math.abs

fun formatDuration(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatTimeDelta(deltaMs: Long): String {
    val prefix = if (deltaMs >= 0) "+" else "-"
    return "$prefix${formatDuration(abs(deltaMs))}"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatResolutionBadge(width: Int, height: Int): String? {
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    if (maxDim <= 0 || minDim <= 0) return null
    return when {
        maxDim >= 3800 || minDim >= 2100 -> "4K"
        maxDim >= 2500 || minDim >= 1400 -> "2K"
        maxDim >= 1900 || minDim >= 1060 -> "1080p"
        maxDim >= 1260 || minDim >= 700 -> "720p"
        minDim >= 460 -> "480p"
        else -> "SD"
    }
}

fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return "Unknown"
    val mbps = bps / 1_000_000.0
    return if (mbps >= 1.0) {
        String.format(Locale.US, "%.1f Mbps", mbps)
    } else {
        "${bps / 1000L} Kbps"
    }
}

fun formatExtension(fileName: String, mimeType: String?): String {
    val dotIndex = fileName.lastIndexOf('.')
    if (dotIndex != -1 && dotIndex < fileName.length - 1) {
        val ext = fileName.substring(dotIndex + 1).uppercase(Locale.US)
        if (ext.length in 2..5) return ext
    }
    return when {
        mimeType == null -> "VIDEO"
        mimeType.contains("matroska") -> "MKV"
        mimeType.contains("webm") -> "WEBM"
        mimeType.contains("quicktime") -> "MOV"
        mimeType.contains("avi") -> "AVI"
        mimeType.contains("mp4") -> "MP4"
        else -> mimeType.substringAfter('/').uppercase(Locale.US).take(5)
    }
}

fun cleanDisplayName(rawName: String): String {
    val withoutExt = rawName.substringBeforeLast('.')
    val spaced = withoutExt.replace(Regex("[._]+"), " ").replace(Regex("\\s+"), " ").trim()
    return spaced.ifBlank { rawName.ifBlank { "Untitled Video" } }
}

fun formatRelativeDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Never"
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days < 7 -> "${days}d ago"
        days < 30 -> "${days / 7}w ago"
        else -> "${days / 30}mo ago"
    }
}
