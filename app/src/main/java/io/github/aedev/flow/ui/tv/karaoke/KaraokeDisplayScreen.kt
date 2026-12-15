package io.github.aedev.flow.ui.tv.karaoke

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.aedev.flow.R
import io.github.aedev.flow.karaoke.KaraokeAddRequest
import io.github.aedev.flow.karaoke.KaraokeQueueItem
import io.github.aedev.flow.karaoke.KaraokeSearchHit
import io.github.aedev.flow.karaoke.KaraokeSession
import io.github.aedev.flow.player.GlobalPlayerState
import io.github.aedev.flow.ui.components.videoplayer.VideoPlayerSurface
import io.github.aedev.flow.ui.screens.player.VideoPlayerViewModel
import io.github.aedev.flow.ui.screens.sync.QrCodeImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HudEnter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -12 }
private val HudExit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -12 }
private val PanelEnter = fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -24 }
private val PanelExit = fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -24 }
private val SearchEnter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.96f)
private val SearchExit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.96f)
private val QrEnter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.92f)
private val QrExit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.92f)

/** Shared karaoke accent — matches remote-web `--primary` (coral, not Material purple). */
internal val KaraokeAccent = Color(0xFFFF4B5C)

/**
 * ISBOX-style Display: full-bleed MV, auto-hiding chrome, translucent up-next,
 * search collapsed to a lens while playing.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun KaraokeDisplayScreen(
    playerViewModel: VideoPlayerViewModel,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val room by KaraokeSession.room.collectAsStateWithLifecycle()
    val video by GlobalPlayerState.currentVideo.collectAsStateWithLifecycle()
    val isPlayingVideo = video != null || room.nowPlaying != null
    var qrPinned by rememberSaveable { mutableStateOf(true) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var hideTick by remember { mutableStateOf(0) }
    val qrSize: Dp = if (isPlayingVideo) 72.dp else 128.dp
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var query by rememberSaveable { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<KaraokeSearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun bumpChrome() {
        chromeVisible = true
        hideTick++
    }

    // While a song is playing, keep the search field collapsed unless the user opens it.
    LaunchedEffect(isPlayingVideo) {
        if (isPlayingVideo) {
            searchOpen = false
            bumpChrome()
        } else {
            // Idle stage owns the hero QR + search CTA — don't stack a second search panel.
            searchOpen = false
            chromeVisible = true
            qrPinned = true
        }
    }

    // Queue + QR (+ HUD): 30s visible → 30s hidden → loop. Tap / search restarts the visible phase.
    LaunchedEffect(isPlayingVideo, searchOpen, hideTick) {
        if (!isPlayingVideo) {
            chromeVisible = true
            return@LaunchedEffect
        }
        if (searchOpen) {
            chromeVisible = true
            return@LaunchedEffect
        }
        while (true) {
            chromeVisible = true
            delay(30_000)
            chromeVisible = false
            delay(30_000)
        }
    }

    fun runSearch(q: String) {
        searchJob?.cancel()
        val trimmed = q.trim()
        if (trimmed.isEmpty()) {
            hits = emptyList()
            searching = false
            searchError = null
            return
        }
        searching = true
        searchError = null
        searchJob =
            scope.launch {
                delay(280)
                runCatching { KaraokeSession.search(trimmed) }
                    .onSuccess { hits = it }
                    .onFailure { searchError = it.message ?: "search_failed" }
                searching = false
            }
    }

    LaunchedEffect(Unit) {
        KaraokeSession.activate(context)
    }

    LaunchedEffect(video?.id) {
        val v = video ?: return@LaunchedEffect
        playerViewModel.playVideo(v)
    }

    DisposableEffect(Unit) {
        val window = (context as? ComponentActivity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val showChrome = !isPlayingVideo || chromeVisible || searchOpen
    // Corner QR only while playing; idle hero already shows a large QR.
    val showQr = isPlayingVideo && qrPinned && showChrome
    val showUpNext = room.queue.isNotEmpty() && showChrome
    val showSearchLens = isPlayingVideo && !searchOpen && showChrome
    val joinUrl = room.joinUrl.ifBlank { "http://0.0.0.0:8765/r/${room.roomCode}" }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {
                    if (isPlayingVideo) bumpChrome()
                },
    ) {
        // Fit + center — keep AR, letterbox if needed. (0=FIT, 1=FILL stretch, 2=ZOOM crop)
        if (video != null) {
            VideoPlayerSurface(
                video = video!!,
                resizeMode = 0, // FIT: contain, centered — no stretch / no side-crop skew
                modifier = Modifier.fillMaxSize(),
                tvInterface = true,
                reclaimSurface = true,
            )
        } else {
            IdleStage(
                joinUrl = joinUrl,
                roomCode = room.roomCode,
                onOpenSearch = {
                    searchOpen = true
                    bumpChrome()
                },
            )
        }

        // Soft scrim only when idle
        if (video == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.45f),
                        ),
                    ),
            )
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = HudEnter,
            exit = HudExit,
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = if (showQr) 120.dp else 20.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).widthIn(max = 520.dp)) {
                    Text(
                        text = stringResource(R.string.app_name_flow_karaoke_wordmark),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = KaraokeAccent,
                    )
                    if (room.nowPlaying != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = room.nowPlaying!!.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        bumpChrome()
                        KaraokeSession.playPause()
                    },
                ) {
                    Text(if (room.playing) "Pause" else "Play", color = Color.White.copy(alpha = 0.85f))
                }
                TextButton(
                    onClick = {
                        bumpChrome()
                        KaraokeSession.skip()
                    },
                ) {
                    Text("Next", color = Color.White.copy(alpha = 0.85f))
                }
                IconButton(
                    onClick = {
                        qrPinned = !qrPinned
                        bumpChrome()
                    },
                ) {
                    Icon(
                        imageVector = if (qrPinned) Icons.Outlined.VisibilityOff else Icons.Outlined.QrCode2,
                        contentDescription =
                            stringResource(
                                if (qrPinned) R.string.karaoke_hide_qr else R.string.karaoke_show_qr,
                            ),
                        tint = Color.White.copy(alpha = 0.85f),
                    )
                }
                TextButton(onClick = onExit) {
                    Text(stringResource(R.string.karaoke_exit), color = Color.White.copy(alpha = 0.7f))
                }
            }
        }

        AnimatedVisibility(
            visible = showQr,
            enter = QrEnter,
            exit = QrExit,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp),
        ) {
            QrPanel(
                joinUrl = joinUrl,
                roomCode = room.roomCode,
                qrSize = qrSize,
            )
        }

        AnimatedVisibility(
            visible = showUpNext,
            enter = PanelEnter,
            exit = PanelExit,
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(y = (-36).dp)
                    .padding(start = 24.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(0.48f),
        ) {
            UpNextPanel(
                queue = room.queue,
                showSearchLens = showSearchLens,
                onOpenSearch = {
                    searchOpen = true
                    bumpChrome()
                },
            )
        }

        // Floating search lens when queue is empty but we're playing
        AnimatedVisibility(
            visible = showSearchLens && room.queue.isEmpty(),
            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
            exit = fadeOut(tween(160)),
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp),
        ) {
            IconButton(
                onClick = {
                    searchOpen = true
                    bumpChrome()
                },
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.karaoke_host_search_hint),
                    tint = Color.White.copy(alpha = 0.9f),
                )
            }
        }

        AnimatedVisibility(
            visible = searchOpen,
            enter = SearchEnter,
            exit = SearchExit,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp)
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
        ) {
            HostSearchPanel(
                query = query,
                onQueryChange = {
                    query = it
                    runSearch(it)
                    bumpChrome()
                },
                onSubmit = {
                    keyboard?.hide()
                    runSearch(query)
                },
                onClose = {
                    if (isPlayingVideo) {
                        searchOpen = false
                        keyboard?.hide()
                        bumpChrome()
                    }
                },
                showClose = isPlayingVideo,
                hits = hits,
                searching = searching,
                error = searchError,
                onAdd = { hit ->
                    KaraokeSession.enqueueHost(
                        KaraokeAddRequest(
                            videoId = hit.videoId,
                            title = hit.title,
                            channelName = hit.channelName,
                            thumbnailUrl = hit.thumbnailUrl,
                            durationSec = hit.durationSec,
                        ),
                    )
                    if (isPlayingVideo) searchOpen = false
                    bumpChrome()
                },
            )
        }
    }
}

@Composable
private fun HostSearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    showClose: Boolean,
    hits: List<KaraokeSearchHit>,
    searching: Boolean,
    error: String?,
    onAdd: (KaraokeSearchHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                },
                trailingIcon = {
                    if (searching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = KaraokeAccent,
                        )
                    }
                },
                placeholder = {
                    Text(stringResource(R.string.karaoke_host_search_hint), color = Color.White.copy(alpha = 0.45f))
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = KaraokeAccent,
                        focusedBorderColor = KaraokeAccent.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    ),
            )
            if (showClose) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White.copy(alpha = 0.8f))
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
        if (hits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 220.dp)) {
                items(hits, key = { it.videoId }) { hit ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAdd(hit) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AsyncImage(
                            model = hit.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.1f)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                hit.title,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                hit.channelName,
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            stringResource(R.string.karaoke_add),
                            color = KaraokeAccent,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpNextPanel(
    queue: List<KaraokeQueueItem>,
    showSearchLens: Boolean,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listMaxHeight = 52.dp * 4

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.32f))
                .padding(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.karaoke_up_next),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.8f),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (showSearchLens) {
                IconButton(
                    onClick = onOpenSearch,
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.karaoke_host_search_hint),
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.heightIn(max = listMaxHeight)) {
            itemsIndexed(queue, key = { _, item -> item.id }) { index, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.1f)),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${index + 1}. ${item.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.addedByName.isNotBlank()) {
                            Text(
                                text = item.addedByName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrPanel(
    joinUrl: String,
    roomCode: String,
    qrSize: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.94f))
                .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QrCodeImage(
            text = joinUrl,
            modifier =
                Modifier
                    .size(qrSize)
                    .clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = roomCode,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = Color.Black,
        )
    }
}

@Composable
private fun IdleStage(
    joinUrl: String,
    roomCode: String,
    onOpenSearch: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF121212),
                        Color(0xFF1A1214),
                        Color(0xFF0E1418),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name_flow_karaoke_wordmark),
                style = MaterialTheme.typography.displaySmall,
                color = KaraokeAccent,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.karaoke_scan_to_join),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(20.dp))
            QrPanel(joinUrl = joinUrl, roomCode = roomCode, qrSize = 148.dp)
            Spacer(Modifier.height(20.dp))
            TextButton(
                onClick = onOpenSearch,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(KaraokeAccent.copy(alpha = 0.2f)),
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = KaraokeAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(R.string.karaoke_host_search_hint),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
