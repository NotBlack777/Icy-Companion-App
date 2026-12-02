# Night shift log

Automated maintenance runs on branch `night/auto`. One item per run, from the safe list in the
run instructions. FORBIDDEN areas (root, permissions/revoke, signatures/keys/signing, CI and
release workflows, token storage and redaction, installer/updater and the plugin SDK API) are
never edited; anything noticed there is written under NEEDS REVIEW instead.

## Runs

### 2026-12-01 21:31 UTC — item (a) compiler and lint warnings

- **Did:** cleared every Kotlin compiler warning in the app module that is inside an allowed area.
  - Deprecated `Icons.Filled` arrow/list icons → `Icons.AutoMirrored.Filled.*` (5 call sites).
  - `StoreScreen`: an unnecessary safe call (`state.index?.extensions.orEmpty()`) inside the
    `else` branch that already proved the index non-null → `state.index.extensions`.
  - `PaletteContrastTest`: a redundant `toDouble()` (the expression was already `Double`).
- **Files:** `app/src/main/kotlin/dev/hub/app/ui/CacheAllocation.kt`,
  `app/src/main/kotlin/dev/hub/app/ui/SettingsScreen.kt`,
  `app/src/main/kotlin/dev/hub/app/ui/StoreScreen.kt`,
  `app/src/test/kotlin/dev/hub/app/ui/theme/PaletteContrastTest.kt`.
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  145 tests, 0 failures, 0 errors, 0 skipped. `:app:compileDebugKotlin` re-ran and printed no
  warnings.
- **Skipped (forbidden area):** `hub-sdk/.../HubContext.kt:85` still calls the deprecated
  `execAsRoot` in its default `execAsRootAsync`; `SecureTokenStore.kt` still uses the deprecated
  `EncryptedSharedPreferences` / `MasterKey` APIs. Both live in forbidden files (SDK API and
  token storage).

### 2026-12-02 08:18 UTC — item (b) missing unit tests

- **Did:** added tests for pure logic that had none.
  - `CacheLimits`: stepping (in-range + direction clamp), snapping to the nearest step, usage fraction (empty/invalid and clamping).
  - New `UiFormatTest`: `formatBytes` unit boundaries.
- **Files:** `app/src/test/kotlin/dev/hub/app/data/CacheLimitsTest.kt`,
  `app/src/test/kotlin/dev/hub/app/ui/UiFormatTest.kt` (new).
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  152 tests, 0 failures, 0 errors, 0 skipped.
- **Simplification noted (review of run a):** the StoreScreen smart-cast change is correct but reads
  as a null dereference to a newcomer; an explicit non-null branch would be clearer. Left as-is
  because the compiler proves it safe.

### 2026-12-02 10:33 UTC — item (c) accessibility pass

- **Did:** small, behaviour-neutral accessibility fixes.
  - `HomeScreen`: the options menu button was 36dp (below the 48dp touch target) → 48dp.
  - Added `overflow = TextOverflow.Ellipsis` to four `maxLines = 1` texts that could clip at
    large font sizes (HomeScreen version line, SettingsScreen section + "Remove from cache",
    CacheAllocation detail line).
- **Files:** `app/src/main/kotlin/dev/hub/app/ui/HomeScreen.kt`,
  `app/src/main/kotlin/dev/hub/app/ui/SettingsScreen.kt`,
  `app/src/main/kotlin/dev/hub/app/ui/CacheAllocation.kt`.
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  152 tests, 0 failures, 0 errors, 0 skipped.
- **Not changed:** icon `contentDescription = null` entries that sit next to visible text (decorative);
  TalkBack labels for those are already provided by their parent buttons.

### 2026-12-02 10:39 UTC — item (d) performance pass

- **Did:** added stable keys to the one lazy list that had none: the root-command log dialog
  (`items(rootLog)` → `itemsIndexed(..., key = { index, entry -> "$index:${entry.timestamp}" })`).
  Avoids needless recomposition of audit rows when the list changes.
- **Files:** `app/src/main/kotlin/dev/hub/app/ui/SettingsScreen.kt`.
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  152 tests, 0 failures, 0 errors, 0 skipped.
- **Skipped (too risky / unclear without profiling):** other potential recomposition/main-thread
  improvements (filtering in composables, startup work in HubApplication) — not touched this run.

