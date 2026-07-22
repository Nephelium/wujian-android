# 雾笺 0.6.2 可中断群聊与缓存优化 Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** 让用户能随时插入 AI 群聊，限制并拆分角色回复，修复输入法、小组件发送和主页记录导航，并显著提高 DeepSeek 前缀缓存复用率。

**Architecture:** 不修改 Room schema。角色私聊与群内逐角色字数限制编码为 DataStore JSON 并进入备份；每个 AI 回合输出可拆为多条短消息，同一角色的连续消息写入后才轮到下一角色，用户新消息会取消当前网络请求和自主队列。AI 请求拆成稳定系统前缀、稳定本地资料、历史消息和末尾动态运行上下文，避免动态摘要破坏 DeepSeek 前缀缓存。

**Tech Stack:** Kotlin、Jetpack Compose、Room 2、DataStore、OkHttp、Coroutines、RemoteViews、JUnit。

---

### Task 1：冻结回复限制与拆分规则

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ChatReplyPreferences.kt`
- Create: `app/src/test/java/com/jingjing/xinyu/domain/chat/ChatReplyPreferencesTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/AppSettings.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/SettingsRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/backup/BackupManager.kt`

**Steps:**
1. 为私聊逐角色限制、群聊逐会话逐角色限制及兼容空 JSON 写测试。
2. 为 `[[MSG]]` 显式分段、自然段/句号拆分、总字数硬限制和群聊短气泡写测试。
3. 实现纯 Kotlin 编解码与拆分器，默认群聊总回复 240 字、私聊 1000 字，范围 40–4000 字。
4. 将 JSON 保存到 DataStore，并纳入备份恢复。

### Task 2：设置界面与提示词协议

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/settings/FunctionalSettingsScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`

**Steps:**
1. 普通角色编辑页增加该角色私聊最长回复字数。
2. 秋叶总设置增加秋叶私聊最长回复字数。
3. 群设置为每位已选成员提供独立最长回复字数。
4. 动态提示词写入本轮总字数限制、群聊短消息规则、`[[MSG]]` 分段协议、Markdown 鼓励和动作括号约定。

### Task 3：可中断的多人时序

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/ConversationTurnPolicyTest.kt`

**Steps:**
1. 输入框在 AI 回复时仍保持可用；用户发送新消息时取消该会话旧 Job。
2. 用户消息入库后等待短暂连发窗口，再启动 AI；后续用户消息会取消等待并重新计时。
3. OkHttp 改为可取消的异步协程桥接，避免被中断的旧请求继续计费。
4. 群聊每轮随机选择下一位，尽量不连续选择同一角色；不再固定轮换。
5. 单次模型输出按拆分器写成多条连续气泡，气泡间留可取消短间隔；下一位角色只能在这些消息发送完后读取完整上下文。

### Task 4：缓存友好的请求结构

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/chat/PromptComposerTest.kt`

**Steps:**
1. 将人格和固定权限规则组成稳定 system prompt，不包含会话标题、成员、剩余预算和检索结果。
2. 秋叶的记录资料作为第二段稳定前缀；当前会话历史按时间追加。
3. 会话成员、剩余预算、跨会话摘要、自动检索和工具检索结果移到历史之后的末尾 system 消息。
4. 跨会话摘要排除当前会话，防止本轮每条 AI 消息都改写前缀。
5. 保持工具 schema 顺序稳定；只有角色设置、资料或较早历史发生变化时才失去相应前缀缓存。

### Task 5：输入、动作样式、小组件与主页导航

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/widget/WidgetComposerActivity.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/model/MarkdownDocument.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/components/MarkdownText.kt`
- Test: `app/src/test/java/com/jingjing/xinyu/domain/model/MarkdownDocumentTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/home/FunctionalHomeScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/XinyuApp.kt`

**Steps:**
1. 聊天输入从 `String` 改为保存 selection/composition 的 `TextFieldValue`，修复左引号、左括号输入和光标回跳。
2. Markdown 行内解析识别中英文圆括号动作，统一用加粗和主题强调色显示。
3. 小组件点击发送后立即清空输入并乐观显示用户消息，AI 完成后刷新历史；聊天字号降一级。
4. 主页“最近留下的”卡片跳转该条记录的预览页，不再无响应。

### Task 6：版本、文档与验证

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `README.md`
- Create: `docs/adr/0015-interruptible-multi-bubble-chat.md`
- Create: `docs/adr/0016-cache-stable-ai-request-prefix.md`

**Steps:**
1. 升级为 0.6.2，输出 `Wujian-0.6.2-debug.apk`。
2. 运行目标单测与全部 `testDebugUnitTest`。
3. 运行 `lintDebug assembleDebug`，要求 0 个 Lint error。
4. 模拟器覆盖安装，验证 AI 回复中可输入、左括号/引号、动作样式、设置表单、小组件立即发送和最近记录跳转。
5. 用 `apksigner`、`aapt` 与 SHA-256 核验最终 APK。
