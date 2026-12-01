# Audit round 2 — versions, installs, UI and docs

Date: 30 November 2026

## What I checked

- `data/Versions.kt` and `install/ExtensionInstaller.kt` — version ordering and the no-downgrade
  rule (Hub refuses to install a build older than the installed one).
- `root/RootManager.kt` — the superuser runner.
- `plugin/PermissionBridge.kt` — the one pending Android permission answer.
- `ui/SettingsScreen.kt`, `ui/HomeScreen.kt`, `ui/HubApp.kt` — the new cache UI.
- `README.md`, `docs/`, the SDK comments — text that no longer matched the code.

## Changes

1. **Tests for version ordering and the downgrade rule.** `compareVersions` and the downgrade
   check had no tests, and the check lived inside the installer where a unit test cannot reach it.
   The rule moved next to `compareVersions` (`isVersionDowngrade`) and `VersionsTest` now pins: text
   order vs number order, missing segments, `v` prefixes, build metadata, pre-release ordering and
   the exact point where an install counts as a downgrade. Commit `4dde932`.
2. **Docs now match the code.** The README described only long-press; the cache, the three-dot
   button, the CACHED badge and the pause rules were missing. The SDK comments claimed `onDestroy`
   runs whenever the plugin leaves and said nothing about sensors across a pause. Both updated.
   Commit `6895dcc`.

## Checked and found correct

- `RootManager` serialises commands, quotes every argument, caps output at 64k characters, clamps
  the timeout to 1–60 s, force-kills on timeout and never throws.
- `PermissionBridge` answers exactly once, even when a second request replaces the first or the
  activity is recreated between the request and the answer.
- Version strings are validated at install time, so the comparator only ever sees `1.2.3`-shaped
  versions.
- The Home card keeps the old long-press, the sheet is the same one (not a second menu), and the
  CACHED badge sits in the top-right corner above the three dots.

## Skipped / needs a decision

- `HubContext.execAsRoot` blocks the thread that calls it. The non-breaking fix is an added
  `execAsRootAsync` (new method with a default, so no plugin breaks) — needs your approval before
  the SDK changes.
- The saved GitHub token is stored as plain text in the app's private settings. Moving it to
  encrypted storage changes how it is read, so I want your go-ahead first.
