# 雾笺 0.6.4 角色记忆、时间感知与日历可信写入 Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** 实现聊天文本复制、准确时间上下文、每角色独立记忆库、可核验的秋叶日程写入和更清晰的日历状态/内容标记。

**Architecture:** Room 2→3 新增独立角色记忆表；请求上下文把当前时间限制在动态尾段；受控工具按当前角色授予权限并对日程保存后回读；Compose 增加记忆库页面、工具系统回执和日期格角标。

**Tech Stack:** Kotlin、Jetpack Compose、Room、DataStore、WorkManager、OkHttp、JUnit、AndroidX Migration Test。

---

### Task 1：记录架构决策与迁移边界

**Files:**
- Create: `docs/adr/0019-agent-memory-and-verified-local-actions.md`
- Create: `docs/plans/2026-07-22-wujian-memory-time-calendar-064-design.md`

**Steps:**
1. 固化角色记忆归属、权限隔离、时间尾段和受控工具回执。
2. 明确 Room 2→3、备份兼容和删除角色清理规则。
3. 用户确认 schema 变更后才进入实现；本次已于 2026-07-22 获得确认。

### Task 2：新增角色记忆实体、DAO、迁移和备份

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/DatabaseEntities.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/AppDaos.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/WujianDatabase.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/EntityMappers.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/model/AppModels.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/backup/BackupManager.kt`
- Create: `app/src/androidTest/java/com/jingjing/xinyu/data/local/Migration2To3Test.kt`

**Steps:**
1. 新增 `agent_memories` 实体和按角色/更新时间索引。
2. DAO 支持观察角色记忆、按 ID 查询、保存、用户删除和角色清理。
3. 数据库版本升级到 3，迁移只建新表并保留全部旧表数据。
4. 仓库暴露记忆流、查询和受控写入；普通角色删除同步清理记忆。
5. 备份格式升级并兼容旧备份无 `agentMemories` 字段。

### Task 3：为所有角色增加隔离的记忆工具

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/AgentRuntimeConfig.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/AiToolExecutor.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`

**Steps:**
1. 工具权限拆分为本地记录写入、历史检索和角色记忆写入。
2. 所有角色可调用 `save_agent_memory`，执行器从当前角色注入归属并拒绝跨角色更新。
3. AI 只能新增/修改，删除只保留给用户 UI。
4. 每个角色请求加载自己的稳定记忆上下文，按重要度和更新时间稳定排序。

### Task 4：加入准确时间并保持缓存前缀

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/chat/PromptComposerTest.kt`

**Steps:**
1. 历史消息格式包含不可变的创建时间。
2. 每次请求只在历史之后追加当前日期、星期、时间和 `Asia/Shanghai` 时区。
3. 主动开场增加时段约束，避免晚上把早餐当成正在发生的事情。
4. 测试稳定层不含当前时间、动态层包含时间且普通/主动回合均生效。

### Task 5：修复日程工具的批量、回读与回执

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/AiToolExecutor.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/ai/AiToolContractTest.kt`

**Steps:**
1. 单条工具保存后按 ID 回读，回执包含确切年月日、时间和标题。
2. 新增最多 30 条的批量日程工具，一次调用写入并逐条核验。
3. 工具结果保存为独立 `SYSTEM` 消息，UI 显示“App 已验证”卡片。
4. 模型声称修改但没有成功工具结果时显示未执行说明，不将自然语言标成成功。

### Task 6：实现记忆库 UI

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/navigation/AppDestination.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/XinyuApp.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Create: `app/src/main/java/com/jingjing/xinyu/ui/companion/AgentMemoryScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`

**Steps:**
1. 陪伴中心和角色编辑器提供记忆库入口。
2. 页面支持按角色切换，显示类别、重要度、来源和更新时间。
3. 用户可新增、编辑、删除，删除前二次确认。
4. 深浅色、空状态、长文本和无自定义角色场景均可用。

### Task 7：支持复制聊天文本

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/components/MarkdownText.kt`

**Steps:**
1. Markdown 根内容进入 `SelectionContainer`。
2. 保留表格横向滚动、链接和代码块渲染。
3. 检查用户、AI 与系统回执文字均可长按复制。

### Task 8：增强日历热力与内容角标

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/calendar/FunctionalCalendarScreen.kt`

**Steps:**
1. 从记录和日程流计算有日记/日程的日期集合。
2. 日期格左上显示日记图标、右上显示日程图标，日期居中。
3. 三项状态改成高对比、长度随 1–5 级变化的微型进度条。
4. 检查当月/非当月、选中、今天、深浅色和窄屏布局。

### Task 9：版本、文档与验证

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `README.md`

**Steps:**
1. 升级为 versionCode 11、versionName 0.6.4。
2. 运行目标单测与迁移测试，再运行 `testDebugUnitTest`。
3. 运行 `lintDebug assembleDebug`，要求 Lint 0 error。
4. 在可用模拟器做冷启动与关键页面烟测；用户真实数据场景由用户手机验收。
5. 用 `aapt`、`apksigner` 和 SHA-256 核验 `Wujian-0.6.4-debug.apk`。

> 当前工作区不是 Git 仓库，因此不执行计划技能中的分步提交；所有改动仍按上述任务分批验证。
