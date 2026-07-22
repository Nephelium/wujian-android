# 雾笺 0.6.3 会话导航、日程与主动陪伴 Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** 修复聊天滚动与记录复活，补齐角色删除、群头像、日程交互和私聊主动开场，并让 DeepSeek 请求重新形成可持续复用的完整前缀。

**Architecture:** 保持 Room schema 不变。滚动和初始化判断下沉为可测试的纯策略；角色删除使用仓库事务及显式关联清理；现有会话主动字段扩展到 DIRECT；AI 上下文拆分为稳定角色层、稳定会话层、历史层和稀疏动态层。

**Tech Stack:** Kotlin、Jetpack Compose、Room、DataStore、SharedPreferences、WorkManager、OkHttp、JUnit。

---

### Task 1：先记录架构边界与回归策略

**Files:**
- Create: `docs/adr/0017-agent-deletion-and-one-time-bootstrap.md`
- Create: `docs/adr/0018-cacheable-conversation-context-and-direct-proactivity.md`

**Steps:**
1. 记录“删除角色保留群历史”、无 schema 变更和密钥清理边界。
2. 记录一次性演示初始化、DIRECT 主动开场和缓存分层顺序。
3. 核对 ADR 与 `AGENT.md` 的本地优先、受控工具和至少两小时静默规则一致。

### Task 2：修复聊天初始定位与新消息跟随

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/chat/ConversationScrollPolicy.kt`
- Create: `app/src/test/java/com/jingjing/xinyu/domain/chat/ConversationScrollPolicyTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`

**Steps:**
1. 为首次定位、位于底部、阅读旧消息三种情况编写失败测试。
2. 实现纯策略：首次有数据时返回 `JUMP_TO_LATEST`；后续仅当旧最后可见索引距旧末尾不超过两项时返回 `FOLLOW_LATEST`。
3. 将页面的 `LaunchedEffect(messages.size, replying)` 改为记录旧消息数；首次调用 `scrollToItem`，跟随时才调用 `animateScrollToItem`。
4. 运行 `ConversationScrollPolicyTest`，确认进入长列表无逐项动画且旧消息阅读位置不被抢走。

### Task 3：修复删除记录后演示数据复活

**Files:**
- Create: `app/src/main/java/com/jingjing/xinyu/domain/bootstrap/BootstrapPolicy.kt`
- Create: `app/src/test/java/com/jingjing/xinyu/domain/bootstrap/BootstrapPolicyTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/WujianApplication.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`

**Steps:**
1. 写测试覆盖全新安装空库、已有安装空库、已有内容三种情况。
2. 仅在“新一次性标记和旧 showcase 标记都不存在且数据库为空”时调用演示初始化。
3. 初始化尝试完成后写入新标记；已有安装直接写标记而不补演示记录。
4. 保留 `seedIfEmpty()` 的事务性，但不再在每次 ViewModel 初始化时无条件调用。

### Task 4：实现普通 AI 角色删除并保留群历史

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/settings/SecretStore.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/ChatReplyPreferences.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/chat/ChatReplyPreferencesTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`

**Steps:**
1. 为 `ChatReplyPreferences.withoutAgent()` 编写失败测试，再实现私聊和所有群限制清理。
2. 仓库新增 `deleteStandardAgent`：拒绝秋叶；删除该角色私聊及其附件/会话记录；从群成员表移除；空群随同解散；保留非空群中的旧消息；最后删除角色。
3. ViewModel 在仓库成功后清除该角色 SecretStore 密钥与回复偏好。
4. 普通角色编辑弹窗增加删除入口，二次确认文案明确私聊删除、群发言保留；秋叶不显示。
5. 消息渲染在 senderId 已不存在时显示“已删除角色”，不伪装成普通“角色”。

### Task 5：把用户头像加入群头像

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/components/GroupAvatar.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`

**Steps:**
1. 将九宫格输入改为通用头像项，用户固定为第一项，AI 按群成员顺序追加，最多显示九项。
2. 用户没有图片时使用用户名首字；秋叶继续使用内置头像回退。
3. 更新会话列表和群聊页顶栏的两个调用点。

### Task 6：补齐日记页和主页日程交互

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/entries/FunctionalEntryEditorScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/home/FunctionalHomeScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/AppViewModel.kt`

