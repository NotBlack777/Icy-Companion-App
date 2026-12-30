import java.util.concurrent.TimeUnit
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// ---------------------------------------------------------------------------------------------
// Versioning
//
// The version comes from the git tag CI checked out (`v1.2.3` -> 1.2.3, versionCode 10203).
// A local build on an untagged commit gets 0.0.0/1 so it is obviously not a release.
// Overrides: -PhubVersion=1.2.3, -PversionCode=10203 (also read from HUB_VERSION_NAME).
// ---------------------------------------------------------------------------------------------

/** A `v*` tag pointing at HEAD, or null when HEAD is not tagged (or git is unavailable). */
fun gitTagAtHead(): String? = try {
    val process = ProcessBuilder("git", "tag", "--points-at", "HEAD")
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    if (!process.waitFor(10, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        null
    } else {
        output.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("v") && it.length > 1 }
            .minByOrNull { it.length } // v1.0.0 over a longer tag that shares the prefix
    }
} catch (_: Exception) {
    null
}

/**
 * Largest major that still fits: 214_747 * 10_000 + 99 * 100 + 99 = 2_147_479_999, still below
 * Int.MAX_VALUE, because Android and Play read versionCode as a signed 32-bit value.
 * 214_748 would only fit with a minor and patch of 0, so it is not a usable bound.
 */
val maxVersionMajor = 214_747

/**
 * major*10_000 + minor*100 + patch, or null when the triple cannot be encoded without breaking
 * ordering (minor/patch outside 0-99) or overflowing Int. Null means the tag is not a release we
 * can publish; the caller fails the build unless -PversionCode was given.
 */
fun encodeVersionCode(triple: Triple<Int, Int, Int>): Int? {
    val (major, minor, patch) = triple
    if (major !in 0..maxVersionMajor) return null
    if (minor !in 0..99 || patch !in 0..99) return null
    return major * 10_000 + minor * 100 + patch
}

/** major.minor.patch of a tag, ignoring a leading `v` and any prerelease/build suffix. */
fun versionTriple(raw: String): Triple<Int, Int, Int>? {
    val parts = raw.removePrefix("v").substringBefore('-').substringBefore('+').split('.')
    if (parts.size !in 1..3) return null
    val numbers = parts.map { it.toIntOrNull() ?: return null }
    if (numbers.any { it < 0 }) return null
    return Triple(numbers[0], numbers.getOrElse(1) { 0 }, numbers.getOrElse(2) { 0 })
}

val versionSource = providers.gradleProperty("hubVersion").orNull
    ?: providers.environmentVariable("HUB_VERSION_NAME").orNull
    ?: gitTagAtHead()

val releaseVersion = versionSource?.removePrefix("v")?.takeIf { it.isNotBlank() }
val releaseVersionTriple = releaseVersion?.let { versionTriple(it) }
val hubVersionName = releaseVersion ?: "0.0.0"
val versionCodeOverride = providers.gradleProperty("versionCode").orNull?.toIntOrNull()
val tagVersionCode = releaseVersionTriple?.let(::encodeVersionCode)
val hubVersionCode = versionCodeOverride ?: tagVersionCode ?: 1

if (releaseVersion != null && versionCodeOverride == null && tagVersionCode == null) {
    throw GradleException(
        "Hub: cannot derive a versionCode from \"$releaseVersion\". minor and patch must be 0-99 " +
            "and major at most $maxVersionMajor so the value fits in an Int and keeps ordering. " +
            "Use a tag like v1.2.3, or pass -PversionCode=<n> explicitly.",
    )
}
if (releaseVersion == null) {
    logger.lifecycle("Hub: no v* tag on HEAD, building version $hubVersionName ($hubVersionCode).")
}

