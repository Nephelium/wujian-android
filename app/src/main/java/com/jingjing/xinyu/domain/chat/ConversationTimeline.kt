package com.jingjing.xinyu.domain.chat

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ConversationTimelinePolicy {
    const val TIME_SEPARATOR_GAP_MINUTES: Long = 5

    fun shouldShowTimeSeparator(
        previous: LocalDateTime?,
        current: LocalDateTime,
    ): Boolean {
        if (previous == null || previous.toLocalDate() != current.toLocalDate()) return true
        if (current.isBefore(previous)) return true
        return Duration.between(previous, current).toMinutes() >= TIME_SEPARATOR_GAP_MINUTES
    }

    fun formatTimeSeparator(
        value: LocalDateTime,
        referenceDate: LocalDate = LocalDate.now(),
    ): String {
        val pattern = if (value.year == referenceDate.year) "M月d日 HH:mm" else "yyyy年M月d日 HH:mm"
        return value.format(DateTimeFormatter.ofPattern(pattern, Locale.SIMPLIFIED_CHINESE))
    }
}

object ConversationMessagePresentation {
    private val leadingContextMetadata = Regex(
        """^\s*\[\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2}(?:\.\d{1,9})?)?(?:Z|[+-]\d{2}:\d{2})?\s+[^\]\r\n]+\]\s*""",
    )

    fun stripContextMetadata(source: String): String =
        source
            .split(AgentMessageSplitter.MESSAGE_DELIMITER)
            .joinToString(AgentMessageSplitter.MESSAGE_DELIMITER) { bubble ->
                bubble.lineSequence()
                    .joinToString("\n") { line -> leadingContextMetadata.replaceFirst(line, "") }
                    .trim()
            }
            .trim()
}
