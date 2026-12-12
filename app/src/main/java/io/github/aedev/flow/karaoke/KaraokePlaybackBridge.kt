package io.github.aedev.flow.karaoke

import android.os.Handler
import android.os.Looper
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.innertube.YouTube
import io.github.aedev.flow.innertube.pages.search.resultVideos
import io.github.aedev.flow.player.EnhancedPlayerManager
import io.github.aedev.flow.player.GlobalPlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Bridges [KaraokeRoomState] ↔ Flow [EnhancedPlayerManager] / innertube search.
 */
class KaraokePlaybackBridge(
    private val room: KaraokeRoomState,
    private val scope: CoroutineScope,
) {
    private val main = Handler(Looper.getMainLooper())
    private var observeJob: Job? = null
    private var playingJob: Job? = null

    fun start() {
        applyVolume(room.snapshot.value.volume)
        observeJob?.cancel()
        observeJob =
            scope.launch {
                GlobalPlayerState.currentVideo.collectLatest { video ->
                    if (video == null) {
                        room.setNowPlaying(null)
                        playNextIfIdle()
                    } else {
                        room.setNowPlaying(
                            KaraokeNowPlaying(
                                videoId = video.id,
                                title = video.title,
                                channelName = video.channelName,
                                thumbnailUrl = video.thumbnailUrl,
                            ),
                        )
                        applyVolume(room.snapshot.value.volume)
                    }
                }
            }
        playingJob?.cancel()
        playingJob =
            scope.launch {
                EnhancedPlayerManager.getInstance().playerState.collectLatest { state ->
                    room.setPlaying(state.isPlaying)
                }
            }
    }

    fun stop() {
        observeJob?.cancel()
        playingJob?.cancel()
        observeJob = null
        playingJob = null
    }

    suspend fun search(query: String): List<KaraokeSearchHit> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            YouTube
                .videoSearch(query)
                .getOrNull()
                ?.resultVideos()
                .orEmpty()
                .take(30)
                .map { v ->
                    KaraokeSearchHit(
                        videoId = v.id,
                        title = v.title,
                        channelName = v.channelName,
                        thumbnailUrl = v.thumbnailUrl,
                        durationSec = v.duration,
                    )
                }
        }

    fun enqueue(
        request: KaraokeAddRequest,
        sessionToken: String,
    ) {
        enqueueItem(
            request = request,
            sessionToken = sessionToken,
            addedByName = room.displayNameFor(sessionToken),
        )
    }

    /** Display/host add — works with zero remotes connected. */
    fun enqueueHost(request: KaraokeAddRequest) {
        enqueueItem(request = request, sessionToken = HOST_SESSION, addedByName = HOST_NAME)
    }

    private fun enqueueItem(
        request: KaraokeAddRequest,
        sessionToken: String,
        addedByName: String,
    ) {
        val item =
            KaraokeQueueItem(
                id = UUID.randomUUID().toString(),
                videoId = request.videoId,
                title = request.title,
                channelName = request.channelName,
                thumbnailUrl = request.thumbnailUrl,
                durationSec = request.durationSec,
                addedBySession = sessionToken,
                addedByName = addedByName,
            )
        val idle = GlobalPlayerState.currentVideo.value == null && room.snapshot.value.nowPlaying == null
        if (idle) {
            startItem(item)
        } else {
            room.addToQueue(item)
            main.post {
                EnhancedPlayerManager.getInstance().addVideoToQueue(item.toVideo())
            }
        }
    }

    companion object {
        private const val HOST_SESSION = "host"
        private const val HOST_NAME = "Host"
        private const val VOLUME_STEP = 10
    }

    fun playPause() {
        main.post { GlobalPlayerState.togglePlayPause() }
    }

    fun skip() {
        main.post {
            val mgr = EnhancedPlayerManager.getInstance()
            if (mgr.hasNext()) {
                mgr.playNext()
            } else {
                val next = room.takeNext()
                if (next != null) startItem(next) else mgr.playNext()
            }
        }
    }

    fun restart() {
        main.post {
            if (room.snapshot.value.nowPlaying == null && GlobalPlayerState.currentVideo.value == null) return@post
            EnhancedPlayerManager.getInstance().seekTo(0L, exact = true)
        }
    }

    fun volumeUp(): Int = applyVolume(room.adjustVolume(VOLUME_STEP))

    fun volumeDown(): Int = applyVolume(room.adjustVolume(-VOLUME_STEP))

    private fun applyVolume(percent: Int): Int {
        val gain = percent / 100f
        main.post {
            EnhancedPlayerManager.getInstance().getPlayer()?.volume = gain
        }
        return percent
    }

    fun hostRemove(id: String) {
        room.removeFromQueue(id, sessionToken = null, host = true)
    }

    fun hostPrioritize(id: String) {
        room.prioritize(id, sessionToken = null, host = true)
    }

    private fun playNextIfIdle() {
        main.post {
            if (GlobalPlayerState.currentVideo.value != null) return@post
            val next = room.takeNext() ?: return@post
            startItem(next)
        }
    }

    private fun startItem(item: KaraokeQueueItem) {
        room.setNowPlaying(
            KaraokeNowPlaying(
                videoId = item.videoId,
                title = item.title,
                channelName = item.channelName,
                thumbnailUrl = item.thumbnailUrl,
                queueItemId = item.id,
            ),
        )
        val video = item.toVideo()
        main.post {
            GlobalPlayerState.setCurrentVideo(video)
            EnhancedPlayerManager.getInstance().setQueue(listOf(video), 0, title = "Karaoke")
        }
    }

    private fun KaraokeQueueItem.toVideo(): Video =
        Video(
            id = videoId,
            title = title,
            channelName = channelName,
            channelId = "",
            thumbnailUrl = thumbnailUrl,
            duration = durationSec,
            viewCount = 0L,
            uploadDate = "",
        )
}
