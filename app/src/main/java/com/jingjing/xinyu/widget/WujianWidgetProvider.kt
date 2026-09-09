package com.jingjing.xinyu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.R
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.data.settings.ThemePreference
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.data.settings.effectiveWallpaperKey
import com.jingjing.xinyu.domain.model.CalendarItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class WujianWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAsync(context, appWidgetManager, appWidgetIds, compactProvider = false, goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_EVENT) {
            toggleEventAsync(context, intent, goAsync())
            return
        }
        if (intent.action == ACTION_NEXT_EVENT) {
            val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val preferences = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                preferences.edit().putInt("event-index-$widgetId", preferences.getInt("event-index-$widgetId", 0) + 1).apply()
                updateAsync(context, AppWidgetManager.getInstance(context), intArrayOf(widgetId), false, goAsync())
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateAsync(context, appWidgetManager, intArrayOf(appWidgetId), compactProvider = false, goAsync())
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { editor.remove("event-index-$it") }
        editor.apply()
    }

    companion object {
        const val EXTRA_LAUNCH_TARGET = "wujian_launch_target"
        const val TARGET_HOME = "home"
        const val TARGET_CALENDAR = "calendar"
        const val TARGET_COMPANION = "companion"
        const val ACTION_NEXT_EVENT = "com.jingjing.xinyu.widget.NEXT_EVENT"
        const val ACTION_TOGGLE_EVENT = "com.jingjing.xinyu.widget.TOGGLE_EVENT"
        const val EXTRA_EVENT_ID = "wujian_event_id"
        const val WIDGET_PREFS = "wujian-widget-state"

        fun requestUpdate(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { refreshNow(context.applicationContext) }
            }
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WujianWidgetProvider::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isNotEmpty()) {
                context.sendBroadcast(Intent(context, WujianWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, widgetIds))
            }
            val compactComponent = ComponentName(context, WujianCompactWidgetProvider::class.java)
            val compactIds = manager.getAppWidgetIds(compactComponent)
            if (compactIds.isNotEmpty()) {
                context.sendBroadcast(Intent(context, WujianCompactWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, compactIds))
            }
        }

        suspend fun refreshNow(context: Context) = withContext(Dispatchers.IO) {
            val manager = AppWidgetManager.getInstance(context)
            updateWidgets(
                context,
                manager,
                manager.getAppWidgetIds(ComponentName(context, WujianWidgetProvider::class.java)),
                compactProvider = false,
            )
            updateWidgets(
                context,
                manager,
                manager.getAppWidgetIds(ComponentName(context, WujianCompactWidgetProvider::class.java)),
                compactProvider = true,
            )
        }
    }
}

class WujianCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAsync(context, appWidgetManager, appWidgetIds, compactProvider = true, goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WujianWidgetProvider.ACTION_TOGGLE_EVENT) {
            toggleEventAsync(context, intent, goAsync())
            return
        }
        if (intent.action == WujianWidgetProvider.ACTION_NEXT_EVENT) {
            val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val preferences = context.getSharedPreferences(WujianWidgetProvider.WIDGET_PREFS, Context.MODE_PRIVATE)
                preferences.edit().putInt("event-index-$widgetId", preferences.getInt("event-index-$widgetId", 0) + 1).apply()
                updateAsync(context, AppWidgetManager.getInstance(context), intArrayOf(widgetId), true, goAsync())
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateAsync(context, appWidgetManager, intArrayOf(appWidgetId), compactProvider = true, goAsync())
    }
}

private fun updateAsync(
    context: Context,
    manager: AppWidgetManager,
    ids: IntArray,
    compactProvider: Boolean,
    pendingResult: android.content.BroadcastReceiver.PendingResult,
) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            updateWidgets(context, manager, ids, compactProvider)
        } finally {
            pendingResult.finish()
        }
    }
}

private suspend fun updateWidgets(
    context: Context,
    manager: AppWidgetManager,
    ids: IntArray,
    compactProvider: Boolean,
) {
    if (ids.isEmpty()) return
    val container = (context.applicationContext as WujianApplication).container
    val now = LocalDateTime.now()
    val events = selectWidgetSchedules(container.repository.calendarItems.first(), now.toLocalDate())
    val settings = container.settingsRepository.settings.first()
    ids.forEach { widgetId ->
        val options = manager.getAppWidgetOptions(widgetId)
        val minWidth = options.getInt(
            AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            if (compactProvider) COMPACT_DEFAULT_WIDTH_DP else EXPANDED_MIN_WIDTH_DP,
        )
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        val expandedLayout = shouldUseExpandedWidgetLayout(compactProvider, minWidth)
        manager.updateAppWidget(
            widgetId,
            buildRemoteViews(
                context = context,
                widgetId = widgetId,
                events = events,
                companionName = settings.companionName,
                settings = settings,
                compactProvider = compactProvider,
                expandedLayout = expandedLayout,
                widthDp = minWidth,
                heightDp = minHeight,
            ),
        )
    }
}

