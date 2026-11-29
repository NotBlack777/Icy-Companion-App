import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The bundled samples are real plugin APKs built by their own modules, then packed into Hub's
// assets. On first launch Hub installs them through the exact same pipeline a GitHub download
// uses, so the plugin path is exercised by every install of Hub.
val bundledSamples = listOf("compass", "game2048")

val copyBundledExtensions = tasks.register<Copy>("copyBundledExtensions") {
    dependsOn(bundledSamples.map { ":extensions:$it:assembleDebug" })
    into(layout.buildDirectory.dir("generated/bundledAssets/bundled"))
    bundledSamples.forEach { name ->
        val module = project(":extensions:$name")
        from(module.layout.buildDirectory.file("outputs/apk/debug/$name-debug.apk")) {
            rename { "$name.apk" }
        }
        from(module.layout.projectDirectory.file("manifest.json")) {
            rename { "$name.manifest.json" }
        }
    }
}

android {
    namespace = "dev.hub.app"
    compileSdk = libs.versions.compileSdk.get().toInt()
    compileSdkMinor = 0

    defaultConfig {
        applicationId = "dev.hub.app"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
        vectorDrawables.useSupportLibrary = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Hub loads plugin dex against its own class loader, so obfuscating Hub would rename
            // the Compose and SDK symbols plugins link against. Keep R8 off; the keep rules are
            // still shipped for anyone who turns it on deliberately.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Sideloadable release APK straight from GitHub Actions, no keystore needed.
            signingConfig = signingConfigs.getByName("debug")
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

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/previous-compilation-data.bin")
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// The parent folder, so the assets keep their `bundled/` prefix inside the APK.
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/bundledAssets"))

tasks.named("preBuild") {
    dependsOn(copyBundledExtensions)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // The SDK is compiled into Hub on purpose: plugins resolve these classes from Hub's loader.
    implementation(project(":hub-sdk"))

    debugImplementation(libs.androidx.compose.ui.tooling)
}
