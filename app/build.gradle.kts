// 药做卡面 (Card Personality) app module.
// - LSPosed module: libxposed API 102 is compileOnly.
// - UI: Miuix 0.9.5-rc06 / COUI-Kit 17.0.1 / Compose.
// Build ONLY through scripts/build.ps1 (exclusive lock).
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.cardpersonality.honor"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.cardpersonality.honor"
        minSdk = 28
        targetSdk = 36
        // r19: DexKit ships native libs for 4 ABIs; all supported devices (Honor/OPPO/Xiaomi
        // test phones) are arm64, same restriction as the reference module.
        ndk {
            abiFilters += "arm64-v8a"
        }
        // VERSION POLICY (do not change):
        //  - versionCode is permanently pinned to 1 (never auto-incremented; no script bumps it).
        //  - versionName is semantic and user-visible (shown in-app) — bump per release.
        versionCode = 1
        versionName = "0.2.35"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // ---------------------------------------------------------------- signing
    // Release signing is configured from environment variables (CI secrets or local env):
    //   RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD
    // When they are absent (e.g. contributor PRs), the release build falls back to debug
    // signing so CI keeps working; official releases provide all four values.
    val releaseStoreFile = System.getenv("RELEASE_STORE_FILE")
    val releaseStorePassword = System.getenv("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")
    val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
        file(releaseStoreFile).exists() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/AL2.0",
            "META-INF/LGPL2.1",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/*.kotlin_module",
            "META-INF/*.version",
        )
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    // Legacy Xposed API: compile-only local stubs, never packaged into the APK.
    compileOnly(files("libs/libxposed-api-102.jar"))

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")

    implementation("androidx.compose.ui:ui:1.10.5")
    implementation("androidx.compose.foundation:foundation:1.10.5")
    implementation("androidx.compose.runtime:runtime:1.10.5")
    implementation("androidx.compose.ui:ui-tooling-preview:1.10.5")
    debugImplementation("androidx.compose.ui:ui-tooling:1.10.5")

    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-squircle:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-material:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc06")
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")
    implementation("io.github.itoseo:coui:17.0.1")
    implementation("io.github.itoseo:coui-icons:17.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    // r19: caller deoptimization (breaks ART inlining of one-line getters/loaders), ported from
    // oplus-card-customizer (GPL-3.0, attributed in-app); without it those hooks never fire.
    implementation("org.luckypray:dexkit:2.3.0")

    // JVM unit test: DexClassIndex is pure-JVM so the shipped wallet APK can be parsed on desktop
    // (the Xiaomi port has no test device). Only the test classpath, never packaged.
    testImplementation("junit:junit:4.13.2")
}
