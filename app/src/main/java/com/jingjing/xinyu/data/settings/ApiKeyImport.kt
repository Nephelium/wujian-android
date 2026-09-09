package com.jingjing.xinyu.data.settings

/** Parse only the explicitly labelled DeepSeek section, never another provider's key. */
object ApiKeyImport {
    fun deepSeekKey(text: String): String {
        require(text.length <= 128 * 1024) { "密钥文件过大，请选择原始文本文件" }
        val sections = Regex("来源\\s*[:：]\\s*deepseek\\b(.*?)(?=来源\\s*[:：]|\\z)", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(text).toList()
        require(sections.size == 1) { "请在文本中保留一个标注为“来源：deepseek”的配置" }
        val keys = Regex("API\\s*Key\\s*[:：]\\s*(sk-[A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)
            .findAll(sections.single().groupValues[1]).map { it.groupValues[1] }.toList()
        require(keys.size == 1 && keys.single().length >= 12) { "DeepSeek 配置中没有找到完整的 API Key" }
        return keys.single()
    }
}
