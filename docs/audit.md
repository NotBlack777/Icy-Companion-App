# Hub screen audit (Master prompt 1, Phase 2)

Branch: `feature/audit-pass`, date: 2026-12-30.

Scope: every Hub screen was read for crashes, lag, layout breaks (small screens, large system
font, landscape) and leaks. No device or emulator was available, so each item below was checked
by reading the code and (where the fix is plain logic) by a unit test. Items that need a real
screen are marked **untested on a device**.

## Fixed in this pass

| # | Screen / file | Finding | Fix |
|---|---|---|---|
| 1 | Ambient backdrop (`ui/theme/Backdrop.kt`) | **Lag / battery.** The drift loop used `withFrameNanos` in an endless loop. That asks the display for a new frame on every vsync, so Hub kept the panel at its maximum refresh rate (60/90/120 Hz) even when nothing on screen was moving. | Replaced with a timed loop (`delay(83 ms)`) that moves the drift angle by real elapsed time (`advanceBackdropDrift`). The canvas still redraws only ~12 times a second and read the state inside the draw pass (no recomposition). New `BackdropDriftTest`. |
| 2 | Home (`ui/HomeScreen.kt`) | **Layout break.** Title, update-all button, search box and filter chips were a fixed header above the grid. On a small screen in landscape or with a large system font the header can be taller than the screen, leaving the tile grid clipped or nearly zero height (the outer `Column` did not scroll). | The whole screen is now one `LazyVerticalGrid`; the header is a full-width item that scrolls with the tiles. Empty and "no match" states are full-width items too. Drag ordering still ignores header items because it only matches tile ids. |
| 3 | Home tiles (`ui/HomeScreen.kt`) | **Layout break.** Each tile had a fixed `aspectRatio(0.94f)`. With a small screen and a large font the fixed height became shorter than the icon, name, version and menu row, clipping the bottom of the card. | Tiles now use a minimum height (`heightIn(min = 128.dp)`) and wrap their content; they grow when the font is large and stay equal width in the two columns. |
| 4 | Store (`ui/StoreScreen.kt`) | **Layout break.** Same fixed-header problem: title, type chips, search box and sort chips stayed above the list. In landscape the list had almost no height left. | The whole Store is now one `LazyColumn`; the header is its first item and scrolls away. Loading, error, empty and card states are list items. The title size was reduced from 34 sp to 30 sp to match the other top-level screens. |
| 5 | Settings → Cache (`ui/CacheAllocation.kt`) | **Layout break.** The memory stepper row and its value box had a fixed 48 dp height. With a large system font the 17 sp number was clipped inside the box. | Both use `heightIn(min = 48.dp)` so they keep the old size normally and grow for large fonts. |
| 6 | Lock screen (`ui/LockScreen.kt`) | **Layout break.** The lock message column was centered but not scrollable; on a short landscape screen with a large font the Unlock button could be pushed off screen. | Content sits in a scrollable, centered `Box`; it stays centered when it fits and scrolls when it does not. |
| 7 | Extension host / plugin session (`plugin/HubContextImpl.kt`, `plugin/PluginRuntime.kt`) | **Leak.** `HubContextImpl` owns a main-thread `Handler` and a coroutine scope (usage writes, async root results) that were never released when a session was destroyed. A closed session kept the handler queue and scope alive, and a root result could still be posted to a dead plugin. | Added `HubContextImpl.dispose()`: marks the host inactive, unregisters sensor streams, cancels the scope and removes pending handler callbacks. `PluginSession.destroy()` calls it even if the plugin's `onDestroy` throws. |

## Checked and already safe (no change)

- **Refresh rate default is already the device maximum.** `HubSettings.refreshRate` defaults to
  `RefreshRateMode.MAX` and `RefreshRateMode.fromId` falls back to `MAX`, so a fresh install
  (or an unreadable saved value) asks the window for the fastest reported display mode.
  `RefreshRates.pick(MAX)` takes the mode with the highest Hz. The fixed-mode chips only show
  rates the panel reports. No change needed.
- **FPS overlay** (`FpsOverlay.kt`) also uses `withFrameNanos`, but that is its job (it counts real
  frames), it only runs while the user has the switch on (off by default), and it stops when the
  composable leaves the screen.
- **Crashes / bounds:** no unchecked indexing, `!!`, or casts in the screens. Home drag only
  touches ids that exist. Store list keys include the position to survive duplicate entries in a
  hand-edited `store.json`. `ExtensionInfoDialog` and the root log `LazyColumn` are scrollable
  and size-capped. Permission and install errors are caught and shown as text.
- **Main-thread work:** network, file and database work in the view model runs on
  `Dispatchers.IO` (installer, updater, store, trust, themes, storage size, manifest reads,
  rollback). Screen-level reads are small (`SettingsCatalog.search`, `DiagnosticsReport.build`,
  `formatDate`).
- **Lifecycles / leaks:** `MainActivity` attaches and detaches the permission bridge; pending
  permission answers survive recreation in `PermissionBridge`. The session marker is cleared on
  dispose and pause. Sensor streams are unregistered on pause, revoke and now on dispose. The
  cache and plugin sessions are dropped on uninstall, disable, update, rollback and the panic
  switch. `ViewModel` coroutines cancel with the activity; the update download cancels and
  deletes its partial file.
- **Dialogs / sheets:** `AlertDialog` text columns scroll (`ExtensionInfoDialog`), the cache
  question uses a clickable row plus checkbox, and all sheets/dialogs have text that can wrap.
  Label columns in `InfoRow` / `DetailLine` have a fixed width but no fixed height, so large
  fonts wrap the label instead of clipping it.
- **Landscape / edge-to-edge:** the activity handles orientation and screen-size changes without
  recreation, the root scaffold consumes system bar insets, and the bottom bar and FAB stay
  clear of content through bottom padding.

## Untested on a device (please check on the phone)

1. Home in landscape and with the largest system font: the header scrolls away, tiles are fully
   visible and long-press dragging still works.
2. Store in landscape with large font: header scrolls away and cards are reachable.
3. Settings → Cache with a large font: the number and arrows in the memory stepper are not
   clipped.
4. Lock screen (Whole app lock) in landscape with a large font: the Unlock button is reachable.
5. Ambient background on: scrolling feels the same or smoother, and the glows still drift slowly.
6. Opening, closing and caching extensions repeatedly does not keep sensor streams or callbacks
   alive (check battery use while Hub sits idle).

## NEEDS REVIEW / known limit

- Opening a plugin for the first time runs class loading and the plugin's `onCreate` on the main
  thread inside composition (`ExtensionHostScreen`). A large plugin can make the open jank for a
  moment. Moving it to a background dispatcher would change the session lifecycle and is out of
  scope for this audit; the screen already guards it and shows a crash screen on failure.
- Loading the Store starts one request per theme and per repository at once (currently 23 themes).
  They run on the IO dispatcher and cannot block the UI, but a slow network can make many
  parallel requests. A small concurrency limit is a possible follow-up.
- `HubSensorsImpl`: after a plugin's `sensors` permission is revoked and granted again while a
  stream is still being collected, the existing stream stays registered-but-unregistered until
  the plugin pauses and resumes (or reopens). This is a plugin API edge case, not a screen leak;
  record it for a later task.
