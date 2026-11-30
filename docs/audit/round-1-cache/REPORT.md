# Audit round 1 — the extension cache and plugin lifecycle

Date: 30 November 2026

## What I checked

- `data/CacheSettings.kt` — the size limit numbers, the automatic limit and the LRU plan.
- `plugin/CacheStore.kt` — the LRU store (least recently used = oldest gets closed first).
- `plugin/ExtensionCache.kt` — the one on-screen session plus the paused ones.
- `plugin/HubSensorsImpl.kt` — sensor listeners.
- `plugin/PluginRuntime.kt` (`PluginSession`) — the pause/resume/destroy order.
- `ui/HubViewModel.kt`, `ui/HubApp.kt`, `ui/ExtensionHostScreen.kt` — the leave dialog and the
  crash marker (the small file that says "a plugin was open"; if it is left behind, the next start
  counts a crash strike).

## Bugs found and fixed

1. **Closing a plugin skipped `onPause` (Medium).** `dispose()` only called `onDestroy()`, so a
   plugin closed while it was running never heard about the pause. Now closing always runs
   `pause()` (which also releases sensors) and then `onDestroy()`, and a closed session ignores any
   later pause/resume, so `onResume` can never follow `onDestroy`. Commit `00977a8`.
2. **Pausing would have frozen the compass (High).** My first sensor release closed the open
   streams. A screen that was already collecting would then never start collecting again, so the
   compass would come back from the background dead. Pause now only unregisters the listener and
   resume registers the same stream again. Commit `37a1885`.
3. **An old build could be reopened under a new version (Medium).** Auto-update or a reinstall
   replaces the code on disk while the registry already shows the new version. Reopening the cached
   session would run the old code. A cached session whose version or entry class no longer matches
   is now closed and loaded fresh. Commit `cd272ff`.
4. **Settings → Clear cache deleted files under loaded plugins (Medium).** It deletes the dex
   output folder and every plugin's cache folder; with a cached plugin still loaded that could break
   the next class load or file write. The cache is now emptied first. Commit `51ae082`.
5. **The "Ask" dialog briefly kept a session with no screen.** The paused session is now handed
   aside (`detachActive`) while the dialog is up, and a screen that disappears for another reason
   (the activity was recreated) closes its still-active session instead of leaving it running with
   nothing drawing it.

## Checked and found correct

- A normal close or a cache never records a crash strike: the leave path clears the marker first.
- A disabled, updated or uninstalled extension loses its cached session.
- Cache settings (Auto, limit, Remembered choice) are saved and survive a restart; the cache itself
  is memory only, so a process kill just starts everything closed.
- Eviction closes (pause + dispose) the least recently used entries and the oldest one goes first;
  a plugin bigger than the whole limit is closed instead of cached.
- No new dependencies.

## Not tested

The plugin lifecycle order cannot be tested on a plain JVM (it needs Android classes). There is no
device or emulator in this workspace, so pause/resume, sensor release and the dialog were verified
by reading the code and by the unit tests for the LRU store, not by running them.
