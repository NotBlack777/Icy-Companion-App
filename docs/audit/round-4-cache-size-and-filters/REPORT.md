# Audit — round 4: why the compass "cached 1.4 MB", filters, plugin size

Triggered by "the compass caches 1.4 MB, why does a small game need that much".

## What the 1.4 MB actually was

Not memory. `ExtensionCache` reported

```kotlin
session.approxBytes = (usedHeapBytes() - before).coerceAtLeast(MIN_SESSION_BYTES)
```

with `MIN_SESSION_BYTES = 1_500_000L`. When a plugin grows the heap by less than 1.5 MB — which a
compass does, because it reuses Compose and Kotlin classes that Hub already loaded — the estimate
was replaced by that flat 1.5 MB, and `formatBytes` printed it as "1.4 MB" (1.5 MB is 1.43 MiB).
Nothing was actually holding 1.4 MB; the compass's parked session is its instance, its
`HubContext`, its class loader and nothing else (sensors released by `onPause`/`pauseSensors`, the
Compose composition gone when its screen leaves).

**Fix**: `data/SessionFootprint.estimate()`. The measured heap growth is used as-is, with a 128 KB
floor for the class loader, rounded up to whole 4 KB. A compass now reads at about 128 KB; a heavier
plugin still reports its real growth. Tests cover the negative-growth, tiny-growth and rounding
cases.

## Extension APK size

While checking the same number, the bundled samples turned out to be ~900 KB each for one Kotlin
file: the Kotlin plugin puts `kotlin-stdlib` on the runtime classpath, so every extension APK carried
a second copy of the Kotlin runtime that Hub already has in its process (plugins resolve `kotlin.*`
through Hub's class loader, which is also why `androidx.compose.**` and `kotlin.**` are kept by name
for R8).

**Fix**: both sample modules exclude `kotlin-stdlib` from their runtime classpaths.

| APK | before | after |
|-----|--------|-------|
| compass debug | 926 KB | 25 KB |
| game2048 debug | 971 KB | 38 KB |
| Hub debug (bundles both) | 17.0 MB | 16.2 MB |

Documented in `docs/SDK.md` for anyone building a plugin outside this repository.

## Home search filters

Search alone could not answer "what is cached" or "what has an update". The grid now has All /
Cached / Updates / Disabled chips with live counts, combined with the search box (filter first, then
search), and search also matches the description. `data/ExtensionFilter.kt` is pure and covered by
seven tests; the empty state names the active filter and offers "Show all".

## Not verified

- No device: the new estimate's real numbers, and that a plugin whose APK no longer contains the
  Kotlin runtime still loads (it resolves `kotlin.*` from Hub, the same path Compose already uses).
- Release APK size after the plugin change was not rebuilt in this round.
