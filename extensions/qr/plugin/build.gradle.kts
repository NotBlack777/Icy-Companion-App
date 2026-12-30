import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The Hub SDK coordinate comes from gradle.properties so a fork only edits one line.
// Inside the Hub repository itself the local :hub-sdk module is used instead.
val hubSdkCoordinate: String = providers.gradleProperty("hubSdk").orNull ?: ""

android {
    namespace = "dev.hub.extensions.qr"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        applicationId = "dev.hub.extensions.qr"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        // Never enable shrinking: Hub finds the entry class by name in classes.dex.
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

// Hub's process already contains the Kotlin runtime, so packaging a second copy only made every
// extension APK bigger. Keep the stdlib for unit tests, which run on the JVM.
configurations.matching { it.name == "releaseRuntimeClasspath" }.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}

dependencies {
    // compileOnly: these classes exist in Hub's process at runtime and must not be packaged.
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

    // QR encoding and decoding. Hub does not ship a barcode library, so this one is packaged
    // into the extension APK; it is the only extra dependency and is needed for the feature.
    implementation("com.google.zxing:core:3.5.3")

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.runtime)
}
