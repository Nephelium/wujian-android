# ADR-0007：Room、DataStore 与 Keystore 分责保存

## 状态

Accepted

## 决策

- Room 是记录、每日状态、日历事项、聊天、附件索引和 AI 操作历史的单一事实来源。
- Preferences DataStore 保存提供商、模型、Base URL、安静时段、陪伴名称、头像 URI 和可编辑人格提示词。
- API Key 使用 Android Keystore 生成的 AES/GCM 密钥加密，只在运行时解密，不进入数据库、DataStore、日志或备份。
- 数据库从版本 1 开始；后续版本必须提供显式迁移，禁止破坏性降级。

## 结果

业务数据可以响应式观察和事务更新，轻量设置不需要数据库表，密钥不会随普通备份泄露。卸载 App 后 Keystore 密钥和本地数据一并失效，用户需重新填写 API Key。
