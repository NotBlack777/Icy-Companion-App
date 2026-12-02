# Keep everything plugins link against. Hub loads plugin dex with Hub's own class loader, so any
# renamed or removed symbol becomes a NoClassDefFoundError inside a third-party plugin.
-keep class dev.hub.sdk.** { *; }
-keep interface dev.hub.sdk.** { *; }
-keep enum dev.hub.sdk.** { *; }
-keep class * implements dev.hub.sdk.HubExtension { <init>(); }

# Compose symbols are part of the plugin ABI too, and a plugin may call any of them, so keep the
# whole surface by name (no obfuscation) and let R8 optimise inside it.
-keep class androidx.compose.** { *; }
-keep class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class kotlinx.serialization.** { *; }

# Hub's own json models are read through generated serializers; keep the shapes they name.
-keep @kotlinx.serialization.Serializable class dev.hub.app.** { *; }
-keepclassmembers class dev.hub.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# The application and activity are named from the manifest.
-keep class dev.hub.app.HubApplication { *; }
-keep class dev.hub.app.MainActivity { *; }

# Reflection used to instantiate the plugin entry class by name.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Ed25519 signing (net.i2p.crypto) references JDK-internal classes Android does not ship; the
# code path that would use them is never taken on device.
-dontwarn sun.security.**
-keep class net.i2p.crypto.eddsa.** { *; }

# androidx.security-crypto bundles Tink, whose errorprone annotations are compile-time only and
# are not on the Android classpath. R8 otherwise fails the release build on them.
-dontwarn com.google.errorprone.annotations.**

-dontwarn org.jetbrains.annotations.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn kotlinx.serialization.**
