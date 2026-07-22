package com.jingjing.xinyu.domain.bootstrap

object BootstrapPolicy {
    fun shouldSeedDemoContent(
        initialSeedCompleted: Boolean,
        legacyShowcaseCompleted: Boolean,
        entryCount: Int,
    ): Boolean = !initialSeedCompleted && !legacyShowcaseCompleted && entryCount == 0
}