// The encoding above is only exercised when a tag build happens to pick a version, so a broken
// bound or a swapped minor/patch would ship an APK that cannot upgrade the previous one. Pin the
// encoding with a task every assemble (and therefore CI) runs, so a regression fails the build.
val verifyVersionCodeEncoding = tasks.register("verifyVersionCodeEncoding") {
    group = "verification"
    description = "Checks that version tags still encode to ordered, in-range versionCodes."
    doLast {
        val failures = mutableListOf<String>()
        fun encoded(triple: Triple<Int, Int, Int>, expected: Int?) {
            val actual = encodeVersionCode(triple)
            if (actual != expected) failures += "$triple encoded to $actual, expected $expected"
        }
        fun sorted(lower: Triple<Int, Int, Int>, higher: Triple<Int, Int, Int>) {
            val low = encodeVersionCode(lower)
            val high = encodeVersionCode(higher)
            if (low == null || high == null || low >= high) {
                failures += "$lower ($low) did not sort below $higher ($high)"
            }
        }
        fun parsed(tag: String, expected: Triple<Int, Int, Int>?) {
            val actual = versionTriple(tag)
            if (actual != expected) failures += "versionTriple(\"$tag\") was $actual, expected $expected"
        }

        // Known values, including the release tag used by the release docs.
        encoded(Triple(1, 2, 3), 10_203)
        encoded(Triple(1, 0, 0), 10_000)
        encoded(Triple(0, 1, 0), 100)
        encoded(Triple(0, 0, 0), 0)

        // The whole accepted range has to fit in an Int. The expected number is written out
        // instead of recomputed from maxVersionMajor: the same formula here would overflow in
        // step with the implementation and hide exactly the bug this guard is for.
        encoded(Triple(maxVersionMajor, 99, 99), 2_147_479_999)
        encoded(Triple(maxVersionMajor + 1, 0, 0), null)
        encoded(Triple(maxVersionMajor, 100, 0), null)
        encoded(Triple(0, 100, 0), null)
        encoded(Triple(0, 0, 100), null)
        encoded(Triple(-1, 0, 0), null)

        // Every accepted triple must be a non-negative Int, because a wrapped value would make a
        // newer release look older to the package installer.
        for (major in listOf(0, 1, 1_000, maxVersionMajor - 1, maxVersionMajor)) {
            for (minor in listOf(0, 1, 98, 99)) {
                for (patch in listOf(0, 1, 98, 99)) {
                    val code = encodeVersionCode(Triple(major, minor, patch))
                    if (code == null || code < 0) {
                        failures += "Triple($major, $minor, $patch) encoded to $code, expected a non-negative Int"
                    }
                }
            }
        }

        // A later release must always outrank an earlier one, across each field.
        sorted(Triple(1, 2, 3), Triple(1, 2, 4))
        sorted(Triple(1, 2, 99), Triple(1, 3, 0))
        sorted(Triple(1, 99, 99), Triple(2, 0, 0))
        sorted(Triple(maxVersionMajor - 1, 99, 99), Triple(maxVersionMajor, 0, 0))

        // Tag parsing feeds the encoding, so keep its accepted and rejected shapes pinned too.
        parsed("v1.2.3", Triple(1, 2, 3))
        parsed("1.2", Triple(1, 2, 0))
        parsed("v3", Triple(3, 0, 0))
        parsed("v1.2.3-rc.1", Triple(1, 2, 3))
        parsed("v1.2.3+build.7", Triple(1, 2, 3))
        parsed("v1.2.3.4", null)
        parsed("v1..3", null)
        parsed("vx", null)

        if (failures.isNotEmpty()) {
            throw GradleException(
                "Hub: the tag-to-versionCode encoding regressed (app/build.gradle.kts):\n" +
                    failures.joinToString("\n") { "  - $it" },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Release signing
//
// The key is never in the repository: CI decodes it from HUB_KEYSTORE_BASE64 into a temp file
// and passes the four variables below. See docs/RELEASING.md.
// ---------------------------------------------------------------------------------------------

val hubKeystorePath = providers.environmentVariable("HUB_KEYSTORE_PATH").orNull
val hubKeystorePassword = providers.environmentVariable("HUB_KEYSTORE_PASSWORD").orNull
val hubKeyAlias = providers.environmentVariable("HUB_KEY_ALIAS").orNull
val hubKeyPassword = providers.environmentVariable("HUB_KEY_PASSWORD").orNull
val releaseKeystore = hubKeystorePath
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }
    ?.takeIf { it.isFile }
val hasReleaseSigning = releaseKeystore != null &&
    !hubKeystorePassword.isNullOrBlank() &&
    !hubKeyAlias.isNullOrBlank() &&
    !hubKeyPassword.isNullOrBlank()
val ci = providers.environmentVariable("CI").map { it == "true" }.orElse(false)

// The bundled samples are real plugin APKs built by their own modules, then packed into Hub's
// assets. They are release builds (not debug), so no debug flag or debug-only code is shipped
// inside Hub. On first launch Hub installs them through the exact same pipeline a GitHub download
// uses, so the plugin path is exercised by every install of Hub.
// asset name, Gradle project path, and manifest.json relative to the repository root.
val bundledSamples = listOf(
    Triple("compass", ":extensions:compass", "extensions/compass/manifest.json"),
    Triple("game2048", ":extensions:game2048", "extensions/game2048/manifest.json"),
    Triple("calculator", ":extensions:calculator:plugin", "extensions/calculator/manifest.json"),
    Triple("unitconverter", ":extensions:unitconverter:plugin", "extensions/unitconverter/manifest.json"),
    Triple("notes", ":extensions:notes:plugin", "extensions/notes/manifest.json"),
    Triple("stopwatch", ":extensions:stopwatch:plugin", "extensions/stopwatch/manifest.json"),
    Triple("flashlight", ":extensions:flashlight:plugin", "extensions/flashlight/manifest.json"),
    Triple("qr", ":extensions:qr:plugin", "extensions/qr/manifest.json"),
    Triple("level", ":extensions:level:plugin", "extensions/level/manifest.json"),
    Triple("soundmeter", ":extensions:soundmeter:plugin", "extensions/soundmeter/manifest.json"),
)

val copyBundledExtensions = tasks.register<Copy>("copyBundledExtensions") {
    dependsOn(bundledSamples.map { "${it.second}:assembleRelease" })
    into(layout.buildDirectory.dir("generated/bundledAssets/bundled"))
    bundledSamples.forEach { (name, projectPath, manifestPath) ->
        val module = project(projectPath)
        // Extension modules have no signing config, so AGP names the release output "-unsigned".
        // That is fine: Hub never installs these files with Android, it loads them itself.
        from(module.layout.buildDirectory.file("outputs/apk/release/${module.name}-release-unsigned.apk")) {
            rename { "$name.apk" }
        }
        from(rootProject.file(manifestPath)) {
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
        versionCode = hubVersionCode
        versionName = hubVersionName
        vectorDrawables.useSupportLibrary = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    signingConfigs {
        // Local builds without the keystore get no release signing config at all: AGP then produces
        // an unsigned APK, which is safer than silently shipping a debug-key build. CI refuses to
        // get that far; see checkReleaseSigning below.
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = hubKeystorePassword
                this.keyAlias = hubKeyAlias
                this.keyPassword = hubKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                // v3 keeps the same key today but lets the signing key be rotated later without
                // another uninstall for everyone, and some installers prefer it over v2 alone.
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // R8 is on for release: it removes code Hub never reaches and shrinks unused resources,
            // which is most of the debug-to-release size difference. Hub loads plugin dex against
            // its own class loader, so everything a plugin can link against (the SDK, Compose,
            // Kotlin and coroutines) is kept by name in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Only the real release key, never the debug key: `adb install`/package installer
            // refuses updates whose signing key differs, so a debug-signed release could never
            // upgrade a proper one (and vice versa).
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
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

// A release build in CI must be signed with the release key. Locally, an unsigned APK is a
// reasonable outcome; in Actions it is not, so fail with an actionable message instead of
// publishing app-release-unsigned.apk.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    description = "Fails a CI release build when the release keystore is not configured."
    doLast {
        if (hasReleaseSigning) return@doLast
        val message = "Release signing is not configured. Set HUB_KEYSTORE_PATH, " +
            "HUB_KEYSTORE_PASSWORD, HUB_KEY_ALIAS and HUB_KEY_PASSWORD (docs/RELEASING.md)."
        if (ci.get()) throw GradleException(message) else logger.warn("Hub: $message The APK will be unsigned.")
    }
}

tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    dependsOn(checkReleaseSigning)
}

// The parent folder, so the assets keep their `bundled/` prefix inside the APK.
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/bundledAssets"))

tasks.named("preBuild") {
    dependsOn(copyBundledExtensions, verifyVersionCodeEncoding)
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
    implementation(libs.androidx.security.crypto)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Ed25519 verification for signed extension releases: java.security only has Ed25519 from
    // API 33 and Hub supports 26. See ExtensionSignature.
    implementation(libs.eddsa)

    // The SDK is compiled into Hub on purpose: plugins resolve these classes from Hub's loader.
    implementation(project(":hub-sdk"))

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
