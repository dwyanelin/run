package com.dwyanelin.run.feature.history

internal data class ShareCardPalette(
    val bgTop: Int,
    val bgBottom: Int,
    val surface: Int,
    val surfaceTransparent: Int,
    val surfaceContainer: Int,
    val border: Int,
    val running: Int,
    val walking: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val shadow: Int,
    val vignetteTop: Int,
    val vignetteBottom: Int,
    val isTransparent: Boolean
) {
    companion object {
        private val DARK_POSTER = ShareCardPalette(
            bgTop = 0xFF0E1116.toInt(),
            bgBottom = 0xFF131A24.toInt(),
            surface = 0xFF161B22.toInt(),
            surfaceTransparent = 0x00161B22,
            surfaceContainer = 0xFF1F2630.toInt(),
            border = 0xFF2D3644.toInt(),
            running = 0xFFA8FF60.toInt(),
            walking = 0xFFFFB74D.toInt(),
            textPrimary = 0xFFF0F6FC.toInt(),
            textSecondary = 0xFFB1BAC4.toInt(),
            shadow = 0xB3000000.toInt(),
            vignetteTop = 0x1A0E1116,
            vignetteBottom = 0xCC0E1116.toInt(),
            isTransparent = false
        )

        private val LIGHT_POSTER = ShareCardPalette(
            bgTop = 0xFFF6F8FA.toInt(),
            bgBottom = 0xFFEAEEF3.toInt(),
            surface = 0xFFFFFFFF.toInt(),
            surfaceTransparent = 0x00FFFFFF,
            surfaceContainer = 0xFFFFFFFF.toInt(),
            border = 0xFFCBD5E1.toInt(),
            running = 0xFF157A2E.toInt(),
            walking = 0xFFB45309.toInt(),
            textPrimary = 0xFF0F172A.toInt(),
            textSecondary = 0xFF475569.toInt(),
            shadow = 0xB3000000.toInt(),
            vignetteTop = 0x00F6F8FA,
            vignetteBottom = 0x4DF6F8FA,
            isTransparent = false
        )

        private val TRANSPARENT_STICKER = DARK_POSTER.copy(
            textSecondary = 0xFFF0F6FC.toInt(),
            isTransparent = true
        )

        fun resolve(isDarkTheme: Boolean, isTransparent: Boolean): ShareCardPalette = when {
            isTransparent -> TRANSPARENT_STICKER
            isDarkTheme -> DARK_POSTER
            else -> LIGHT_POSTER
        }
    }
}
