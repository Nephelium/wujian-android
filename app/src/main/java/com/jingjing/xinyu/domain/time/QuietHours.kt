package com.jingjing.xinyu.domain.time

import java.time.LocalTime

/** User-configured quiet window. Supports windows that cross midnight; equal ends mean all day. */
object QuietHours {
    private val DEFAULT_START: LocalTime = LocalTime.of(1, 0)
    private val DEFAULT_END: LocalTime = LocalTime.of(11, 0)

    fun contains(time: LocalTime, start: LocalTime, end: LocalTime): Boolean = when {
        start == end -> true
        start < end -> time >= start && time < end
        else -> time >= start || time < end
    }

    /** Parses stored "HH:mm" values, falling back to the app defaults for malformed input. */
    fun isQuiet(enabled: Boolean, time: LocalTime, start: String, end: String): Boolean {
        if (!enabled) return false
        val startTime = runCatching { LocalTime.parse(start) }.getOrDefault(DEFAULT_START)
        val endTime = runCatching { LocalTime.parse(end) }.getOrDefault(DEFAULT_END)
        return contains(time, startTime, endTime)
    }
}
