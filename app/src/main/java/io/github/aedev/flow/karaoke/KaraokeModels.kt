package io.github.aedev.flow.karaoke

import kotlinx.serialization.Serializable

const val KARAOKE_DEFAULT_PORT = 8765

@Serializable
data class KaraokeQueueItem(
    val id: String,
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String = "",
    val durationSec: Int = 0,
    val addedBySession: String,
    val addedByName: String = "",
)

@Serializable
data class KaraokeNowPlaying(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String = "",
    val queueItemId: String? = null,
)

@Serializable
data class KaraokeSearchHit(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String = "",
    val durationSec: Int = 0,
)

@Serializable
data class KaraokeRemoteClient(
    val sessionId: String,
    val displayName: String,
)

@Serializable
data class KaraokeRoomSnapshot(
    val roomCode: String,
    val joinUrl: String,
    val queue: List<KaraokeQueueItem>,
    val nowPlaying: KaraokeNowPlaying?,
    val remotes: List<KaraokeRemoteClient> = emptyList(),
    val playing: Boolean = false,
    val volume: Int = 80,
)

@Serializable
data class KaraokeControlRequest(
    val action: String = "",
)

@Serializable
data class KaraokeSessionRequest(
    val displayName: String = "",
)

@Serializable
data class KaraokeSessionResponse(
    val token: String,
    val roomCode: String,
    val displayName: String,
)

@Serializable
data class KaraokeAddRequest(
    val videoId: String,
    val title: String,
    val channelName: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Int = 0,
)

@Serializable
data class KaraokeQueuePatch(
    val action: String = "top",
)

@Serializable
data class KaraokeWsEnvelope(
    val type: String,
    val room: KaraokeRoomSnapshot? = null,
)

@Serializable
data class KaraokeWsHello(
    val type: String = "",
    val token: String = "",
)
