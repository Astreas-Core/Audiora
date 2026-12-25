package com.neww.tunebridge.core.models

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable

@Keep
@Immutable
data class PlaylistModel(
    val id: String,
    val name: String,
    val description: String? = null,
    val imageUrl: String?,
    val trackCount: Int,
    val ownerName: String,
    val tracks: List<TrackModel> = emptyList()
)
