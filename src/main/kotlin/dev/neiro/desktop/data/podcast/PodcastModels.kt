package dev.neiro.desktop.data.podcast

import kotlinx.serialization.Serializable

@Serializable
data class PodcastSubscription(
    val id: String,
    val feedUrl: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val author: String? = null
)

@Serializable
data class PodcastEpisode(
    val guid: String,
    val title: String,
    val description: String? = null,
    val audioUrl: String,
    val imageUrl: String? = null,
    val durationSeconds: Long? = null,
    val pubDateMs: Long? = null,
    val mimeType: String? = null
)
