package com.jingjing.xinyu.domain.chat

import com.jingjing.xinyu.data.settings.AiProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PromptComposerTest {
    private val now = LocalDateTime.of(2026, 7, 19, 12, 0)

    @Test
    fun `standard agent receives current conversation only and no tools`() {
        val prompt = PromptComposer.compose(
            agent = agent("agent-cat", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT),
            context = context(),
        )
        assertTrue(prompt.contains("你本人参与会话的历史检索结果"))
        assertTrue(prompt.contains("没有日记、备忘、状态或日程工具权限"))
        assertTrue(prompt.contains("只属于自己的角色记忆库"))
        assertTrue(prompt.contains("search_chat_history"))
        assertTrue(prompt.contains("精确日期时间"))
        assertTrue(prompt.contains("暗示访问过原文"))
        assertFalse(prompt.contains("私人日程：明天开会"))
    }

    @Test
    fun `qiuye receives unique tool and search rules without unconditional cross chat dump`() {
        val prompt = PromptComposer.compose(
            agent = agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT),
            context = context(),
        )
        assertTrue(prompt.contains("只有你能接收 App 声明的本地工具"))
        assertTrue(prompt.contains("search_chat_history"))
        assertTrue(prompt.contains("不要把旧事说成刚刚发生"))
        assertFalse(prompt.contains("群聊里井井说下午要改论文"))
        assertTrue(QIUYE_PERSONA_PROMPT.contains("第一次自称"))
    }

    @Test
    fun `stable prompt excludes changing conversation state for prefix caching`() {
        val stable = PromptComposer.composeStable(agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT))

        assertFalse(stable.contains("雨夜小组"))
        assertFalse(stable.contains("还可产生"))
        assertTrue(stable.contains(AgentMessageSplitter.MESSAGE_DELIMITER))
    }

    @Test
    fun `runtime prompt carries reply limit and short group message rule`() {
        val runtime = PromptComposer.composeConversation(
            agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT),
            context().copy(maxReplyCharacters = 180),
        )

        assertTrue(runtime.contains("不得超过 180 个字符"))
        assertTrue(runtime.contains("每条消息尽可能短"))
    }

    @Test
    fun `remaining three turns explicitly asks for a natural ending`() {
        val prompt = PromptComposer.compose(
            agent = agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT),
            context = context(remainingAutonomousMessages = 3),
        )
        assertTrue(prompt.contains("还可产生 3 条"))
        assertTrue(prompt.contains("开始自然收束"))
    }

    @Test
    fun `explicit mention tells only the named role to answer`() {
        val prompt = PromptComposer.compose(
            agent = agent("agent-dog", "栗子", AgentRole.STANDARD, DOG_PERSONA_PROMPT),
            context = context(explicitlyMentioned = true),
        )

        assertTrue(prompt.contains("明确 @ 了你"))
        assertTrue(prompt.contains("未被点名"))
    }

    @Test
    fun `direct proactive turn can pass and may open a new topic`() {
        val prompt = PromptComposer.composeRuntime(
            agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT),
            context().copy(conversationType = ConversationType.DIRECT, proactiveTurn = true),
        )

        assertTrue(prompt.contains("轻巧的新话题"))
        assertTrue(prompt.contains("<PASS>"))
        assertTrue(prompt.contains("已经过去的早餐、午餐"))
        assertTrue(prompt.contains("用户此刻没有发送新消息"))
    }

    @Test
    fun `runtime distinguishes latest ai message from a real user message`() {
        val prompt = PromptComposer.composeRuntime(
            agent("agent-cat", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT),
            context().copy(latestSenderKind = SenderKind.AGENT, latestSenderName = "栗子"),
        )

        assertTrue(prompt.contains("来自 AI 角色（栗子）"))
        assertTrue(prompt.contains("不是用户发言"))
    }

    @Test
    fun `closing turn forbids new topic and user question`() {
        val prompt = PromptComposer.composeRuntime(
            agent("agent-poet", "微澜", AgentRole.STANDARD, POET_PERSONA_PROMPT),
            context(remainingAutonomousMessages = 0).copy(closingTurn = true),
        )

        assertTrue(prompt.contains("额外的收束位"))
        assertTrue(prompt.contains("禁止开启新话题"))
        assertTrue(prompt.contains("禁止") && prompt.contains("要求用户回复"))
    }

    @Test
    fun `current local time stays out of stable prefix and appears in runtime tail`() {
        val agent = agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT)
        val stable = PromptComposer.composeStable(agent)
        val runtime = PromptComposer.composeRuntime(agent, context())

        assertFalse(stable.contains("2026-07-19"))
        assertTrue(runtime.contains("2026-07-19"))
        assertTrue(runtime.contains("12:00"))
        assertTrue(runtime.contains("Asia/Shanghai"))
    }

    @Test fun `group opener gets concrete material and must open rather than pass`() {
        val prompt = PromptComposer.composeRuntime(
            agent("agent-cat", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT),
            context().copy(proactiveTurn = true, firstGroupPass = true, remainingAutonomousMessages = 1),
        )
        assertTrue(prompt.contains("本次可选话题方向"))
        assertTrue(prompt.contains("不输出 PASS 或 END"))
        assertTrue(prompt.contains("不虚构"))
        assertFalse(prompt.contains("没有值得说的内容就选择 PASS"))
        assertFalse(prompt.contains("开始自然收束"))
    }

    @Test fun `first pass permits another angle on user question after an AI replied`() {
        val prompt = PromptComposer.composeRuntime(
            agent("agent-cat", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT),
            context().copy(firstGroupPass = true, latestSenderKind = SenderKind.AGENT),
        )
        assertTrue(prompt.contains("不要因为前一位已回答就自动沉默"))
        assertTrue(prompt.contains("尚未谈到的角度"))
    }

    @Test fun `tool contract reaches primary only and END cannot close for everyone`() {
        val primary = PromptComposer.composeStable(agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY, QIUYE_PERSONA_PROMPT))
        val standard = PromptComposer.composeStable(agent("other", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT))
        assertTrue(primary.contains("expected_revision"))
        assertTrue(primary.contains("最多执行 4 个"))
        assertFalse(standard.contains("expected_revision"))
        val runtime = PromptComposer.composeRuntime(agent("other", "栖迟", AgentRole.STANDARD, CAT_PERSONA_PROMPT), context(3))
        assertTrue(runtime.contains("只让你退出本轮"))
    }

    private fun agent(id: String, name: String, role: AgentRole, persona: String) = AgentProfile(
        id = id,
        name = name,
        provider = AiProvider.DEEPSEEK,
        baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl,
        model = AiProvider.DEEPSEEK.defaultModel,
        personaPrompt = persona,
        role = role,
        createdAt = now,
        updatedAt = now,
    )

    private fun context(
        remainingAutonomousMessages: Int? = null,
        explicitlyMentioned: Boolean = false,
    ) = ConversationPromptContext(
        userName = "井井",
        conversationTitle = "雨夜小组",
        conversationType = ConversationType.GROUP,
        memberNames = listOf("秋叶", "栖迟"),
        remainingAutonomousMessages = remainingAutonomousMessages,
        explicitlyMentioned = explicitlyMentioned,
        currentDateTime = now,
    )
}
