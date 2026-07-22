# ADR-0004：在纯 ASCII 路径生成 Gradle 构建产物

## 状态

Accepted

## 背景

源码位于含中文字符的 Windows 目录。Android Gradle Plugin 可以通过项目级开关继续构建，但 JDK 21 的测试工作进程会在参数文件 classpath 中错误解析中文路径，导致已经编译存在的测试类仍报 `ClassNotFoundException`。

## 决策

源码保留在当前目录，设置 `android.overridePathCheck=true`。所有可重建产物输出到 `gradle.gradleUserHomeDir/wujian-build/`，确保测试工作进程的 classpath 只包含 ASCII 构建路径。

## 结果

### 正面

- 不需要移动用户的项目目录；
- 命令行测试、Android Studio 构建和 APK 输出均可工作；
- 构建产物与源码分离。

### 负面

- APK 不位于惯常的 `app/build/outputs/`；
- 不同签出的同名项目会共享构建根名，未来并行维护多个副本时需要加入路径哈希。

## 曾考虑的替代方案

- 移动项目到英文路径：会破坏用户现有目录组织。
- 创建目录联接或永久盘符映射：会引入额外的工作区外系统状态。
