package com.jingjing.xinyu.data.settings

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime

data class UserWallpaper(val id: String, val name: String, val path: String)

data class WallpaperPreferences(
    val globalKey: String = "auto",
    val widgetKey: String = "global",
    val veilPercent: Int = 55,
    val library: List<UserWallpaper> = emptyList(),
)

object WallpaperPreferencesCodec {
    fun decode(value: String): WallpaperPreferences = runCatching {
        val json = JSONObject(value)
        val library = json.optJSONArray("library") ?: JSONArray()
        WallpaperPreferences(
            globalKey = json.optString("globalKey", "auto"),
            widgetKey = json.optString("widgetKey", "global"),
            veilPercent = json.optInt("veilPercent", 55).coerceIn(35, 90),
            library = (0 until library.length()).map { index ->
                val item = library.getJSONObject(index)
                UserWallpaper(item.getString("id"), item.optString("name", "自己的风景"), item.getString("path"))
            }.distinctBy { it.id },
        )
    }.getOrDefault(WallpaperPreferences())

    fun encode(value: WallpaperPreferences): String = JSONObject()
        .put("globalKey", value.globalKey).put("widgetKey", value.widgetKey)
        .put("veilPercent", value.veilPercent.coerceIn(35, 90))
        .put("library", JSONArray().apply {
            value.library.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("path", it.path)) }
        }).toString()

    fun remap(value: String, paths: Map<String, String>): String = decode(value).let { preferences ->
        encode(preferences.copy(library = preferences.library.map { it.copy(path = paths[it.path] ?: it.path) }))
    }
}

fun effectiveWallpaperKey(selection: String, preferences: WallpaperPreferences, time: LocalTime): String {
    val requested = if (selection == "global" || selection.isBlank()) preferences.globalKey else selection
    if (requested != "auto" && requested != "global") return requested
    return when (time.hour) {
        in 5..9 -> "builtin:mist-lake"
        in 10..16 -> "builtin:glass-garden"
        in 17..20 -> "builtin:lavender-tide"
        else -> "builtin:moonlit-shore"
    }
}
