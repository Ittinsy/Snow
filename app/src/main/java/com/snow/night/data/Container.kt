package com.snow.night.data

data class Container(
    val id: Int,
    val name: String,
    val country: String = "US",
    val lang: String = "en-US",
    val timezone: String = "America/New_York",
    val geo: String = "deny",
    val homepage: String = "",
    val slot: Int = 0,
    val seed: Int = 0,
    val canvas: Boolean = true,
    val audio: Boolean = true,
    val rects: Boolean = true,
    val hardware: Boolean = true,
    val worker: Boolean = true,
    val blockSw: Boolean = true,
    val webrtc: String = "block",
    val dnt: Boolean = false,
)
