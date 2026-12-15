package io.github.aedev.flow.ui.components.videoplayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import io.github.aedev.flow.player.surface.MirrorDisplay
import io.github.aedev.flow.player.surface.SamsungDesktopMode
import io.github.aedev.flow.player.surface.WirelessMirror

private const val WIFI_DISPLAY_STATUS_CHANGED = "android.hardware.display.action.WIFI_DISPLAY_STATUS_CHANGED"

/**
 * Displays this device is currently showing, for [WirelessMirror]. `getType()` is hidden and stays
 * null when the lookup is blocked. `getUniqueId()` is blocked on this app's target SDK, so the id
 * is left empty rather than calling it on every display change.
 */
fun Context.mirrorDisplays(): List<MirrorDisplay> {
    val manager = getSystemService(DisplayManager::class.java) ?: return emptyList()
    return manager.displays.map { display ->
        MirrorDisplay(
            isDefault = display.displayId == Display.DEFAULT_DISPLAY,
            name = display.name.orEmpty(),
            type = runCatching { display.javaClass.getMethod("getType").invoke(display) as Int }.getOrNull(),
        )
    }
}

/**
 * True while Google Cast (or another system cast) is presenting video on a screen that is not the
 * built-in panel. Miracast uses [isWifiDisplayConnected] instead. Audio-only cast does not match
 * [MediaRouter.ROUTE_TYPE_LIVE_VIDEO], so a speaker route leaves the TV SurfaceView alone.
 */
fun Context.isRemoteVideoCast(): Boolean =
    runCatching {
        val router = getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter ?: return false
        val display = router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)?.presentationDisplay
        WirelessMirror.isRemotePresentation(display?.displayId)
    }.getOrDefault(false)

/**
 * True while a Wi-Fi Display session is actually connected. Samsung Smart View uses that session
 * and often names the sink after the TV, so the display list alone is not enough. A missing hidden
 * API stays false, which is the TV box case.
 */
fun Context.isWifiDisplayConnected(): Boolean =
    runCatching {
        val manager = getSystemService(DisplayManager::class.java) ?: return false
        val status = manager.javaClass.getMethod("getWifiDisplayStatus").invoke(manager) ?: return false
        status.javaClass.getMethod("getActiveDisplay").invoke(status) != null
    }.getOrDefault(false)

/**
 * Samsung DeX punches a black hole through a SurfaceView. The hidden field is absent on a TV box,
 * and a failed lookup stays false.
 */
fun Context.isSamsungDesktopMode(): Boolean {
    val config = resources.configuration
    if (SamsungDesktopMode.isDeskUiMode(config.uiMode)) return true
    return runCatching {
        val cls = config.javaClass
        val current = cls.intField("semDesktopModeEnabled", config) ?: return false
        val enabled = cls.intField("SEM_DESKTOP_MODE_ENABLED", null) ?: 1
        SamsungDesktopMode.isEnabled(current, enabled)
    }.getOrDefault(false)
}

private fun Class<*>.intField(name: String, target: Any?): Int? {
    val field =
        runCatching { getField(name) }.getOrNull()
            ?: runCatching { getDeclaredField(name).apply { isAccessible = true } }.getOrNull()
            ?: return null
    return runCatching { field.getInt(target) }.getOrNull()
}

/** True while screen-cast or Samsung DeX needs a TextureView. A plain TV panel stays false. */
@Composable
fun rememberTextureViewRequired(): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val desktop =
        remember(configuration.uiMode, configuration.screenWidthDp, configuration.screenHeightDp) {
            context.isSamsungDesktopMode()
        }
    return desktop || rememberWirelessMirror()
}

/** True only while a wireless cast sink is attached. A TV panel or HDMI output stays false. */
@Composable
fun rememberWirelessMirror(): Boolean {
    val context = LocalContext.current
    fun current(): Boolean =
        WirelessMirror.isActive(
            context.mirrorDisplays(),
            wifiDisplayConnected = context.isWifiDisplayConnected(),
            remotePresentation = context.isRemoteVideoCast(),
        )
    var active by remember { mutableStateOf(current()) }
    DisposableEffect(context) {
        val manager = context.getSystemService(DisplayManager::class.java)
        if (manager == null) return@DisposableEffect onDispose { }
        fun refresh() {
            active = current()
        }
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = refresh()

                override fun onDisplayRemoved(displayId: Int) = refresh()

                override fun onDisplayChanged(displayId: Int) = refresh()
            }
        val wifiDisplay =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    active = current()
                }
            }
        val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
        val castRoutes =
            object : MediaRouter.SimpleCallback() {
                override fun onRouteSelected(
                    router: MediaRouter,
                    type: Int,
                    info: MediaRouter.RouteInfo,
                ) = refresh()

                override fun onRouteUnselected(
                    router: MediaRouter,
                    type: Int,
                    info: MediaRouter.RouteInfo,
                ) = refresh()

                override fun onRoutePresentationDisplayChanged(
                    router: MediaRouter,
                    info: MediaRouter.RouteInfo,
                ) = refresh()
            }
        router?.addCallback(MediaRouter.ROUTE_TYPE_LIVE_VIDEO, castRoutes)
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        val filter = IntentFilter(WIFI_DISPLAY_STATUS_CHANGED)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(wifiDisplay, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(wifiDisplay, filter)
            }
        }
        active = current()
        onDispose {
            router?.removeCallback(castRoutes)
            manager.unregisterDisplayListener(listener)
            runCatching { context.unregisterReceiver(wifiDisplay) }
        }
    }
    return active
}
