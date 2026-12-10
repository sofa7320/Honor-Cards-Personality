// Root build script for 药做卡面 (Card Personality)
// Toolchain:
//   Gradle 9.9.3 + JDK 24 (bytecode Java 17) + AGP 9.5.3 + Kotlin 2.5.0 + Miuix 0.9.5-rc05
// Xposed: libxposed API 102 is compileOnly.
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0" apply false
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
