# Keep everything plugins link against. Hub loads plugin dex with Hub's own class loader, so any
# renamed or removed symbol becomes a NoClassDefFoundError inside a third-party plugin.
-keep class dev.hub.sdk.** { *; }
-keep interface dev.hub.sdk.** { *; }
-keep enum dev.hub.sdk.** { *; }
-keep class * implements dev.hub.sdk.HubExtension { <init>(); }

# Compose runtime symbols are part of the plugin ABI too.
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.ui.** { *; }
-keep class androidx.compose.foundation.** { *; }
-keep class androidx.compose.material3.** { *; }
-keep class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }

# Reflection used to instantiate the plugin entry class by name.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-dontwarn org.jetbrains.annotations.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn kotlinx.serialization.**
