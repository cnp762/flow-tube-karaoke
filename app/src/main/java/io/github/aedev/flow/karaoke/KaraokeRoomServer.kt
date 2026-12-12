package io.github.aedev.flow.karaoke

import android.content.res.AssetManager
import android.util.Log
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.header
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.options
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArraySet

/**
 * LAN HTTP + WebSocket RoomServer hosted on the TV Box.
 * Serves the remote SPA from `assets/karaoke-remote/` and proxies search/queue APIs.
 */
class KaraokeRoomServer(
    private val room: KaraokeRoomState,
    private val bridge: KaraokePlaybackBridge,
    private val assets: AssetManager,
    private val scope: CoroutineScope,
    private val port: Int = KARAOKE_DEFAULT_PORT,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private var server: EmbeddedServer<*, *>? = null
    private val sockets = CopyOnWriteArraySet<DefaultWebSocketServerSession>()
    private val broadcastMutex = Mutex()
    private var broadcastJob: kotlinx.coroutines.Job? = null

    suspend fun start(): Int {
        stop()
        val e =
            embeddedServer(CIO, host = "0.0.0.0", port = port) {
                install(WebSockets) {
                    pingPeriodMillis = 15_000
                    timeoutMillis = 45_000
                }
                routing {
                    options("/{...}") {
                        applyCors(call)
                        call.respondText("", status = HttpStatusCode.NoContent)
                    }
                    get("/health") {
                        applyCors(call)
                        call.respondText("""{"ok":true}""", ContentType.Application.Json)
                    }
                    get("/room") {
                        applyCors(call)
                        call.respondText(json.encodeToString(room.snapshot.value), ContentType.Application.Json)
                    }
                    post("/session") {
                        applyCors(call)
                        val body = runCatching { json.decodeFromString<KaraokeSessionRequest>(call.receiveText()) }.getOrNull()
                        val created = room.createSession(body?.displayName.orEmpty())
                        if (created == null) {
                            call.respondText(
                                """{"error":"display_name_required"}""",
                                ContentType.Application.Json,
                                HttpStatusCode.BadRequest,
                            )
                            return@post
                        }
                        call.respondText(json.encodeToString(created), ContentType.Application.Json)
                    }
                    get("/search") {
                        applyCors(call)
                        val raw = call.request.queryParameters["q"].orEmpty()
                        val karaokeOnly =
                            call.request.queryParameters["karaoke"]
                                ?.let { it == "1" || it.equals("true", ignoreCase = true) }
                                ?: false
                        val q =
                            if (karaokeOnly && raw.isNotBlank() && !raw.contains("karaoke", ignoreCase = true)) {
                                "$raw karaoke"
                            } else {
                                raw
                            }
                        val hits = bridge.search(q)
                        call.respondText(json.encodeToString(hits), ContentType.Application.Json)
                    }
                    post("/control") {
                        applyCors(call)
                        val token = readSession(call)
                        if (!room.isValidSession(token)) {
                            call.respondText("""{"error":"unauthorized"}""", ContentType.Application.Json, HttpStatusCode.Unauthorized)
                            return@post
                        }
                        val body = runCatching { json.decodeFromString<KaraokeControlRequest>(call.receiveText()) }.getOrNull()
                        val action = body?.action?.lowercase()?.trim().orEmpty()
                        when (action) {
                            "toggle" -> bridge.playPause()
                            "next" -> bridge.skip()
                            "restart" -> bridge.restart()
                            "vol_up" -> bridge.volumeUp()
                            "vol_down" -> bridge.volumeDown()
                            else -> {
                                call.respondText(
                                    """{"error":"bad_action"}""",
                                    ContentType.Application.Json,
                                    HttpStatusCode.BadRequest,
                                )
                                return@post
                            }
                        }
                        call.respondText(json.encodeToString(room.snapshot.value), ContentType.Application.Json)
                    }
                    post("/queue") {
                        applyCors(call)
                        val token = readSession(call)
                        if (!room.isValidSession(token)) {
                            call.respondText("""{"error":"unauthorized"}""", ContentType.Application.Json, HttpStatusCode.Unauthorized)
                            return@post
                        }
                        val body = runCatching { json.decodeFromString<KaraokeAddRequest>(call.receiveText()) }.getOrNull()
                        if (body == null || body.videoId.isBlank()) {
                            call.respondText("""{"error":"bad_request"}""", ContentType.Application.Json, HttpStatusCode.BadRequest)
                            return@post
                        }
                        bridge.enqueue(body, token!!)
                        call.respondText(json.encodeToString(room.snapshot.value), ContentType.Application.Json)
                    }
                    patch("/queue/{id}") {
                        applyCors(call)
                        val token = readSession(call)
                        val id = call.parameters["id"].orEmpty()
                        if (!room.isValidSession(token)) {
                            call.respondText("""{"error":"unauthorized"}""", ContentType.Application.Json, HttpStatusCode.Unauthorized)
                            return@patch
                        }
                        val patch =
                            runCatching { json.decodeFromString<KaraokeQueuePatch>(call.receiveText()) }
                                .getOrDefault(KaraokeQueuePatch(action = "top"))
                        val action = patch.action.lowercase().ifBlank { "top" }
                        val ok = room.moveQueueItem(id, action, token, host = false)
                        call.respondText(
                            json.encodeToString(room.snapshot.value),
                            ContentType.Application.Json,
                            if (ok) HttpStatusCode.OK else HttpStatusCode.Forbidden,
                        )
                    }
                    delete("/queue/{id}") {
                        applyCors(call)
                        val token = readSession(call)
                        val id = call.parameters["id"].orEmpty()
                        if (!room.isValidSession(token)) {
                            call.respondText("""{"error":"unauthorized"}""", ContentType.Application.Json, HttpStatusCode.Unauthorized)
                            return@delete
                        }
                        val ok = room.removeFromQueue(id, token, host = false)
                        call.respondText(
                            json.encodeToString(room.snapshot.value),
                            ContentType.Application.Json,
                            if (ok) HttpStatusCode.OK else HttpStatusCode.Forbidden,
                        )
                    }
                    get("/") { serveRemote(call, "index.html") }
                    get("/r/{code}") { serveRemote(call, "index.html") }
                    get("/assets/{file}") { serveRemote(call, "assets/${call.parameters["file"]}") }
                    get("/assets/{dir}/{file}") {
                        serveRemote(call, "assets/${call.parameters["dir"]}/${call.parameters["file"]}")
                    }
                    get("/{file}") {
                        val file = call.parameters["file"].orEmpty()
                        if (file.contains("..") || file.contains('/')) {
                            call.respondText("Not found", status = HttpStatusCode.NotFound)
                        } else {
                            serveRemote(call, file)
                        }
                    }
                    webSocket("/ws") {
                        sockets.add(this)
                        var boundToken: String? = null
                        try {
                            send(Frame.Text(json.encodeToString(KaraokeWsEnvelope(type = "room", room = room.snapshot.value))))
                            for (frame in incoming) {
                                if (frame !is Frame.Text) continue
                                val text = frame.readText()
                                if (text.contains("\"ping\"")) {
                                    send(Frame.Text("""{"type":"pong"}"""))
                                    continue
                                }
                                val hello = runCatching { json.decodeFromString<KaraokeWsHello>(text) }.getOrNull()
                                if (hello != null &&
                                    (hello.type == "session" || hello.type == "hello") &&
                                    hello.token.isNotBlank()
                                ) {
                                    if (room.markPresent(hello.token)) {
                                        boundToken = hello.token
                                        send(
                                            Frame.Text(
                                                json.encodeToString(KaraokeWsEnvelope(type = "room", room = room.snapshot.value)),
                                            ),
                                        )
                                    }
                                }
                            }
                        } finally {
                            boundToken?.let { room.markAbsent(it) }
                            sockets.remove(this)
                        }
                    }
                }
            }
        e.start(wait = false)
        server = e
        val bound =
            e.engine
                .resolvedConnectors()
                .first()
                .port
        broadcastJob =
            scope.launch {
                room.snapshot.collectLatest { snap ->
                    broadcast(KaraokeWsEnvelope(type = "room", room = snap))
                }
            }
        Log.i(TAG, "Karaoke RoomServer listening on 0.0.0.0:$bound")
        return bound
    }

    fun stop() {
        broadcastJob?.cancel()
        broadcastJob = null
        runCatching { server?.stop(gracePeriodMillis = 0, timeoutMillis = 500) }
        server = null
        sockets.clear()
    }

    private fun readSession(call: ApplicationCall): String? =
        call.request.header("X-Session")
            ?: call.request.header(HttpHeaders.Authorization)?.removePrefix("Bearer ")?.trim()

    private fun applyCors(call: ApplicationCall) {
        call.response.header(HttpHeaders.AccessControlAllowOrigin, "*")
        call.response.header(HttpHeaders.AccessControlAllowHeaders, "Content-Type, Authorization, X-Session")
        call.response.header(HttpHeaders.AccessControlAllowMethods, "GET,POST,PATCH,DELETE,OPTIONS")
    }

    private suspend fun serveRemote(
        call: ApplicationCall,
        relative: String,
    ) {
        applyCors(call)
        val path = relative.trimStart('/')
        val bytes =
            runCatching { assets.open("karaoke-remote/$path").use { it.readBytes() } }.getOrNull()
                ?: runCatching { assets.open("karaoke-remote/index.html").use { it.readBytes() } }.getOrNull()
        if (bytes == null) {
            call.respondText(
                """<!doctype html><html><body style="font-family:sans-serif;background:#121212;color:#eee;padding:2rem">
                <h1>Flow Karaoke</h1><p>Remote UI assets missing. Build <code>remote-web</code> into
                <code>app/src/main/assets/karaoke-remote</code>.</p>
                <p>API is up — try <a href="/health">/health</a> and <a href="/room">/room</a>.</p>
                </body></html>""",
                ContentType.Text.Html,
            )
            return
        }
        call.respondBytes(bytes, contentTypeFor(path))
    }

    private fun contentTypeFor(path: String): ContentType =
        when {
            path.endsWith(".html") -> ContentType.Text.Html
            path.endsWith(".js") -> ContentType.Text.JavaScript
            path.endsWith(".css") -> ContentType.Text.CSS
            path.endsWith(".svg") -> ContentType.Image.SVG
            path.endsWith(".png") -> ContentType.Image.PNG
            path.endsWith(".json") -> ContentType.Application.Json
            path.endsWith(".woff2") -> ContentType("font", "woff2")
            else -> ContentType.Application.OctetStream
        }

    private suspend fun broadcast(envelope: KaraokeWsEnvelope) {
        val text = json.encodeToString(envelope)
        broadcastMutex.withLock {
            val dead = mutableListOf<DefaultWebSocketServerSession>()
            for (socket in sockets) {
                runCatching { socket.send(Frame.Text(text)) }.onFailure { dead.add(socket) }
            }
            dead.forEach { sockets.remove(it) }
        }
    }

    companion object {
        private const val TAG = "KaraokeRoomServer"
    }
}
