package com.jingjing.xinyu.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.R
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.CompanionMode
import com.jingjing.xinyu.domain.time.logicalDate
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime

class CareWorker(appContext: Context, parameters: WorkerParameters) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WujianApplication ?: return Result.failure()
        val settings = app.container.settingsRepository.settings.first()
        if (settings.careFrequency <= 0 || settings.companionMode == CompanionMode.QUIET) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }
        val now = LocalDateTime.now()
        val quietStart = runCatching { LocalTime.parse(settings.quietStart) }.getOrDefault(LocalTime.of(1, 0))
        val quietEnd = runCatching { LocalTime.parse(settings.quietEnd) }.getOrDefault(LocalTime.of(11, 0))
        if (settings.quietHoursEnabled && now.toLocalTime().isWithin(quietStart, quietEnd)) return Result.success()

        val day = logicalDate(now).toString()
        val runtime = applicationContext.getSharedPreferences("wujian_care_runtime", Context.MODE_PRIVATE)
        if (settings.adaptiveProactiveEnabled) {
            val engagement = app.container.repository.chatEngagement(com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID, now)
            if (engagement.lastUserAt != null) {
                val interval = com.jingjing.xinyu.domain.chat.AdaptiveProactivePolicy.intervalMinutes(engagement, now, 120, true)
                val previous = runtime.getString("lastAt", null)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
                if (previous != null && now < previous.plusMinutes(interval)) return Result.success()
            }
        }
        val previousDay = runtime.getString("day", null)
        val count = if (previousDay == day) runtime.getInt("count", 0) else 0
        if (count >= settings.careFrequency) return Result.success()
        val earliestHour = when (settings.careFrequency) {
            1 -> 17
            2 -> if (count == 0) 11 else 18
            else -> 10
        }
        if (now.hour < earliestHour) return Result.success()

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            count,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val messages = listOf(
            "今天有没有哪一刻，想先放进雾笺里？",
            "不用总结得很完整，留下一句话也可以。",
            "我在这里。要不要一起收束一下今天？",
        )
        val notification = NotificationCompat.Builder(applicationContext, WujianApplication.CARE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(settings.companionName)
            .setContentText(messages[(day.hashCode() + count and Int.MAX_VALUE) % messages.size])
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(day.hashCode() + count, notification)
        runtime.edit().putString("day", day).putInt("count", count + 1).putString("lastAt", now.toString()).apply()
        return Result.success()
    }
}

private fun LocalTime.isWithin(start: LocalTime, end: LocalTime): Boolean = when {
    start == end -> true
    start < end -> this >= start && this < end
    else -> this >= start || this < end
}
