# 雾笺 0.6.1 小组件与群聊完善 Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** 修复响应式桌面小组件与日程同步，并补齐角色模板、角色编辑、群管理、定向提及和有界多轮群聊。

**Architecture:** 不升级 Room schema，继续使用现有角色、会话、成员、聊天和日程表。小组件渲染由实时尺寸决定紧凑/完整布局，并在写入后直接刷新全部实例；群聊用纯 Kotlin 选角策略解析 `@角色名`、随机首位和有界轮换，权限仍由客户端决定。自定义人格模板作为 JSON 存入现有 DataStore 设置并进入备份。

**Tech Stack:** Kotlin、Jetpack Compose、Room 2、DataStore、RemoteViews、WorkManager、JUnit。

---

### Task 1：冻结小组件选择与响应规则

**Files:**
- Modify: `app/src/test/java/com/jingjing/xinyu/widget/WujianWidgetProviderTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/widget/WujianWidgetProvider.kt`

**Steps:**
1. 为“总数不超过三条保留已完成；超过三条只取前三条未完成”写失败测试。
2. 为 2×2 Provider 在宽度达到完整阈值后切到 4×2 布局写纯策略测试。
3. 实现日程选择和尺寸策略并重跑目标测试。
4. 让两个 Provider 在 `onAppWidgetOptionsChanged` 时按实时尺寸重绘。

### Task 2：修复小组件刷新、圆角和紧凑文案

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/widget/WujianWidgetProvider.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/widget/WidgetComposerActivity.kt`
- Modify: `app/src/main/res/layout/widget_wujian.xml`
- Modify: `app/src/main/res/layout/widget_wujian_compact.xml`

**Steps:**
1. 新建日程、勾选日程和聊天完成后直接刷新全部 2×2/4×2 实例，不只依赖广播。
2. 将背景图渲染为四角透明的圆角位图，避免 OEM 桌面暴露方形 ImageView。
3. 紧凑组件第三按钮固定为“秋”，三枚按钮统一字号；完整布局文案不变。
4. 2×2 被拉宽后复用完整布局、三条日程和完整按钮文案。
5. 小组件秋叶历史按消息结构展示，并对 AI 文本使用 Markdown 渲染。

### Task 3：补齐日程删除

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/home/FunctionalHomeScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/calendar/FunctionalCalendarScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`

**Steps:**
1. 编辑既有日程时显示删除入口。
2. 删除前显示不可撤销的二次确认。
3. 删除成功后刷新日历流与全部小组件。

### Task 4：角色模板与角色编辑

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/AgentPromptTemplates.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/CustomAgentTemplateCodec.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/AppSettings.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/SettingsRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/backup/BackupManager.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/CustomAgentTemplateCodecTest.kt`

**Steps:**
1. 将“诗意观察者 · 青禾”更名为“微澜”，同步人格中的自称。
2. 实现自定义模板 JSON 编解码、DataStore 持久化和备份恢复。
3. 创建/编辑角色时允许套用内置或自定义模板，并能保存当前人格为新模板。
4. 现有角色可修改头像、名称、提供商、Base URL、模型、人格和启用状态；API Key 留空表示保持原值。

### Task 5：群管理与默认拼接头像

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/AppDaos.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/components/GroupAvatar.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`

**Steps:**
1. 暴露会话成员流，群头像按成员头像最多九宫格拼接。
2. 群设置可改群名、添加/移除成员、背景和自主参数。
3. 解散群前二次确认，事务内清理群消息、附件、成员、自主会话和群实体。
4. 秋叶主私聊仍不可改成员或解散。

### Task 6：定向提及、随机选角与有界接续

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ConversationTurnPolicy.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/ConversationTurnPolicyTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`

**Steps:**
1. 解析群消息中的 `@角色名`；有提及时只选被点名角色，无提及时随机打乱全部候选。
2. 输入区提供成员点选面板，将标准化 `@名字 ` 插入光标附近。
3. 用户触发的群聊在同一预算内轮换多轮；连续两次 PASS、END 或预算用完停止，并向模型提示剩余条数。
4. 非秋叶提示词和上下文前缀明确：其他角色只能把秋叶引用的私密资料视作群内转述，不能声称自己读过原文。
5. 秋叶在群聊中未经用户明确要求不主动复述日记原文，优先转到主私聊提醒。

### Task 7：日记可编辑表格块

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/model/RichDocument.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/model/RichDocumentTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/entries/FunctionalEntryEditorScreen.kt`

**Steps:**
1. 在富文本 JSON 中新增兼容旧内容的 TABLE 块，保存二维单元格字符串，不修改 Room schema。
2. 工具栏提供插入表格，先选择 1–10 行和 1–8 列。
3. 编辑态支持直接编辑单元格、添加/删除行列和删除整张表。
4. 预览态渲染可横向滚动的表格，纯文本索引包含各单元格内容。

### Task 8：输入状态、文档、版本与验证

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/components/MarkdownText.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/model/MarkdownDocument.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/model/MarkdownDocumentTest.kt`
- Modify: `app/build.gradle.kts`
- Modify: `README.md`
- Modify: `docs/adr/0012-multi-agent-conversations-and-bounded-autonomy.md`
- Modify: `docs/adr/0013-interactive-responsive-widgets.md`

**Steps:**
1. 私聊只在页面顶部显示“对方正在输入中……”，不再渲染占位消息气泡；群聊顶部显示角色正在输入的概括状态。
2. 扩展受限 Markdown：表格、水平分隔线、删除线和安全十六进制文字颜色；用户与 AI 消息统一走同一渲染器。
3. 双方聊天气泡使用同一最大宽度比例，保留左右对齐差异。
4. 升级版本为 0.6.1，输出 `Wujian-0.6.1-debug.apk`。
5. 运行 `testDebugUnitTest`、`lintDebug`、`assembleDebug`。
6. 在模拟器验证小组件新增/勾选/缩放/透明圆角、日程删除、角色编辑、群成员管理、@定向回复、随机首位、多轮接续、Markdown 和深浅主题。
7. 使用 `apksigner verify` 与 SHA-256 校验最终 APK。

### Task 9：秋叶的分层长期记忆

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ConversationMemoryRecall.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/ConversationMemoryRecallTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Create: `docs/adr/0014-layered-conversation-memory.md`

**Steps:**
1. 当前会话近期历史按模型来源采用消息数和字符双重预算；官方 DeepSeek 大上下文接口最多携带 180 条近期消息。
2. 每个角色根据用户最新消息检索自己当前仍是成员的全部旧会话，用中文 2–4 字符片段与英文单词评分，返回相关窗口。
3. 每个检索命中携带用户可调数量的前后消息、会话名、说话者和精确时间；默认前后各 5 条，可在设置中调为 2–12 条，并排除已经放进近期上下文的消息。
4. 新增只读 `search_chat_history` 工具；角色可自行生成更具体的查询词并进行最多两轮检索，再基于结果回答。
5. 非秋叶角色仍不获得日记、备忘、日历、每日状态或任何写入工具；权限继续由客户端硬隔离。
