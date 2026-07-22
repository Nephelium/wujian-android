package com.jingjing.xinyu.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.widget.WujianWidgetProvider
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime

class AutonomousChatWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WujianApplication ?: return Result.failure()
        val settings = app.container.settingsRepository.settings.first()
        if (!settings.proactiveChatEnabled) return Result.success()
        val time = LocalTime.now()
        val quietStart = runCatching { LocalTime.parse(settings.quietStart) }.getOrDefault(LocalTime.of(1, 0))
        val quietEnd = runCatching { LocalTime.parse(settings.quietEnd) }.getOrDefault(LocalTime.of(11, 0))
        if (settings.quietHoursEnabled && time.isInQuietRange(quietStart, quietEnd)) return Result.success()
        return runCatching {
            val generated = app.container.conversationOrchestrator.runDueAutonomous(LocalDateTime.now())
            if (generated > 0) WujianWidgetProvider.requestUpdate(applicationContext)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

private fun LocalTime.isInQuietRange(start: LocalTime, end: LocalTime): Boolean = when {
    start == end -> true
    start < end -> this >= start && this < end
    else -> this >= start || this < end
}
