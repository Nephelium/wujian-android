package com.jingjing.xinyu.domain.model

import java.time.YearMonth

fun filterEntries(
    entries: List<Entry>,
    query: String = "",
    kind: EntryKind? = null,
    month: YearMonth? = null,
): List<Entry> = entries.filter { entry ->
    (kind == null || entry.kind == kind) &&
        (month == null || YearMonth.from(entry.logicalDate) == month) &&
        (query.isBlank() || entry.title.contains(query, ignoreCase = true) || entry.plainText.contains(query, ignoreCase = true))
}

fun availableEntryMonths(entries: List<Entry>): List<YearMonth> =
    entries.map { YearMonth.from(it.logicalDate) }.distinct().sortedDescending()