internal fun buildRemoteViews(
    context: Context,
    widgetId: Int,
    events: List<CalendarItem>,
    companionName: String,
    compactProvider: Boolean,
    expandedLayout: Boolean,
    widthDp: Int,
    heightDp: Int,
    settings: AppSettings = AppSettings(),
): RemoteViews = RemoteViews(context.packageName, if (expandedLayout) R.layout.widget_wujian else R.layout.widget_wujian_compact).apply {
    val preferences = WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson)
    val key = effectiveWallpaperKey(preferences.widgetKey, preferences, LocalDateTime.now().toLocalTime())
    val artwork = com.jingjing.xinyu.ui.components.wallpaperArtworkForKey(key)
    val customPath = preferences.library.firstOrNull { "custom:${it.id}" == key }?.path
    val systemDark = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
    val dark = settings.themePreference == ThemePreference.DARK || settings.themePreference == ThemePreference.SYSTEM && systemDark
    setImageViewBitmap(R.id.widget_background_image,
        createRoundedWidgetBackground(context, artwork.resource, widthDp, heightDp, customPath, dark, preferences.veilPercent))
    val ink = android.graphics.Color.parseColor(if (dark) "#E5EDF8" else "#354358")
    val accent = android.graphics.Color.parseColor(if (dark) "#C2CEF4" else "#586C94")
    val contentIds = if (expandedLayout) listOf(R.id.widget_schedule_1, R.id.widget_schedule_2, R.id.widget_schedule_3)
        else listOf(R.id.widget_schedule)
    (contentIds + listOf(R.id.widget_quick_note, R.id.widget_calendar, R.id.widget_ai)).forEach { setTextColor(it, ink) }
    listOf(R.id.widget_quick_note, R.id.widget_calendar, R.id.widget_ai).forEach { id ->
        setInt(id, "setBackgroundResource", if (dark) R.drawable.widget_button_dark else R.drawable.widget_button_light)
    }
    setTextColor(R.id.widget_title, accent)
    setTextViewText(R.id.widget_title, if (expandedLayout) "雾笺  ·  ${LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日 EEEE", java.util.Locale.SIMPLIFIED_CHINESE))}"
        else "雾笺 · ${LocalDate.now().format(DateTimeFormatter.ofPattern("M.d"))}")
    if (!expandedLayout) {
        val item = events.firstOrNull()
        setTextViewText(R.id.widget_schedule, (if (item?.isCompleted == true) "☑ " else "☐ ") + formatWidgetSchedule(item, LocalDateTime.now()))
        item?.let { setOnClickPendingIntent(R.id.widget_schedule, toggleEventIntent(context, it, compactProvider, widgetId * 100 + 20)) }
    } else {
        val rowIds = intArrayOf(R.id.widget_schedule_1, R.id.widget_schedule_2, R.id.widget_schedule_3)
        rowIds.forEachIndexed { index, rowId ->
            val event = events.getOrNull(index)
            if (event == null) {
                setViewVisibility(rowId, android.view.View.GONE)
            } else {
                setViewVisibility(rowId, android.view.View.VISIBLE)
                setTextViewText(rowId, (if (event.isCompleted) "☑ " else "☐ ") + formatWidgetSchedule(event, LocalDateTime.now()))
                setOnClickPendingIntent(rowId, toggleEventIntent(context, event, compactProvider, widgetId * 100 + 20 + index))
            }
        }
        if (events.isEmpty()) {
            setViewVisibility(R.id.widget_schedule_1, android.view.View.VISIBLE)
            setTextViewText(R.id.widget_schedule_1, "☐ 接下来没有日程")
        }
    }
    setTextViewText(R.id.widget_ai, if (expandedLayout) "✦ ${companionName.ifBlank { "秋叶" }.take(6)}" else companionName.ifBlank { "秋叶" }.take(1))
    setOnClickPendingIntent(R.id.widget_root, launchAppIntent(context, WujianWidgetProvider.TARGET_HOME, widgetId * 10))
    setOnClickPendingIntent(R.id.widget_quick_note, composerIntent(context, WidgetComposerActivity.MODE_NOTE, widgetId, widgetId * 10 + 1))
    setOnClickPendingIntent(R.id.widget_calendar, composerIntent(context, WidgetComposerActivity.MODE_EVENT, widgetId, widgetId * 10 + 2))
    setOnClickPendingIntent(R.id.widget_ai, composerIntent(context, WidgetComposerActivity.MODE_CHAT, widgetId, widgetId * 10 + 3))
}

internal fun selectWidgetSchedules(items: List<CalendarItem>, today: LocalDate): List<CalendarItem> {
    val upcoming = items
        .filter { !it.startsAt.toLocalDate().isBefore(today) }
        .sortedBy { it.startsAt }
    return if (upcoming.size <= MAX_VISIBLE_SCHEDULES) {
        upcoming.take(MAX_VISIBLE_SCHEDULES)
    } else {
        upcoming.filterNot { it.isCompleted }.take(MAX_VISIBLE_SCHEDULES)
    }
}

