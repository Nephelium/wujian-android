# 雾笺 0.6.0 多角色与交互小组件 Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** 将单一秋叶聊天升级为支持多角色私聊、群聊、有界后台自主对话和两种尺寸交互小组件的本地优先陪伴系统。

**Architecture:** Room v2 保存角色、会话、成员、消息归属和自主会话预算；角色密钥继续由 Keystore 按角色隔离。Compose 的“陪伴”入口改为会话中心，首页和小组件仍直达秋叶主私聊。WorkManager 只运行有界、可恢复的后台轮次，小组件使用 `RemoteViews` 浏览和透明输入 Activity 提交。

**Tech Stack:** Kotlin、Jetpack Compose、Room 2、DataStore、Android Keystore、WorkManager、RemoteViews、OkHttp、JUnit、AndroidX Room migration test。

---

### Task 1：冻结角色与自主会话业务规则

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ChatModels.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/AutonomyPolicy.kt`
- Create: `app/src/test/java/com/jingjing/xinyu/domain/chat/AutonomyPolicyTest.kt`

**Steps:**
1. 先写失败测试：固定秋叶 ID、主私聊 ID、1–20 条预算校验、静默间隔、剩余 3 条收束、连续两次 PASS 停止、日记纳入规则。
2. 运行 `gradlew testDebugUnitTest --tests *AutonomyPolicyTest`，确认测试先失败。
3. 实现纯 Kotlin 模型和策略，不依赖 Android 或 Room。
4. 重跑目标测试并确认通过。

### Task 2：Room v1→v2 显式迁移

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/DatabaseEntities.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/AppDaos.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/EntityMappers.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/WujianDatabase.kt`
- Modify: `app/build.gradle.kts`
- Create: `app/src/androidTest/java/com/jingjing/xinyu/data/local/Migration1To2Test.kt`

**Steps:**
1. 添加 `AgentEntity`、`ConversationEntity`、`ConversationMemberEntity`、`AutonomousSessionEntity`，并扩展聊天消息归属、发送者、提及、轮次和已读字段。
2. 为新实体写 DAO 流、按会话分页/观察、未读提及和候选自主群聊查询。
3. 编写 `MIGRATION_1_2`：创建秋叶与主私聊、迁移旧消息、创建索引，不使用破坏性迁移。
4. 用 Room migration test 验证旧消息、记录、日程和状态均保留。

### Task 3：分角色密钥与角色运行配置

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/SecretStore.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/AppSettings.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/data/ai/AgentRuntimeConfig.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/data/ai/AgentRuntimeConfigTest.kt`

**Steps:**
1. 将 SecretStore 改为 `read/write/clearApiKey(agentId)`，保留旧全局 Key 到秋叶命名空间的一次迁移。
2. 新增全局主动聊天开关、默认最短间隔和默认最大自主消息数；范围分别为至少 2 小时、1–20 条。
3. 将 AI 客户端输入从全局 AppSettings 抽成角色运行配置，同时保留旧调用兼容层直到后台日记迁移完成。

### Task 4：优化秋叶人格与内置角色模板

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/AgentPromptTemplates.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/AppSettings.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/PromptComposerTest.kt`

**Steps:**
1. 将用户给出的秋叶提示词优化为身份、关系、表达节奏、专业严谨、记忆边界、群聊行为与工具权限七段。
2. 加入“小猫·栖迟”“小狗·栗子”“理性研究伙伴·照临”“诗意观察者·青禾”四个可选模板。
3. 核心权限提示词不可编辑；人格提示词可编辑。测试其他角色永远得不到工具 schema，秋叶在群聊中收到跨会话摘要但不收到无关私聊。

### Task 5：仓库、备份与上下文过滤

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/backup/BackupManager.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/WujianApplication.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/JournalContextPolicyTest.kt`

**Steps:**
1. 提供角色、会话、成员、消息、未读和自主会话的仓库接口。
2. 备份格式升级，包含角色/会话/成员但排除所有角色 API Key；恢复旧备份时补齐秋叶主私聊。
3. 每日总结上下文只选择秋叶所在会话中含用户参与的轮次，排除纯 AI 自主轮次。

### Task 6：通用私聊/群聊发送管线

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/AiToolExecutor.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ConversationOrchestrator.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/ConversationOrchestratorTest.kt`

