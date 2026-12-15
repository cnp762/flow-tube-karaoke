package io.github.aedev.flow.player.surface

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WirelessMirrorTest {
    @Test
    fun `the default display is never a cast sink`() {
        assertThat(
            WirelessMirror.isCastSink(
                MirrorDisplay(isDefault = true, name = "Cast", type = WirelessMirror.TYPE_WIFI),
            ),
        ).isFalse()
    }

    @Test
    fun `hdmi and a nameless second display stay off the cast path`() {
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "HDMI Screen", WirelessMirror.TYPE_WIFI))).isFalse()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "External Display", null))).isFalse()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Display 2", null))).isFalse()
    }

    @Test
    fun `a named wireless display is a cast sink`() {
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Miracast", null))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Smart View", null))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Chromecast", null))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Wi-Fi Display", null))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Screen Cast", null))).isTrue()
    }

    @Test
    fun `type wifi counts only when the name is not a wired output`() {
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Display 2", WirelessMirror.TYPE_WIFI))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Display 2", type = 2))).isFalse()
    }

    @Test
    fun `a tv box with only its panel is not mirroring`() {
        assertThat(
            WirelessMirror.isActive(listOf(MirrorDisplay(isDefault = true, name = "Built-in Screen", type = 1))),
        ).isFalse()
    }

    @Test
    fun `samsung smart view names the tv and uses a wifi display id`() {
        assertThat(
            WirelessMirror.isCastSink(
                MirrorDisplay(
                    isDefault = false,
                    name = "[TV] Samsung 7 Series (49)",
                    type = null,
                    uniqueId = "wifi:fe:03:9f:f1:1f:ee",
                ),
            ),
        ).isTrue()
        assertThat(
            WirelessMirror.isCastSink(
                MirrorDisplay(
                    isDefault = false,
                    name = "HiddenSpace",
                    type = null,
                    uniqueId = "virtual:com.samsung.android.smartmirroring,10251,HiddenSpace,10",
                ),
            ),
        ).isTrue()
    }

    @Test
    fun `an active wifi display session mirrors even when only the panel is listed`() {
        assertThat(
            WirelessMirror.isActive(
                listOf(MirrorDisplay(isDefault = true, name = "Built-in Screen", type = 1)),
                wifiDisplayConnected = true,
            ),
        ).isTrue()
        assertThat(
            WirelessMirror.isActive(
                listOf(MirrorDisplay(isDefault = true, name = "Built-in Screen", type = 1)),
                wifiDisplayConnected = false,
            ),
        ).isFalse()
    }

    @Test
    fun `google cast is a remote presentation, not a wifi display`() {
        assertThat(WirelessMirror.isRemotePresentation(displayId = null)).isFalse()
        assertThat(WirelessMirror.isRemotePresentation(displayId = 0)).isFalse()
        assertThat(WirelessMirror.isRemotePresentation(displayId = 31)).isTrue()
        assertThat(
            WirelessMirror.isActive(
                listOf(MirrorDisplay(isDefault = true, name = "Built-in Screen", type = 1)),
                remotePresentation = true,
            ),
        ).isTrue()
        assertThat(
            WirelessMirror.isCastSink(
                MirrorDisplay(false, "Living Room", null, uniqueId = "virtual:com.google.android.gms,10000,Living Room,4"),
            ),
        ).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Google Cast", null))).isTrue()
        assertThat(WirelessMirror.isCastSink(MirrorDisplay(false, "Nest Hub", null))).isTrue()
    }

    @Test
    fun `a panel plus a cast display is mirroring`() {
        assertThat(
            WirelessMirror.isActive(
                listOf(
                    MirrorDisplay(true, "Built-in Screen", 1),
                    MirrorDisplay(false, "Smart View", null),
                ),
            ),
        ).isTrue()
    }
}
