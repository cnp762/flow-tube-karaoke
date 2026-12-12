package io.github.aedev.flow.ui.components.videoplayer

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.aedev.flow.player.surface.MirrorDisplay
import io.github.aedev.flow.player.surface.WirelessMirror

/** Displays this device is currently showing, for [WirelessMirror]. Missing `getType()` stays null. */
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

/** True only while a wireless cast sink is attached. A TV panel or HDMI output stays false. */
@Composable
fun rememberWirelessMirror(): Boolean {
    val context = LocalContext.current
    var active by remember { mutableStateOf(WirelessMirror.isActive(context.mirrorDisplays())) }
    DisposableEffect(context) {
        val manager = context.getSystemService(DisplayManager::class.java)
        if (manager == null) return@DisposableEffect onDispose { }
        val listener =
            object : DisplayManager.DisplayListener {
                private fun refresh() {
                    active = WirelessMirror.isActive(context.mirrorDisplays())
                }

                override fun onDisplayAdded(displayId: Int) = refresh()

                override fun onDisplayRemoved(displayId: Int) = refresh()

                override fun onDisplayChanged(displayId: Int) = refresh()
            }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        active = WirelessMirror.isActive(context.mirrorDisplays())
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return active
}