**Steps:**
1. 私聊只调用对应角色；群聊按成员和上下文决定响应者，不强制所有成员逐条发言。
2. 每轮传入剩余预算、成员名、最近上下文和是否有用户参与；模型可返回 REPLY、PASS 或 END。
3. 工具 schema 只随秋叶请求发送，执行器再次校验 `agentId == agent-qiuye`。
4. 检测 `@井井`，持久化提及、未读和通知。

### Task 7：陪伴会话中心与角色管理 UI

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/navigation/AppDestination.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/XinyuApp.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/companion/AgentEditorScreen.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/companion/GroupEditorScreen.kt`

**Steps:**
1. 底栏“陪伴”进入会话中心；首页秋叶卡片直达固定主私聊。
2. 会话中心显示秋叶置顶、角色私聊、群聊、最后消息、未读与 `@我` 徽标。
3. 角色编辑支持模板、头像、人格、提供商、Base URL、模型和独立 Key。
4. 群聊编辑支持名称、成员、背景、主动开关、最短间隔和 1–20 条预算。
5. 通用聊天页渲染发送者头像、名称、Markdown、图片、群背景和短/长自适应气泡。

### Task 8：后台自主会话与主页提醒

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/worker/ProactiveConversationWorker.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/worker/BackgroundScheduler.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/home/FunctionalHomeScreen.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/ProactiveSchedulePolicyTest.kt`

**Steps:**
1. 每 15 分钟扫描候选群聊，但只有达到最短静默间隔和随机 `nextProactiveAt` 的群聊才尝试。
2. 由候选角色判断 REPLY/PASS；实际启动后在同一有界工作中最多产生配置条数，剩余 3 条开始收束。
3. 网络失败可重试但不重复消息；Key 缺失只跳过对应角色。
4. `@井井` 产生系统通知和主页未读卡片，点按直达对应会话。

### Task 9：4×2 交互式小组件

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/widget/WujianWidgetProvider.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/widget/WidgetStateStore.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/widget/WidgetCollectionService.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/widget/WidgetComposerActivity.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/worker/WidgetChatWorker.kt`
- Modify: `app/src/main/res/layout/widget_wujian.xml`
- Modify: `app/src/main/res/xml/wujian_widget_info.xml`
- Modify: `app/src/main/AndroidManifest.xml`

**Steps:**
1. 三个模式按钮在小组件内切换显示，不再打开主 App。
2. 随手记显示最近内容；日历支持切月和日期格；秋叶显示主私聊最近消息。
3. 输入按钮打开透明紧凑输入 Activity，保存/发送后自动关闭并刷新。
4. 秋叶回复通过一次性 Worker 完成，固定绑定主私聊。
5. 背景随机切换并按 widget ID 稳定保存。

### Task 10：2×2 紧凑小组件

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/widget/WujianCompactWidgetProvider.kt`
- Create: `app/src/main/res/layout/widget_wujian_compact.xml`
- Create: `app/src/main/res/xml/wujian_compact_widget_info.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/jingjing/xinyu/widget/WidgetLayoutPolicyTest.kt`

**Steps:**
1. 注册独立 2×2 组件，复用同一状态和输入管线。
2. 紧凑模式只显示一条随手记、选中日期摘要或秋叶最近一条消息。
3. 验证两种组件独立切换模式、月份和背景。

### Task 11：版本、文档与全链路验证

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `README.md`
- Modify: `docs/plans/2026-07-19-wujian-multi-agent-widgets-060.md`

**Steps:**
1. 升级为 `0.6.0`，输出 `Wujian-0.6.0-debug.apk`。
2. 运行单元测试、迁移测试、Lint 和 Debug 构建。
3. 模拟器从 0.5.1 覆盖安装到 0.6.0，验证旧记录/聊天保留。
4. 验证首页直达秋叶、底栏会话中心、角色/群聊创建、权限隔离、10 条收束、未读提醒、深浅模式和两种小组件。
5. 使用 `apksigner verify` 和 SHA-256 校验最终 APK。