**Steps:**
1. 日记/记录编辑器顶栏加入日历图标，在预览和编辑模式均可打开现有 `CalendarItemEditorDialog`。
2. 保存日程后关闭弹窗并通过事件提示保存成功，不改变正在编辑的日记内容。
3. 主页计算今日及未来日程，按时间排序取前三条；每条提供 48dp 复选框、标题、日期时间和编辑入口。
4. 勾选时保存 `isCompleted` 副本并刷新小组件；列表底部保留“新增日程”。
5. 空状态仍可直接新增日程。

### Task 7：缩小日记排版工具的视觉尺寸

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/entries/FunctionalEntryEditorScreen.kt`

**Steps:**
1. 工具栏垂直内边距从 8dp 降到 4dp、按钮间距从 6dp 降到 3–4dp。
2. 每项外层保持 48dp 触控区，内部可见 Surface 改为约 36dp 高、较小圆角和水平内边距。
3. 文本使用 `labelSmall`，图片按钮图标改为 18dp。
4. 检查长标签、深浅色和横向滚动，不以缩小可点击区域换取紧凑感。

### Task 8：让群聊和私聊都能独立主动开场

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/data/local/AppDaos.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/WujianRepository.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/ConversationScreen.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/ui/companion/CompanionHubScreen.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/chat/AutonomyPolicyTest.kt`

**Steps:**
1. DAO 候选查询移除 `type = 'GROUP'`，保留 `proactiveEnabled` 和到期条件。
2. 每次保存任意会话消息时，把 `nextProactiveAt` 更新为消息时间加该会话间隔。
3. 私聊主动分支只请求该角色一次：可回复多气泡或 PASS，不能启动自我接话循环；群聊继续有界多角色会话。
4. 下一资格时间固定为当前时间加设定间隔，不再额外随机 0–24 小时；间隔最低两小时。
5. 会话设置对 DIRECT 也展示主动开关和小时数；群聊额外保留自主消息条数。
6. 提示词明确可延续旧话题，也可自然开启新话题；没有内容时允许 PASS。
7. 会话中心副标题分别显示私聊/群聊主动状态。

### Task 9：重组请求前缀并保留按需长期记忆

**Files:**
- Modify: `app/src/main/java/com/jingjing/xinyu/domain/chat/PromptComposer.kt`
- Modify: `app/src/test/java/com/jingjing/xinyu/domain/chat/PromptComposerTest.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/ConversationOrchestrator.kt`
- Modify: `app/src/main/java/com/jingjing/xinyu/data/ai/OpenAiCompatibleClient.kt`

**Steps:**
1. 测试稳定角色层不含会话/回合状态，稳定会话层只含标题、类型、成员、用户名称、回复限制和条件式群聊规则。
2. 普通用户回合的动态层必须为空；仅主动开场、临近预算收束等特殊回合写动态尾段。
3. 客户端按“角色 system、本地资料 system、会话 system、历史、动态尾段”构造消息。
4. 移除每条用户消息都执行的自动历史召回和每轮秋叶跨窗口摘要；保留 `search_chat_history` 工具及用户设定的前后文半径。
5. 工具检索第二阶段在完全相同的基础输入后追加检索结果，使其可命中第一阶段请求边界。
6. 保持工具 schema、模型参数、JSON 字段插入顺序稳定，并在 README 说明缓存是 DeepSeek 的尽力而为机制。

### Task 10：版本、文档与验证

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `README.md`

**Steps:**
1. 升级为 versionCode 10、versionName 0.6.3。
2. 运行目标单测，再运行 `testDebugUnitTest`。
3. 运行 `lintDebug assembleDebug`，要求 Lint 0 error。
4. 在可用模拟器或设备上检查首次聊天定位、阅读旧消息时收新消息、角色删除、群头像、日程清单、深浅色工具栏和 DIRECT 主动设置；若本机无设备则明确交由用户验收。
5. 用 `aapt`、`apksigner` 和 SHA-256 核验 `Wujian-0.6.3-debug.apk`。

