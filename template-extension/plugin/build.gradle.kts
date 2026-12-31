import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The Hub SDK coordinate comes from gradle.properties so a fork only edits one line.
// The local :hub-sdk module is used by default; the coordinate is the JitPack fallback.
val hubSdkCoordinate: String = providers.gradleProperty("hubSdk").orNull ?: ""

android {
    namespace = "dev.hub.template"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        applicationId = "dev.hub.template"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        // Never enable shrinking: Hub finds your entry class by name in classes.dex.
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    lint {
        abortOnError = false
    }
}

// Hub's process already contains the Kotlin runtime, and a plugin resolves kotlin.* through Hub's
// own class loader, so packaging a second copy only makes every extension APK bigger. This is the
// same exclusion the sample extensions in the Hub repository use.
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}

dependencies {
    // compileOnly is the whole trick: these classes already exist in Hub's process at runtime.
    // Packaging them here would create duplicate classes and break the plugin.
    if (findProject(":hub-sdk") != null) {
        compileOnly(project(":hub-sdk"))
    } else {
        compileOnly(hubSdkCoordinate)
    }
    compileOnly(platform(libs.androidx.compose.bom))
    compileOnly(libs.androidx.compose.runtime)
    compileOnly(libs.androidx.compose.ui)
    compileOnly(libs.androidx.compose.foundation)
    compileOnly(libs.androidx.compose.material3)
    compileOnly(libs.kotlinx.coroutines.android)
}
