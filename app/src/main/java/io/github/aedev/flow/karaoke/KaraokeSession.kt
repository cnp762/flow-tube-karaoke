package io.github.aedev.flow.karaoke

import android.content.Context
import android.util.Log
import io.github.aedev.flow.utils.LanAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide karaoke mode controller. TV Box hosts queue + RoomServer while active.
 */
object KaraokeSession {
    private const val TAG = "KaraokeSession"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val roomState = KaraokeRoomState()
    private var bridge: KaraokePlaybackBridge? = null
    private var server: KaraokeRoomServer? = null

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    val room: StateFlow<KaraokeRoomSnapshot> = roomState.snapshot

    fun activate(context: Context) {
        if (_active.value) {
            refreshJoinUrl()
            return
        }
        val app = context.applicationContext
        val playback = KaraokePlaybackBridge(roomState, scope).also {
            bridge = it
            it.start()
        }
        scope.launch {
            try {
                KaraokeRoomService.start(app)
                val srv =
                    KaraokeRoomServer(
                        room = roomState,
                        bridge = playback,
                        assets = app.assets,
                        scope = scope,
                        port = KARAOKE_DEFAULT_PORT,
                    )
                srv.start()
                server = srv
                refreshJoinUrl()
                _active.value = true
                Log.i(TAG, "Karaoke mode active — ${roomState.snapshot.value.joinUrl}")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to start karaoke RoomServer", t)
                playback.stop()
                bridge = null
                KaraokeRoomService.stop(app)
                _active.value = false
            }
        }
    }

    fun deactivate(context: Context) {
        _active.value = false
        scope.launch {
            server?.stop()
            server = null
            bridge?.stop()
            bridge = null
            KaraokeRoomService.stop(context.applicationContext)
        }
    }

    fun refreshJoinUrl() {
        val ip = LanAddress.resolve()
        LanAddress.logCandidates(ip)
        val url =
            if (ip != null) {
                "http://$ip:$KARAOKE_DEFAULT_PORT/r/${roomState.roomCode}"
            } else {
                "http://0.0.0.0:$KARAOKE_DEFAULT_PORT/r/${roomState.roomCode}"
            }
        roomState.setJoinUrl(url)
    }

    fun playPause() = bridge?.playPause()

    fun skip() = bridge?.skip()

    fun restart() = bridge?.restart()

    fun volumeUp() = bridge?.volumeUp()

    fun volumeDown() = bridge?.volumeDown()

    fun hostRemove(id: String) = bridge?.hostRemove(id)

    fun hostPrioritize(id: String) = bridge?.hostPrioritize(id)

    suspend fun search(query: String): List<KaraokeSearchHit> = bridge?.search(query).orEmpty()

    fun enqueueHost(request: KaraokeAddRequest) {
        bridge?.enqueueHost(request)
    }

    fun rotateRoom() {
        roomState.rotateRoom()
        refreshJoinUrl()
    }
}
