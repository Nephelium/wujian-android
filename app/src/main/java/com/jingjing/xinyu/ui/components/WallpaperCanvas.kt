package com.jingjing.xinyu.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.settings.WallpaperPreferences
import com.jingjing.xinyu.data.settings.effectiveWallpaperKey
import kotlinx.coroutines.delay
import java.time.LocalTime

data class WallpaperArtwork(val key: String, val title: String, val subtitle: String, @DrawableRes val resource: Int)

val wallpaperCatalog = listOf(
    WallpaperArtwork("builtin:mist-lake", "雾起时", "清晨 · 湖与远山", R.drawable.wallpaper_mist_lake),
    WallpaperArtwork("builtin:glass-garden", "光的花房", "白天 · 草木与微风", R.drawable.wallpaper_glass_garden),
    WallpaperArtwork("builtin:lavender-tide", "晚潮", "黄昏 · 淡紫色的海", R.drawable.wallpaper_lavender_tide),
    WallpaperArtwork("builtin:moonlit-shore", "月亮来信", "深夜 · 潮声与星光", R.drawable.wallpaper_moonlit_shore),
    WallpaperArtwork("chat-dawn-01", "窗边晨光", "清晨 · 原有画廊", R.drawable.wujian_chat_01_dawn),
    WallpaperArtwork("chat-day-01", "白日漫游", "白天 · 原有画廊", R.drawable.wujian_chat_02_day),
    WallpaperArtwork("chat-dusk-01", "暮色温柔", "黄昏 · 原有画廊", R.drawable.wujian_chat_03_dusk),
    WallpaperArtwork("chat-night-01", "静夜", "深夜 · 原有画廊", R.drawable.wujian_chat_04_night),
    WallpaperArtwork("builtin:meadow", "风过草地", "梦境 · 草地", R.drawable.wujian_dream_02_meadow),
    WallpaperArtwork("builtin:pond", "池边小憩", "梦境 · 池塘", R.drawable.wujian_dream_03_pond),
    WallpaperArtwork("builtin:clouds", "云的形状", "梦境 · 云海", R.drawable.wujian_dream_06_clouds),
    WallpaperArtwork("builtin:library", "翻过一页", "白天 · 图书馆", R.drawable.wujian_time_10_day_library),
)

fun wallpaperArtworkForKey(key: String): WallpaperArtwork = wallpaperCatalog.firstOrNull { it.key == key }
    ?: if (key.startsWith("chat-background-")) wallpaperCatalog[4 + (key.hashCode().toLong().let { kotlin.math.abs(it) } % 4).toInt()]
    else wallpaperCatalog.first()

val LocalWallpaperPreferences = staticCompositionLocalOf { WallpaperPreferences() }

@Composable
fun WallpaperImage(
    selection: String = "global",
    preferences: WallpaperPreferences = LocalWallpaperPreferences.current,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    val time by produceState(LocalTime.now()) { while (true) { value = LocalTime.now(); delay(60_000) } }
    val key = effectiveWallpaperKey(selection, preferences, time)
    val custom = preferences.library.firstOrNull { "custom:${it.id}" == key }
    if (custom != null) LocalFileImage(custom.path, custom.name, modifier, alignment = alignment)
    else {
        val artwork = wallpaperArtworkForKey(key)
        Image(painterResource(artwork.resource), artwork.title, modifier, contentScale = ContentScale.Crop, alignment = alignment)
    }
}

@Composable
fun WallpaperCanvas(
    selection: String = "global",
    preferences: WallpaperPreferences = LocalWallpaperPreferences.current,
    veil: Float = preferences.veilPercent / 100f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .35f
    Box(modifier.background(MaterialTheme.colorScheme.background)) {
        WallpaperImage(selection, preferences, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = if (dark) maxOf(.72f, veil) else veil)))
        content()
    }
}
