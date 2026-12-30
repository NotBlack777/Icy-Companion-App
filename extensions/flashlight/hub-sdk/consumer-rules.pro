# The Hub host and every plugin talk to each other through these exact names.
# They must never be renamed or stripped.
-keep interface dev.hub.sdk.HubExtension { *; }
-keep class dev.hub.sdk.** { *; }
-keep enum dev.hub.sdk.** { *; }
