# Audit — round 3: settings, cache control, display and release hardening

Scope: every change made on `freebuff/e152c3861081b38fba5174db` after the round-2 audit —
`b83f4d7` (refresh rate + FPS counter), `f4d5492` (settings categories + search), `6d3deeb`
(memory allocation control), `3132c7c` (content colour), `88eb853` (backdrop/map work), `e7fd573`
(R8 + baseline profile), and this round's fixes.

Checks: `:app:assembleDebug`, `:app:testDebugUnitTest` (80 tests, 0 failures) and
`:app:assembleRelease`. No device or emulator was available, so nothing below is a runtime result.

## Found and fixed

| # | Finding | Fix |
|---|---------|-----|
| 1 | Compose's default content colour is black. Screens never provided one, so a `Text` without an explicit colour rendered black on the dark backdrop — the reported extension names, and any other unfilled text (Add screen body, card titles). | `HubTheme` provides `LocalContentColor = onBackground`; cards with translucent containers set `contentColor` explicitly. `PaletteContrastTest` now checks ten text/container pairs for all four palettes in light and dark at 4.5:1. |
| 2 | `RefreshRates.supportedRates` truncated `hz.toInt()`, so a 59.94 Hz panel reported "59" and never offered the 60 Hz button (same for 119.88 → 120). | Rounds instead, with tests for both panels. |
| 3 | The backdrop repainted three full-screen radial gradients on every display frame, at whatever rate the panel ran (worse after the refresh-rate work). | Driven at ~12 updates a second; still drawn in the draw phase, so it never recomposes a screen. |
| 4 | `HubApp` rebuilt the cached-bytes map and the installed-id set on every recomposition, which invalidated the home grid and store list for unrelated updates. | `remember`ed `derivedStateOf` keyed on the source lists. |
| 5 | The cache slider wrote the setting on every drag pixel, i.e. a DataStore write per frame while dragging. | Local state during the drag, one save on release; the arrows save immediately; typed values are clamped, not snapped, so the number never changes under the finger. |
| 6 | R8 failed with `Missing class sun.security.x509.X509Key` (pulled in by the Ed25519 library). | `-dontwarn sun.security.**`; the JDK-internal path is never taken on Android. |
| 7 | Obfuscation risk to the plugin ABI. | Keeps were widened to `androidx.compose.**`, `kotlin.**`, `kotlinx.coroutines.**`, `kotlinx.serialization.**` and all of `dev.hub.sdk.**`; the release mapping shows those classes not renamed. Hub's `@Serializable` models keep their shapes and companions. |

## Checked and left alone

- **Security**: no change to install verification, signature pinning, permission prompts, the root
  switch or safe mode. The new code reads settings and display modes only.
- **Refresh-rate failure path**: `DisplayTuning.apply` is entirely wrapped; a rejected rate leaves
  the window as it was. `preferredDisplayModeId = 0` / `preferredRefreshRate = 0f` restores Auto.
- **`Surface.setFrameRate`**: not used. It needs a `Surface` Hub does not own at the point where the
  rate is chosen, and `preferredDisplayModeId` already picks the mode; adding it would be untested
  risk with no measurable gain.
- **Search**: `SettingsCatalog` is a pure object; category pages and search share one order, so a
  result always exists in the page it jumps to. Unknown ids fall back to a title-only card instead
  of a blank one.
- **Cache clamping**: `CacheLimits.clampMb` is applied on read, on arrow steps, on the slider snap
  and on typed input, and `setCacheLimitMb` clamps again before writing.
- **Release signing**: untouched. `checkReleaseSigning` still fails CI when no key is configured.

## Not verified

- Anything that needs a screen: the actual refresh rate the panel settles on, the FPS reading, the
  smoothness of scrolling, the dimmed Auto state, and R8's effect on a real install with a plugin.
- The baseline profile is present (`assets/dexopt/baseline.prof` in the release APK) and compiles,
  but its benefit can only be measured on a device.