internal fun shouldUseExpandedWidgetLayout(compactProvider: Boolean, minWidthDp: Int): Boolean =
    !compactProvider || minWidthDp >= EXPANDED_MIN_WIDTH_DP

private fun createRoundedWidgetBackground(context: Context, drawableRes: Int, widthDp: Int, heightDp: Int,
    customPath: String?, dark: Boolean, veilPercent: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = (widthDp.coerceAtLeast(COMPACT_DEFAULT_WIDTH_DP) * density).toInt().coerceAtMost(900)
    val height = (heightDp.coerceAtLeast(90) * density).toInt().coerceAtMost(500)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = 24f * density
    canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, Path.Direction.CW) })
    val custom = customPath?.let { com.jingjing.xinyu.data.decodeSampledBitmap(it, 1200) }
    val drawable = if (custom != null) android.graphics.drawable.BitmapDrawable(context.resources, custom)
        else ContextCompat.getDrawable(context, drawableRes)?.mutate()
    drawable?.let { drawable ->
        val intrinsicWidth = drawable.intrinsicWidth.coerceAtLeast(1)
        val intrinsicHeight = drawable.intrinsicHeight.coerceAtLeast(1)
        val scale = maxOf(width.toFloat() / intrinsicWidth, height.toFloat() / intrinsicHeight)
        val drawnWidth = (intrinsicWidth * scale).toInt()
        val drawnHeight = (intrinsicHeight * scale).toInt()
        val left = (width - drawnWidth) / 2
        val top = (height - drawnHeight) / 2
        drawable.setBounds(left, top, left + drawnWidth, top + drawnHeight)
        drawable.draw(canvas)
    }
    custom?.recycle()
    val alpha = maxOf(if (dark) 76 else 58, veilPercent).coerceIn(0, 100) * 255 / 100
    canvas.drawColor(if (dark) android.graphics.Color.argb(alpha, 29, 38, 53) else android.graphics.Color.argb(alpha, 244, 247, 251))
    return bitmap
}

private fun launchAppIntent(context: Context, target: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .setAction("com.jingjing.xinyu.widget.OPEN_${target.uppercase()}_$requestCode")
        .putExtra(WujianWidgetProvider.EXTRA_LAUNCH_TARGET, target)
    return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun composerIntent(context: Context, mode: String, widgetId: Int, requestCode: Int): PendingIntent {
    val intent = Intent(context, WidgetComposerActivity::class.java)
        .setAction("com.jingjing.xinyu.widget.COMPOSE_${mode}_$widgetId")
        .putExtra(WidgetComposerActivity.EXTRA_MODE, mode)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun nextEventIntent(context: Context, widgetId: Int, compact: Boolean, requestCode: Int): PendingIntent {
    val provider = if (compact) WujianCompactWidgetProvider::class.java else WujianWidgetProvider::class.java
    val intent = Intent(context, provider)
        .setAction(WujianWidgetProvider.ACTION_NEXT_EVENT)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun toggleEventIntent(context: Context, event: CalendarItem, compact: Boolean, requestCode: Int): PendingIntent {
    val provider = if (compact) WujianCompactWidgetProvider::class.java else WujianWidgetProvider::class.java
    val intent = Intent(context, provider)
        .setAction(WujianWidgetProvider.ACTION_TOGGLE_EVENT)
        .putExtra(WujianWidgetProvider.EXTRA_EVENT_ID, event.id)
    return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun toggleEventAsync(
    context: Context,
    intent: Intent,
    pendingResult: android.content.BroadcastReceiver.PendingResult,
) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            val container = (context.applicationContext as WujianApplication).container
            val id = intent.getStringExtra(WujianWidgetProvider.EXTRA_EVENT_ID).orEmpty()
            container.repository.getCalendarItem(id)?.let { item ->
                container.repository.saveCalendarItem(item.copy(isCompleted = !item.isCompleted))
            }
            WujianWidgetProvider.refreshNow(context.applicationContext)
        } finally {
            pendingResult.finish()
        }
    }
}

private const val MAX_VISIBLE_SCHEDULES = 3
private const val COMPACT_DEFAULT_WIDTH_DP = 110
private const val EXPANDED_MIN_WIDTH_DP = 240

fun formatWidgetSchedule(item: CalendarItem?, now: LocalDateTime): String {
    if (item == null) return "接下来没有日程"
    val date = item.startsAt.toLocalDate()
    val dateLabel = when (date) {
        now.toLocalDate() -> "今天"
        now.toLocalDate().plusDays(1) -> "明天"
        else -> date.format(DateTimeFormatter.ofPattern("M月d日"))
    }
    val time = item.startsAt.format(DateTimeFormatter.ofPattern("HH:mm"))
    return "$dateLabel $time · ${item.title.take(22)}"
}
