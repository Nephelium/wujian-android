package com.jingjing.xinyu.data.settings

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime

class WallpaperPreferencesTest {
    @Test fun oldSettingsStayValidAndLibraryPathsRemapWithoutLosingSelection() {
        assertEquals(WallpaperPreferences(), WallpaperPreferencesCodec.decode("{}"))
        val preferences = WallpaperPreferences("custom:a", "global", 65, listOf(UserWallpaper("a", "海", "/old/a.jpg")))
        val restored = WallpaperPreferencesCodec.decode(WallpaperPreferencesCodec.remap(WallpaperPreferencesCodec.encode(preferences), mapOf("/old/a.jpg" to "/new/a.jpg")))
        assertEquals("custom:a", effectiveWallpaperKey("global", restored, LocalTime.NOON))
        assertEquals("/new/a.jpg", restored.library.single().path)
        assertEquals("builtin:moonlit-shore", effectiveWallpaperKey("auto", restored, LocalTime.of(23,0)))
        assertEquals("builtin:glass-garden", effectiveWallpaperKey("auto", restored, LocalTime.NOON))
    }
}
