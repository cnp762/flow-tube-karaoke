package io.github.aedev.flow.karaoke

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * In-process source of truth for the karaoke room on the TV Box.
 * Remotes mutate through [KaraokeRoomServer]; playback sync goes through [KaraokePlaybackBridge].
 */
class KaraokeRoomState(
    initialCode: String = generateRoomCode(),
) {
    data class Session(
        val displayName: String,
        val createdAt: Long = System.currentTimeMillis(),
        @Volatile var present: Boolean = false,
    )

    private val sessions = ConcurrentHashMap<String, Session>()

    private val _snapshot =
        MutableStateFlow(
            KaraokeRoomSnapshot(
                roomCode = initialCode,
                joinUrl = "",
                queue = emptyList(),
                nowPlaying = null,
                remotes = emptyList(),
                volume = 80,
            ),
        )
    val snapshot: StateFlow<KaraokeRoomSnapshot> = _snapshot.asStateFlow()

    val roomCode: String
        get() = _snapshot.value.roomCode

    fun setJoinUrl(url: String) {
        _snapshot.update { it.copy(joinUrl = url) }
    }

    fun rotateRoom() {
        sessions.clear()
        _snapshot.update {
            it.copy(
                roomCode = generateRoomCode(),
                queue = emptyList(),
                nowPlaying = null,
                remotes = emptyList(),
            )
        }
    }

    fun createSession(displayName: String): KaraokeSessionResponse? {
        val name = displayName.trim().take(24)
        if (name.isEmpty()) return null
        val token = UUID.randomUUID().toString()
        sessions[token] = Session(displayName = name, present = false)
        refreshRemotes()
        return KaraokeSessionResponse(token = token, roomCode = roomCode, displayName = name)
    }

    fun markPresent(token: String): Boolean {
        val session = sessions[token] ?: return false
        session.present = true
        refreshRemotes()
        return true
    }

    fun markAbsent(token: String) {
        val session = sessions[token] ?: return
        session.present = false
        refreshRemotes()
    }

    fun endSession(token: String) {
        sessions.remove(token)
        refreshRemotes()
    }

    fun isValidSession(token: String?): Boolean = !token.isNullOrBlank() && sessions.containsKey(token)

    fun displayNameFor(token: String?): String = token?.let { sessions[it]?.displayName }.orEmpty()

    fun addToQueue(
        item: KaraokeQueueItem,
        prepend: Boolean = false,
    ) {
        _snapshot.update { snap ->
            val queue = if (prepend) listOf(item) + snap.queue else snap.queue + item
            snap.copy(queue = queue)
        }
    }

    fun removeFromQueue(
        id: String,
        sessionToken: String?,
        host: Boolean,
    ): Boolean {
        val current = _snapshot.value.queue.firstOrNull { it.id == id } ?: return false
        if (!host && current.addedBySession != sessionToken) return false
        _snapshot.update { it.copy(queue = it.queue.filterNot { q -> q.id == id }) }
        return true
    }

    fun moveQueueItem(
        id: String,
        action: String,
        sessionToken: String?,
        host: Boolean,
    ): Boolean {
        val current = _snapshot.value.queue.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return false
        val item = current[index]
        if (!host && item.addedBySession != sessionToken) return false
        when (action) {
            "top" -> {
                if (index == 0) return true
                current.removeAt(index)
                current.add(0, item)
            }
            "up" -> {
                if (index == 0) return true
                current.removeAt(index)
                current.add(index - 1, item)
            }
            "down" -> {
                if (index >= current.lastIndex) return true
                current.removeAt(index)
                current.add(index + 1, item)
            }
            else -> return false
        }
        _snapshot.update { it.copy(queue = current) }
        return true
    }

    fun prioritize(
        id: String,
        sessionToken: String?,
        host: Boolean,
    ): Boolean = moveQueueItem(id, "top", sessionToken, host)

    fun setNowPlaying(now: KaraokeNowPlaying?) {
        _snapshot.update { it.copy(nowPlaying = now) }
    }

    fun setPlaying(playing: Boolean) {
        _snapshot.update { it.copy(playing = playing) }
    }

    fun setVolume(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _snapshot.update { it.copy(volume = clamped) }
    }

    fun adjustVolume(delta: Int): Int {
        val next = (_snapshot.value.volume + delta).coerceIn(0, 100)
        setVolume(next)
        return next
    }

    fun takeNext(): KaraokeQueueItem? {
        var next: KaraokeQueueItem? = null
        _snapshot.update { snap ->
            if (snap.queue.isEmpty()) {
                next = null
                snap
            } else {
                next = snap.queue.first()
                snap.copy(queue = snap.queue.drop(1))
            }
        }
        return next
    }

    fun clearQueue() {
        _snapshot.update { it.copy(queue = emptyList(), nowPlaying = null) }
    }

    private fun refreshRemotes() {
        val list =
            sessions.entries
                .filter { it.value.present }
                .map { (token, session) ->
                    KaraokeRemoteClient(
                        sessionId = token.take(8),
                        displayName = session.displayName,
                    )
                }.sortedBy { it.displayName.lowercase() }
        _snapshot.update { it.copy(remotes = list) }
    }

    companion object {
        private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray()
        private val random = SecureRandom()

        fun generateRoomCode(length: Int = 4): String =
            buildString(length) {
                repeat(length) { append(alphabet[random.nextInt(alphabet.size)]) }
            }
    }
}
