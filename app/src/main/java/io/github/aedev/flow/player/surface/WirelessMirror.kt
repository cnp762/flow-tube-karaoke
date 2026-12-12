package io.github.aedev.flow.player.surface

data class MirrorDisplay(
    val isDefault: Boolean,
    val name: String,
    val type: Int?,
)

/**
 * Decides whether a display is a wireless screen mirror. HDMI, the panel, and any display we
 * cannot identify stay off this path so a TV box keeps its SurfaceView.
 */
object WirelessMirror {
    /** Hidden [android.view.Display] TYPE_WIFI. Wired HDMI is TYPE_EXTERNAL (2) and must not match. */
    const val TYPE_WIFI = 3

    private val NAME_MARKERS =
        listOf(
            "miracast",
            "chromecast",
            "smart view",
            "smartview",
            "wifi display",
            "wi-fi display",
            "wireless display",
            "screencast",
            "screen cast",
        )

    fun isActive(displays: List<MirrorDisplay>): Boolean = displays.any(::isCastSink)

    fun isCastSink(display: MirrorDisplay): Boolean {
        if (display.isDefault) return false
        val name = display.name.lowercase()
        if (name.contains("hdmi") || name.contains("external") || name.contains("panel")) return false
        if (NAME_MARKERS.any { name.contains(it) }) return true
        return display.type == TYPE_WIFI
    }
}
