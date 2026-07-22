plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.kapt") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

// Java's Windows argument-file handling can corrupt non-ASCII classpath entries.
// Keep rebuildable outputs in an ASCII-only Gradle cache path while source stays here.
val wujianBuildRoot = gradle.gradleUserHomeDir.resolve("wujian-build")
layout.buildDirectory.set(wujianBuildRoot.resolve("root"))

subprojects {
    layout.buildDirectory.set(wujianBuildRoot.resolve(name))
}
