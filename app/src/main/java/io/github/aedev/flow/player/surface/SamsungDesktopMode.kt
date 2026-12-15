package io.github.aedev.flow.player.surface

/**
 * Samsung DeX sets a hidden configuration field, and some desktop modes also set the public
 * desk ui-mode. A TV box reports television mode and has neither, so it stays on SurfaceView.
 */
object SamsungDesktopMode {
    fun isEnabled(
        mode: Int?,
        enabledConstant: Int?,
    ): Boolean = mode != null && enabledConstant != null && mode == enabledConstant

    /** [android.content.res.Configuration.UI_MODE_TYPE_DESK] is 2, masked by the low nibble. */
    fun isDeskUiMode(uiMode: Int): Boolean = uiMode and 0x0f == 0x02
}
