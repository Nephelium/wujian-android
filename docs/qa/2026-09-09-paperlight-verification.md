# 雾笺 0.7.0 本地交付与验证

2026-09-09。范围：七项代码审查修复、雾光纸笺视觉、首页内心天气与月历、小组件、壁纸导入、AI 提示词与主动聊天节奏、DeepSeek v4.1 图片输入。本文记录本地构建和验证；验证完成后，用户明确授权上传代码与 APK 至 GitHub。未在用户真机安装。

## 本地安装包

- 文件：`Wujian-0.7.0-debug.apk`，93,686,997 字节；作为 [v0.7.0 Release](https://github.com/Nephelium/wujian-android/releases/tag/v0.7.0) 附件分发，APK 不进入源码历史。
- 包名 `com.jingjing.xinyu`；版本 `0.7.0` / versionCode `16`；最低 API 26，目标 API 35。
- SHA-256：`fe0feae38cb8f937b6277edbeb505a4e11a6c8a31b02ca681495072873a27d08`。
- 新旧包签名 SHA-256 相同：`2d49cff6ca6560e844e443ab93b3c2e2764876d80e95a6e06287fbacdc3d0863`。
- 逐项检查待交付源码和 APK 解压内容，提供的真实密钥匹配数均为 0。证据：[package-verification.json](package-verification.json)。

## 更新与数据保留

1. 在旧版设置中导出完整备份，保存到应用以外的位置，例如系统下载目录，并另存一份到电脑。
2. 直接打开新版 APK，选择安装/更新。不要先卸载，不要清除应用数据。
3. 更新后核对旧聊天、图片和记录；这一步应在仍保留外部备份时进行。
4. 若必须卸载，先确保外部完整备份有效；重装后恢复备份并重新填写密钥。卸载会删除应用私有数据库和 Keystore，不能把“重装”与“覆盖更新”等同。

在隔离的 API 36.1 模拟器上，先运行 0.6.8，写入含富文本和图片的非空样例，再使用 `adb install -r` 覆盖为 0.7.0。升级前后，6 条记录、4 条聊天、1 条每日状态、1 条日程、1 条附件的完整内容摘要及图片 SHA-256 均一致。证据：[升级前](upgrade-before.json)、[升级后](upgrade-after.json)。升级验证结束后才继续写入视觉测试样例；所有截图中的测试记录均为合成内容。

本轮保持 Room schema 版本 3、原应用 ID 和原签名。该证据验证的是非空数据覆盖更新，不是用户真机、所有品牌设备或卸载重装。不会对未观察到的历史数据丢失原因作结论。

## 功能改动

| 范围 | 完成的行为 |
|---|---|
| 内心天气 | 精力、压力、社交意愿改为三张语义状态小笺，使用叶片、涟漪、对话图案与文字描述，小字保留 0–5 原值；不改变旧数据和量表。首页与日历详情复用。 |
| 月历 | 七档柔色心情表情、日期选中态、小圆点记录提示、图例和回到今天；完整状态在选中日期下方展示。 |
| 全应用外观 | 统一浅色和深色的字阶、纸页色、圆角、边线、导航、输入框、弹窗、聊天气泡与编辑页。 |
| 壁纸 | 新生成 4 张水彩风景，连同现有图片组成 12 张内置画廊；支持相册导入、预览、文字保护遮罩、全局/单会话/桌面小组件设置、随时段变化。 |
| 桌面小组件 | 两种尺寸共享主题和壁纸；随手记、日程、聊天快捷窗口均更新；窗口重建保留输入草稿。 |
| AI 文档修改 | 标题修改完整保留富文本和图片；纯文本工具拒绝无声覆盖复杂文档。修订检查、写入和日志在同一事务。 |
| 撤销 | 当前聊天页面新增操作历史和回执撤销；内容有后续人工修改时拒绝覆盖；批量撤销保持原子性。 |
| 编辑器 | 离开前可保存、继续编辑或放弃；窗口重建保留草稿；保存冲突不抹掉输入。 |
| 备份恢复 | 先校验内容和设置，再替换；设置写入失败补偿设置并回滚 Room；包含壁纸及撤销所需图片；恢复前快照使用唯一文件名。 |
| 日期与上下文 | 聊天汇总采用 05:00 逻辑日；预算优先保留近期记录及其 ID，避免截掉最新内容。 |
| 图片 | 导入文件复制到本地私有目录；限制尺寸、修正 EXIF 方向并压缩上传；支持最多 4 张、最近 3 个图片回合；最新图片不可读时明确报错，可继续回复已保存的消息。 |

主动聊天仅参考真实用户消息。适应节奏开启时，在用户设定的最短间隔和静默时段之上，频繁互动可到约 4 小时间隔，一般互动约 12 小时；离开一天、三天、一周分别退到约 1 天、2 天、1 周。主动消息没有得到回应时至少间隔 1 天；从未聊天则不主动开场。以上是最早允许时间，WorkManager、系统省电、模型决定和用户设置可能使实际消息更晚或不发送。

人格提示词减少重复模板式安慰、无依据的心理解读和催促回复；陪伴模式在实际会话中生效，已有自定义角色设定保留。请求把固定人格与规则置前，历史随后，易变的本地参考内容和当前时间置后，以改善公共前缀的复用；本轮验证了顺序稳定性，未测量长期缓存命中率提升。连接测试展示服务端返回的输入与缓存 token 数；[DeepSeek 缓存文档](https://api-docs.deepseek.com/guides/kv_cache/)说明其为尽力命中。

## DeepSeek v4.1 的实测与配置

2026-09-09 使用用户提供文件中的 DeepSeek 凭据，仅向官方接口进行小规模验证：

- `deepseek-v4.1-flash` 返回 HTTP 400，模型不存在。
- `deepseek-v4.1-flash-expires-on-0910` 返回 HTTP 200，响应模型字段与请求一致。
- Android 应用实际 HTTP 与图片编码链路识别了新生成的湖面、远山、水雾图片；输入 1014 tokens，当次缓存命中 0。证据：[live-vision.json](live-vision.json)。

新配置采用实测全名，已有自定义配置保留。设置中可使用“使用已验证的 v4.1 Flash”，或导入包含 `来源：deepseek` 与 `API Key：…` 的文本，然后保存。密钥只在设备运行时加密保存。

该全名包含 `expires-on-0910` 到期标记，不能保证此后仍可用；如失效，需要填入届时真实可用的 v4.1 名称。应用不会悄悄切为 v4，也不把本次测试当作长期可用性保证。图片消息格式参照 [官方视觉输入说明](https://api-docs.deepseek.com/guides/vision/)。

## 实际执行的验证

构建环境：Windows、Android Studio 自带 JBR、Gradle 8.10.2；隔离只读 AVD `Medium_Phone_API_36.1`，1080×2400。未卸载、未清应用数据。

```powershell
$env:JAVA_HOME='D:\Android Studio\jbr'
.\gradlew.bat test lintDebug assembleDebug assembleDebugAndroidTest --offline --console=plain
adb -s emulator-5580 install -r Wujian-0.7.0-debug.apk
adb -s emulator-5580 install -r app-debug-androidTest.apk
adb -s emulator-5580 shell am instrument -w com.jingjing.xinyu.test/androidx.test.runner.AndroidJUnitRunner
```

- `test`：Debug、Release 各 29 组 / 111 项，0 失败、0 错误、0 跳过。两种构建运行同一套用例，不能理解为 222 个独立场景。
- `lintDebug`：0 Error、35 Warning、4 Information；未新增禁用检查的绕过配置。
- `assembleDebug` 与测试 APK：成功。原始日志：[final-build.txt](final-build.txt)。
- Android runner：16 个入口通过，0 失败，40.816 秒。日志：[android-instrumentation.txt](android-instrumentation.txt)。其中非空升级和在线识图入口默认不做实际动作，已分别用下面的参数单独实测，不计为普通批次中的在线验证。
- `UpgradeSafetyTest`：分别使用 `-e upgradePhase seed` 和 `-e upgradePhase verify`，中间安装新 APK，验证非空数据一致性。
- `VisionInputTest`：使用 `-e liveVision true`，密钥由临时私有文件传入，并由测试在结束时移除；测试包没有真实密钥。
- `DataSafetyTest` 7 项：富文档与图片保留、撤销、后续人工修改保护、并发修订冲突、复杂文档保护、05:00 日界线、设置故障补偿与备份完整回环。
- 实际 Android MediaStore 内容 URI 导入聊天图片和壁纸，删除测试自建的原相册条目后，本地副本仍可解码及上传。
- 四个主页面、聊天、壁纸选择/应用、编辑器重建、未保存提示与实际保存完整走通。
- 两种尺寸的实际 RemoteViews 在浅/深色中渲染；三个小组件快捷窗口在浅/深色中启动、输入、重建并验证草稿。

UI 自动化等待导航动画和主题应用完成后再取图。旧 Espresso 3.6.1 在 API 36.1 使用已移除的反射入口，更新为仅测试依赖 3.7.0；没有改应用最低/目标版本。小组件历史读取和输入焦点分开触发，键盘不再等待历史读取。

## 改版截图

截图来自上述模拟器，非设计稿。蓝色纯色聊天图片是升级验证所用的合成图片。

| 页面 | 浅色 | 深色 |
|---|---|---|
| 内心天气 | [查看](screens/inner-weather-light.png) | [查看](screens/inner-weather-dark.png) |
| 首页 | [查看](screens/home-light.png) | [查看](screens/home-dark.png) |
| 月历 | [查看](screens/calendar-light.png) | [查看](screens/calendar-dark.png) |
| 聊天 | [查看](screens/conversation-light.png) | [查看](screens/conversation-dark.png) |
| 4×2 小组件 | [查看](screens/widget-wide-light.png) | [查看](screens/widget-wide-dark.png) |
| 2×2 小组件 | [查看](screens/widget-compact-light.png) | [查看](screens/widget-compact-dark.png) |
| 小组件随手记 | [查看](screens/composer-note-light.png) | [查看](screens/composer-note-dark.png) |
| 小组件日程 | [查看](screens/composer-event-light.png) | [查看](screens/composer-event-dark.png) |
| 小组件聊天 | [查看](screens/composer-chat-light.png) | [查看](screens/composer-chat-dark.png) |

其他：[壁纸图库](screens/wallpaper-light.png)、[编辑器](screens/editor-light.png)、[未保存提示](screens/editor-unsaved-dialog.png)、[设置](screens/settings-dark.png)、[陪伴](screens/companion-light.png)、[记录](screens/entries-light.png)。壁纸提示词及来源见 [美术生成记录](../plans/2026-09-09-paperlight-artwork.md)。

## 尚未覆盖的边界

- 未在用户真机测试，也未验证所有厂商桌面的小组件绑定/刷新限制；RemoteViews 和实际快捷 Activity 已验证。
- 未进行数天的后台调度、缓存成本或主动聊天体验追踪。
- Room 与 DataStore 的补偿覆盖正常异常路径；两者不共享底层存储事务，未宣称突然断电/强杀过程中的跨存储完全原子性。外部完整备份仍是更新和重装的必要保护。
- 测试前后内容摘要和截图已保存在本报告目录；真实数据库、完整备份与运行时凭据不纳入公开仓库。