### 2026-12-02 10:49 UTC — item (f) small readability cleanup

- **Did:** extracted the repeated `entries.firstOrNull { it.name == id } ?: default` lookup into
  `enumFromId` (new `EnumLookup.kt`) and used it in CacheBehavior, ThemeMode, HubPalette,
  RefreshRateMode and ExtensionFilter. No behaviour change.
- **Files:** `app/src/main/kotlin/dev/hub/app/data/EnumLookup.kt` (new),
  `CacheSettings.kt`, `SettingsRepository.kt`, `RefreshRates.kt`, `ExtensionFilter.kt`.
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  152 tests, 0 failures, 0 errors, 0 skipped.
- **Item (e) docs:** no documentation mismatch found against the code in this pass (README, SDK.md,
  RELEASING.md, store/README.md, template-extension/README.md all matched versions, permissions
  and default URLs). Skipped.

### 2026-12-02 11:05 UTC — item (g) offline store cache

- **Did:** added a small on-disk cache for the store catalog so the Store tab can show the
  last good catalog when the network is unavailable.
  - New `StoreCache`: writes the fetched store JSON keyed by its source URL (URL on the first
    line, body after); a URL change makes the old cache unreadable.
  - `StoreRepository.load()` now writes successful fetches to the cache and falls back to the
    cached body on a network failure (parse errors are not masked by stale cache).
  - Wired through `AppContainer` using `app.cacheDir/store-cache.txt`.
- **Files:** `app/src/main/kotlin/dev/hub/app/store/StoreCache.kt` (new),
  `app/src/main/kotlin/dev/hub/app/store/StoreRepository.kt`,
  `app/src/main/kotlin/dev/hub/app/AppContainer.kt`,
  `app/src/test/kotlin/dev/hub/app/store/StoreCacheTest.kt` (new).
- **Test result:** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL,
  StoreCacheTest (5 tests) plus existing suite, 0 failures, 0 errors, 0 skipped.
- **Notes:** no TTL or size limit yet; cache lives in the app cache dir and may be cleared by
  the OS. Forced refresh (`load(force = true)`? none) still re-fetches when online.

## NEEDS REVIEW

- `hub-sdk/src/main/kotlin/dev/hub/sdk/HubContext.kt:85` — the default `execAsRootAsync` calls the
  deprecated blocking `execAsRoot` on the caller's thread, so it does not honour the documented
  "off the calling thread, result on the main thread" contract. SDK file: needs an owner decision.
- `app/src/main/kotlin/dev/hub/app/data/SecureTokenStore.kt` — `EncryptedSharedPreferences` and
  `MasterKey` are deprecated in the current AndroidX Security library. Replacing them changes
  token storage, so it is out of scope for the night shift.
- Advisories left over from the CodeRabbit review on `audit/repo-review` (PR #3), still open at the
  time of this run: compatibility preflight (items 8-9), diagnostics export naming/cleanup (11),
  and the shared root reply helper's remaining callbacks (10). All in forbidden or unfinished areas.

## NOT DONE YET

- (b) extra unit tests, (c) accessibility pass, (d) performance pass, (e) docs vs code,
  (f) dead code cleanup.
  (g) offline store cache — basic disk cache added this run; further polish (TTL,
  size limits, forced refresh semantics) left for review.

### 2026-12-02 11:36 UTC — item (a) lint warning (autoboxing state)

- **Did:** fixed the remaining Compose lint warning `AutoboxingStateCreation` in `HubViewModel`:
  `var installedBytes by mutableStateOf(0L)` → `mutableLongStateOf(0L)`, plus the import.
  Behaviour-neutral; the property stays `Long`.
- **Files:** `app/src/main/kotlin/dev/hub/app/ui/HubViewModel.kt`.
- **Test result:** `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` → BUILD SUCCESSFUL;
  `:app:lint` no longer reports `AutoboxingStateCreation` (0 occurrences).
- **Other lint warnings left:** gradle wrapper/dependency version and data-extraction-rules/SDK_INT checks
  are version/manifest concerns, not safe one-line code fixes; logged, not touched.
