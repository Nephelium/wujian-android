package com.jingjing.xinyu.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.WEEKLY_JOURNAL_TAG
import com.jingjing.xinyu.data.ai.AiHttpException
import com.jingjing.xinyu.data.ai.DailyJournalGenerator
import com.jingjing.xinyu.data.settings.JournalFrequency
import com.jingjing.xinyu.domain.journal.JournalPeriod
import com.jingjing.xinyu.domain.journal.JournalSchedulePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

/**
 * Runs every day around 05:00 and drafts AI journals according to the user's frequency.
 * A period without anything the user added is skipped, so a rarely opened app does not keep
 * rewriting the same old material.
 */
class DailyJournalWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WujianApplication ?: return Result.failure()
        val container = app.container
        val settings = container.settingsRepository.settings.first()
        val now = LocalDateTime.now()
        val periods = when (settings.journalFrequency) {
            JournalFrequency.OFF -> return Result.success()
            JournalFrequency.DAILY -> JournalSchedulePolicy.dailyCandidates(now)
            JournalFrequency.WEEKLY -> listOf(JournalSchedulePolicy.lastClosedWeek(now))
        }
        val apiKey = container.secretStore.readApiKey(com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID, settings.baseUrl)
        if (apiKey.isBlank()) return Result.success()
        val repository = container.repository
        val generator = DailyJournalGenerator(repository, container.aiClient)
        for (period in periods) {
            if (alreadyDrafted(period)) continue
            if (repository.journalMaterialCount(period.start, period.end) == 0) continue
            try {
                val completion = generator.generate(settings, apiKey, period)
                repository.saveJournalDraftForDate(
                    date = period.end,
                    title = period.title(),
                    text = completion.text.trim(),
                    tags = if (period.isWeekly) listOf(WEEKLY_JOURNAL_TAG) else listOf("AI 草稿"),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: AiHttpException) {
                // Wrong key or model: retrying in minutes cannot help; tomorrow's run will try again.
                return if (error.isConfigurationError) Result.success() else Result.retry()
            } catch (error: Exception) {
                return Result.retry()
            }
        }
        return Result.success()
    }

    private suspend fun alreadyDrafted(period: JournalPeriod): Boolean {
        val repository = (applicationContext as WujianApplication).container.repository
        return repository.database.entryDao().generated(period.end.toString(), period.isWeekly)
    }
}
