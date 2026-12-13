package com.goryavrumyan.mediaplayer

import android.graphics.Color

data class MediaItem(
    val id: String,
    val kind: String,
    val title: String,
    val desc: String,
    val group: String,
    val groupColor: Int,
    val durationSec: Long,
    val thumbUrl: String?,
    val streamUrl: String?,
    val gameUrl: String?
) {
    /** Как в десктопе: игра доступна при наличии game-URL, медиа — при наличии stream-URL. */
    val isAvailable: Boolean
        get() = if (kind == KIND_GAME) !gameUrl.isNullOrBlank() else !streamUrl.isNullOrBlank()
}

data class AccountProfile(
    val accountId: String,
    val name: String,
    val login: String,
    val avatar: String,
    val avatarColor: Int,
    val hasPassword: Boolean,
    val isDefault: Boolean
)

const val KIND_VIDEO = "video"
const val KIND_AUDIO = "audio"
const val KIND_GAME = "game"

val ACCENT_COLOR: Int = Color.parseColor("#7C5CFF")

val AVATAR_OPTIONS = listOf("🎬", "🦊", "👾", "🚀", "🎧", "🐱", "🎮", "🌟", "👑", "🔥")
val AVATAR_COLORS = listOf(
    "#7C5CFF", "#3EA6FF", "#2BA640", "#FFCB05",
    "#FF7F50", "#00C2B8", "#E84393", "#7BED9F"
)

fun kindLabel(kind: String): String = when (kind) {
    KIND_AUDIO -> "Аудио"
    KIND_GAME -> "Игра"
    else -> "Видео"
}

fun kindIcon(kind: String): String = when (kind) {
    KIND_AUDIO -> "🎵"
    KIND_GAME -> "🎮"
    else -> "🎬"
}

fun formatDuration(totalSeconds: Long): String {
    if (totalSeconds <= 0) return ""
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}

fun safeColor(value: String?): Int {
    if (value.isNullOrBlank()) return ACCENT_COLOR
    if (!Regex("^#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$").matches(value)) return ACCENT_COLOR
    return try {
        Color.parseColor(value)
    } catch (_: Exception) {
        ACCENT_COLOR
    }
}
