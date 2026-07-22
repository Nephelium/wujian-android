package com.jingjing.xinyu.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object BackgroundScheduler {
    private const val DAILY_JOURNAL_WORK = "wujian-daily-journal"
    private const val CARE_WORK = "wujian-care"
    private const val AUTONOMOUS_CHAT_WORK = "wujian-autonomous-chat"

    fun schedule(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val nextFive = now.toLocalDate().atTime(LocalTime.of(5, 0)).let { candidate ->
            if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
        }
        val initialDelay = Duration.between(now, nextFive).toMillis().coerceAtLeast(0)
        val request = PeriodicWorkRequestBuilder<DailyJournalWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_JOURNAL_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )

        val nextEleven = now.toLocalDate().atTime(LocalTime.of(11, 0)).let { candidate ->
            if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
        }
        val careRequest = PeriodicWorkRequestBuilder<CareWorker>(6, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, nextEleven).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CARE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            careRequest,
        )

        val autonomousRequest = PeriodicWorkRequestBuilder<AutonomousChatWorker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AUTONOMOUS_CHAT_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            autonomousRequest,
        )
    }
}
