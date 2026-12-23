plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// versionCode 跟随 Git 提交数自动递增
fun gitCommitCount(): Int {
    return try {
        val process = ProcessBuilder("git", "rev-list", "--count", "HEAD")
            .directory(rootDir)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        if (process.waitFor() == 0) output.toIntOrNull()?.coerceAtLeast(1) ?: 1 else 1
    } catch (_: Exception) {
        1
    }
}

android {
    namespace = "io.github.ohmynfccard"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.ohmynfccard"
        minSdk = 32
        targetSdk = 37
        ndk {
            abiFilters += "arm64-v8a"
        }
        versionCode = gitCommitCount()
        versionName = "1.0.0-beta.0"

        val libxposedVersion = libs.versions.libxposed.get()
        val dexkitVersion = libs.versions.dexkit.get()
        val miuixVersion = libs.versions.miuix.get()
        val couiVersion = libs.versions.coui.get()
        val backdropVersion = libs.versions.backdrop.get()
        buildConfigField("String", "LIBXPOSED_VERSION", "\"$libxposedVersion\"")
        buildConfigField("String", "DEXKIT_VERSION", "\"$dexkitVersion\"")
        buildConfigField("String", "MIUIX_VERSION", "\"$miuixVersion\"")
        buildConfigField("String", "COUI_VERSION", "\"$couiVersion\"")
        buildConfigField("String", "BACKDROP_VERSION", "\"$backdropVersion\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        jniLibs {
            excludes += "**/libandroidx.graphics.path.so"
        }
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

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.squircle)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.material)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.nav)
    implementation(libs.backdrop)
    implementation(libs.shapes)
    implementation(libs.coui)
    implementation(libs.coui.icons)
    implementation(libs.kotlinx.serialization.json)
    // r19: caller deoptimization (breaks ART inlining of one-line getters/loaders), ported from
    // oplus-card-customizer (GPL-3.0, attributed in-app); without it those hooks never fire.
    implementation(libs.dexkit)

    testImplementation(libs.junit)
}
