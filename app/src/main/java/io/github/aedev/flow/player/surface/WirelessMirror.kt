package io.github.aedev.flow.player.surface

data class MirrorDisplay(
    val isDefault: Boolean,
    val name: String,
    val type: Int?,
    val uniqueId: String? = null,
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
            "smartmirroring",
            "google cast",
            "nest hub",
        )

    /**
     * Miracast is a Wi-Fi Display session ([wifiDisplayConnected] or [TYPE_WIFI]). Google Cast does
     * not use that session: the system selects a remote video route whose presentation display is
     * not the built-in panel. [remotePresentation] is that case. A TV box's own panel stays off.
     */
    fun isActive(
        displays: List<MirrorDisplay>,
        wifiDisplayConnected: Boolean = false,
        remotePresentation: Boolean = false,
    ): Boolean = wifiDisplayConnected || remotePresentation || displays.any(::isCastSink)

    /** A MediaRouter video route is on another screen. The built-in panel is display 0. */
    fun isRemotePresentation(displayId: Int?): Boolean = displayId != null && displayId != 0

    fun isCastSink(display: MirrorDisplay): Boolean {
        if (display.isDefault) return false
        val name = display.name.lowercase()
        if (name.contains("hdmi") || name.contains("external") || name.contains("panel")) return false
        val unique = display.uniqueId?.lowercase().orEmpty()
        // Samsung Smart View names the sink after the TV, for example "[TV] Samsung 7 Series (49)",
        // and the id starts with "wifi:" or belongs to com.samsung.android.smartmirroring.
        if (unique.startsWith("wifi:") || unique.contains("smartmirroring")) return true
        // Google Cast's mirroring display is owned by Play services. A plain virtual display is not.
        if (unique.contains("com.google.android.gms")) return true
        if (name.startsWith("[tv]")) return true
        if (NAME_MARKERS.any { name.contains(it) }) return true
        return display.type == TYPE_WIFI
    }
}
