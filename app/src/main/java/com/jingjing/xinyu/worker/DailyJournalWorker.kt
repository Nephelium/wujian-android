package com.jingjing.xinyu.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.ai.toPrimaryRuntimeConfig
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.SenderKind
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
            val prompt = "请根据我授权的本地资料，把 $targetDate 这一个逻辑日收束成一篇克制、具体的中文日记草稿。" +
                "只写日记正文，不调用工具，不虚构没有记录的事件；可以保留不确定和空白。"
            val completion = container.aiClient.completeAgent(
                config = settings.toPrimaryRuntimeConfig().copy(
                    systemPrompt = settings.systemPrompt + "\n当前任务是生成日记草稿，只返回正文，不调用工具。",
                    canUseLocalTools = false,
                    canSearchChatHistory = false,
                ),
                apiKey = apiKey,
                history = listOf(
                    ConversationMessage(
                        id = "daily-journal-$targetDate",
                        conversationId = PRIMARY_CONVERSATION_ID,
                        senderKind = SenderKind.USER,
                        senderId = null,
                        text = prompt,
                        createdAt = LocalDateTime.now(),
                    ),
                ),
                agentNames = emptyMap(),
                userName = settings.userName,
                localContext = container.repository.contextForAi(maxCharacters = 55_000) +
                    "\n[当日有用户参与的会话]\n" + container.repository.journalConversationContextForDate(targetDate, 25_000),
            )
            require(completion.text.isNotBlank()) { "模型没有返回日记正文" }
            container.repository.saveJournalDraftForDate(
                date = targetDate,
                title = "${targetDate.monthValue}月${targetDate.dayOfMonth}日 · AI 日记草稿",
                text = completion.text.trim(),
            )
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
