package com.jingjing.xinyu.domain.ai

/** Character allowance for variable input, not a tokenizer or a billing guarantee. */
class AiContextBudget(characters: Int = DEFAULT_CHARACTERS) {
    val total = characters.coerceIn(MIN_CHARACTERS, MAX_CHARACTERS)
    val history = total / 2
    val memories = total / 10
    val references = total - history - memories
    val retrieved = references / 2
    companion object {
        const val DEFAULT_CHARACTERS = 12_000
        const val MIN_CHARACTERS = 6_000
        const val MAX_CHARACTERS = 60_000
    }
}
