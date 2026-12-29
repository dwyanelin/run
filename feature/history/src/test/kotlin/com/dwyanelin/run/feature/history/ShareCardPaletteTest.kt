package com.dwyanelin.run.feature.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShareCardPaletteTest {
    @Test
    fun `resolves distinct dark and light opaque poster palettes`() {
        val dark = ShareCardPalette.resolve(isDarkTheme = true, isTransparent = false)
        val light = ShareCardPalette.resolve(isDarkTheme = false, isTransparent = false)

        assertFalse(dark.isTransparent)
        assertFalse(light.isTransparent)
        assertNotEquals(dark.bgTop, light.bgTop)
        assertNotEquals(dark.surface, light.surface)
        assertNotEquals(dark.running, light.running)
        assertNotEquals(dark.textPrimary, light.textPrimary)
    }

    @Test
    fun `keeps transparent sticker palette identical and high-contrast across themes`() {
        val stickerInDark = ShareCardPalette.resolve(isDarkTheme = true, isTransparent = true)
        val stickerInLight = ShareCardPalette.resolve(isDarkTheme = false, isTransparent = true)

        assertTrue(stickerInDark.isTransparent)
        assertEquals(stickerInDark, stickerInLight)
        assertEquals(stickerInLight.textPrimary, stickerInLight.textSecondary)
    }
}
