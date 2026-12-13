package com.goryavrumyan.mediaplayer

data class MediaItem(
    val id: String,
    val kind: String,
    val title: String,
    val desc: String,
    val group: String,
    val duration: String,
    val thumbUrl: String?,
    val streamUrl: String?,
    val gameUrl: String?
)
