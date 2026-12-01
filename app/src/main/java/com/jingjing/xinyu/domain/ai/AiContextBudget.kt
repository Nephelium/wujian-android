package com.jingjing.xinyu.domain.ai

/** Character allowance for variable input, not a tokenizer or a billing guarantee. */
class AiContextBudget(characters: Int = DEFAULT_CHARACTERS) {
    val total = characters.coerceIn(MIN_CHARACTERS, MAX_CHARACTERS)
    val history = total / 2
    val memories = total / 10
    val references = total - history - memories
    /**
     * Read-only lookups replace part of the automatic references in the same request, so they may use
     * almost the whole reference share. Keeping a small reserve leaves room for the record inventory.
     */
    val retrieved = (references - RETRIEVAL_RESERVE).coerceAtLeast(MIN_RETRIEVED)
    companion object {
        const val DEFAULT_CHARACTERS = 12_000
        const val MIN_CHARACTERS = 6_000
        const val MAX_CHARACTERS = 60_000
        const val RETRIEVAL_RESERVE = 600
        const val MIN_RETRIEVED = 1_200
    }
}
