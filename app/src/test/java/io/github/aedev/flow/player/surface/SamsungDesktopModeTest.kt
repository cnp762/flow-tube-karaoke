package io.github.aedev.flow.player.surface

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SamsungDesktopModeTest {
    @Test
    fun `desktop mode matches only the enabled constant`() {
        assertThat(SamsungDesktopMode.isEnabled(mode = 1, enabledConstant = 1)).isTrue()
        assertThat(SamsungDesktopMode.isEnabled(mode = 0, enabledConstant = 1)).isFalse()
        assertThat(SamsungDesktopMode.isEnabled(mode = null, enabledConstant = 1)).isFalse()
        assertThat(SamsungDesktopMode.isEnabled(mode = 1, enabledConstant = null)).isFalse()
    }

    @Test
    fun `desk ui mode is not television or a normal phone`() {
        assertThat(SamsungDesktopMode.isDeskUiMode(0x02)).isTrue()
        assertThat(SamsungDesktopMode.isDeskUiMode(0x21)).isFalse()
        assertThat(SamsungDesktopMode.isDeskUiMode(0x04)).isFalse()
    }
}
