package com.jingjing.xinyu.domain.chat

enum class ConversationScrollAction {
    NONE,
    JUMP_TO_LATEST,
    FOLLOW_LATEST,
}

object ConversationScrollPolicy {
    fun decide(
        initialPositioned: Boolean,
        previousMessageCount: Int,
        newMessageCount: Int,
        lastVisibleItemIndex: Int,
    ): ConversationScrollAction {
        if (newMessageCount <= 0) return ConversationScrollAction.NONE
        if (!initialPositioned) return ConversationScrollAction.JUMP_TO_LATEST
        if (newMessageCount <= previousMessageCount) return ConversationScrollAction.NONE
        val oldBottomThreshold = (previousMessageCount - BOTTOM_FOLLOW_DISTANCE).coerceAtLeast(0)
        return if (lastVisibleItemIndex >= oldBottomThreshold) {
            ConversationScrollAction.FOLLOW_LATEST
        } else {
            ConversationScrollAction.NONE
        }
    }

    private const val BOTTOM_FOLLOW_DISTANCE = 2
}

