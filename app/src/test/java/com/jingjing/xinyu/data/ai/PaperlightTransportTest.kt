package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.chat.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class PaperlightTransportTest {
    @Test fun exactV41VisionAndHostRecognition() {
        assertEquals("deepseek-v4.1-flash-expires-on-0910", AppSettings().model)
        assertEquals(ImageInputCapability.SUPPORTED, AiTransportPolicy.imageInputCapability("https://api.deepseek.com/v1", DEEPSEEK_V41_MODEL))
        assertEquals(ImageInputCapability.SUPPORTED, AiTransportPolicy.imageInputCapability("https://api.deepseek.com", "deepseek-v4-flash-vision-exp"))
        assertEquals(ImageInputCapability.UNKNOWN, AiTransportPolicy.imageInputCapability("https://api.deepseek.com.attacker.invalid", DEEPSEEK_V41_MODEL))
        assertEquals(ImageInputCapability.UNKNOWN, AiTransportPolicy.imageInputCapability("https://example.com/api.deepseek.com", "deepseek-chat"))
    }
    @Test fun changingClockAndRetrievedNotesKeepsPersonaRulesAndHistoryPrefixIdentical() {
        val client = OpenAiCompatibleClient()
        val config = AgentRuntimeConfig(PRIMARY_AGENT_ID, "秋叶", AiProvider.DEEPSEEK, AiProvider.DEEPSEEK.defaultBaseUrl, DEEPSEEK_V41_MODEL, "固定性格", true)
        val history = listOf(ConversationMessage("1", PRIMARY_CONVERSATION_ID, SenderKind.USER, null, "你好", LocalDateTime.of(2026,9,9,12,0)))
        val first = client.buildAgentMessages(config, history, emptyMap(), "井井", "记录 A", "固定规则", "12:00")
        val second = client.buildAgentMessages(config, history, emptyMap(), "井井", "记录 B", "固定规则", "12:01")
        assertEquals(5, first.length())
        (0..2).forEach { assertEquals(first.getJSONObject(it).toString(), second.getJSONObject(it).toString()) }
        assertNotEquals(first.getJSONObject(3).toString(), second.getJSONObject(3).toString())
        assertEquals("user", first.getJSONObject(2).getString("role"))
    }
    @Test fun labelledKeyFileNeverSelectsAnotherProvider() {
        val file = "来源：minimax\nAPI Key：sk-unrelated-synthetic\n来源：deepseek\n名称：stackchan\nAPI Key：sk-synthetic-test-only\n来源：月之暗面\nAPI Key：sk-another-synthetic"
        assertEquals("sk-synthetic-test-only", ApiKeyImport.deepSeekKey(file))
        assertThrows(IllegalArgumentException::class.java) { ApiKeyImport.deepSeekKey("来源：minimax\nAPI Key：sk-unrelated-synthetic") }
        assertThrows(IllegalArgumentException::class.java) { ApiKeyImport.deepSeekKey(file + "\n来源：deepseek\nAPI Key：sk-ambiguous-synthetic") }
    }
}
