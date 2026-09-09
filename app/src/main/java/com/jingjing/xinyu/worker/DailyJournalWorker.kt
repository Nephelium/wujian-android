package com.jingjing.xinyu.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.domain.time.logicalDate
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

class DailyJournalWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WujianApplication ?: return Result.failure()
        val container = app.container
        val settings = container.settingsRepository.settings.first()
        if (!settings.journalGenerationEnabled) return Result.success()
        val apiKey = container.secretStore.readApiKey()
        if (apiKey.isBlank()) return Result.success()
        val targetDate = logicalDate(LocalDateTime.now()).minusDays(1)
        if (container.repository.getAiJournalDraft(targetDate) != null) return Result.success()
        return runCatching {
            val completion = com.jingjing.xinyu.data.ai.DailyJournalGenerator(container.repository, container.aiClient)
                .generate(settings, apiKey, targetDate)
            container.repository.saveJournalDraftForDate(
                date = targetDate,
                title = "${targetDate.monthValue}月${targetDate.dayOfMonth}日 · AI 日记草稿",
                text = completion.text.trim(),
            )
            Result.success()
        }.getOrElse {
            if (it is kotlinx.coroutines.CancellationException) throw it
            Result.retry()
        }
    }
}
