# TASK.md — Hub v1.6 follow-up list

This file is the build list for the next Hub release. Every item came from the v1.5.0 follow-up
review. Tick an item only when its code, tests and docs are in `main`; leave the rest unticked
for the next run. Do the same on the phone with `docs/RELEASE_CHECKLIST.md`.

Status key: `[x]` done in this repository (CI or local tests pass), `[ ]` still open.

---

- [x] TASK 1: One identity per extension across built-in and Store copies
  - WHAT: One extension id has one installed record. A Store install replaces the built-in copy with the publisher's signed release and pins that publisher key. Built-in upgrades must never touch a copy that came from a repo or a local file.
  - DONE: Store cards label the action (Install / Get from Store / Reinstall / Install release) and explain the source. Pure helpers in `StoreInstallMatch` with tests in `StoreIdentityTest`; the existing bundled-upgrade skip for non-bundled copies is covered too.
  - LEFT: Test the real Store install of each of the 8 extensions on the phone.

- [x] TASK 2: Check UI button, report and release checklist
  - WHAT: A button in Hub that tells the owner how the UI looks for this device, so checking UI bugs needs no PC or adb.
  - DONE: Settings → About → Check UI opens `UiCheckScreen`. It reads the real screen size, density, font scale, landscape/portrait, active theme colours, effects, app lock and extension counts, runs the pure checks in `UiAudit.kt`, shows PASS/WARN/FAIL rows and builds a shareable text report (Share report) with a Run benchmarks button. `UiAuditTest` covers contrast, small screen, large font, effects, app lock and the report. `docs/RELEASE_CHECKLIST.md` has the exact phone steps.

- [x] TASK 3: Signing key backup, recovery and rotation plan
  - WHAT: Say where each key lives, how to keep copies, what to do when one is lost, and how to rotate safely.
  - DONE: `docs/KEYS.md` covers the Hub release keystore and the extension key, both fingerprints, recovery for every lost item, and rotation rules. It states honestly that the extension key currently exists only in the 8 repo secrets and that GitHub does not show secrets back, so those 8 secrets must not be overwritten.
  - LEFT: Mint and store an encrypted backup copy of the extension key during a future planned rotation.

- [x] TASK 4: One shared release workflow for all extensions
  - WHAT: Replace the 8 copied extension release workflows with one reusable workflow in the Hub repo so a future change means editing one file, and the missing tag check cannot drift.
  - DONE: `.github/workflows/extension-release.yml` (workflow_call with `extension` and `hub_ref` inputs) checks out `extensions/<name>` from Hub at `hub_ref`, checks the tag against `manifest.json`, builds, signs and publishes `plugin.apk`, `manifest.json`, `extension.sig`. `docs/RELEASING.md` and `docs/SDK.md` explain it. The 8 extension repos call it with `uses: …/extension-release.yml@v1.6.0`.
  - LEFT: A workflow_dispatch run of hub-calculator (run 52926940532) built and signed through the shared workflow successfully; the publish step waits for the next real extension tag (for example v1.0.1 after a version bump).

- [x] TASK 5: Open performance limits from the audit
  - WHAT: Move the first plugin open off the main thread, and make the Store open fast and work offline from a saved copy.
  - DONE: `ExtensionHostScreen` now loads the plugin on the IO dispatcher, shows a loading screen ("Opening <name>…") and only composes the session when ready. `StoreRepository` saves the last valid store list per URL to `store-cache.json` and returns it with `fromCache` when the network or file fails; Store shows "Showing the last saved store list…". `StoreCacheTest` covers the cache encode/decode rules.
  - LEFT: Confirm the loading screen, smoothness and offline Store on the phone.

- [x] TASK 6: Stronger lock and first-use root consent
  - WHAT: Re-lock after a short time away, and ask once before an extension opens with root.
  - DONE: New `LockTimeout` setting (Right away / After 1 minute / After 5 minutes / Only when Hub restarts) under Settings → Security → Lock again after leaving; `relockAfterBackground` clears the unlock after the chosen time. First-use root consent: when an extension with approved root opens and Allow root is on, Hub asks "Allow root for <name>?" once; Allow opens it, Don't allow stays closed and offers Allow root or Back. Grant/revoke/panic clears the answer. Tests in `RootConsentAndLockTest`.

- [ ] TASK 7: Accessibility and extreme-style pass
  - WHAT: Check TalkBack labels, touch target sizes, large fonts, all 29 themes, effects and reduced motion.
  - DONE SO FAR: Check UI now measures 6 real colour pairs for the active theme (fails under 3:1, warns under 4.5:1 for text), warns on small screens, large fonts, heavy effect layers and app-lock timeout, and reports reduced motion / battery saver. Button, chip, text field and FAB components already have minimum heights from the theme tokens. Code-level screen-by-screen audit (Home, Store, Settings, Add extension, Extension host, Permissions, Cache allocation): added Role.Button to combinedClickable SheetAction and to the uninstall text and cache allocation clickable; added toggleable semantics with Role.Checkbox to the remember-choice row in AddExtensionScreen; set contentDescription to null on HubBottomItem icon to avoid duplicate TalkBack announcements; made UiAudit "Labels and state" check dynamic based on touch target and text size. Unit tests (406) and assembleDebug pass.
  - LEFT: Physical-device checks that cannot be done in CI: run TalkBack on Home, Store, Settings, Add extension and the dialogs on a real phone and confirm every control speaks its name, role and state; confirm reduced motion and battery saver behaviour. Contrast verified programmatically for all 29 store themes using the UiAudit.contrastRatio formula: no FAIL (all pairs >= 3.0:1). Two themes have a non-failing WARN on accent text on primary: Mint Leaf (3.4:1) and Solarized Daylight (3.7:1), both below the 4.5:1 text threshold but above the 3.0:1 floor. These need a phone with TalkBack and all themes installed.

- [x] TASK 8: CI checks that Store entries are real, and pin GitHub Actions
  - WHAT: Every Store entry must point at a live signed release that matches the manifest and APK, and workflows must use fixed Action commits.
  - DONE: `.github/scripts/verify_store_releases.py` checks all 8 extension entries and 29 theme entries against GitHub: release exists, assets exist, id and tag match the manifest, and Ed25519 `extension.sig` verifies over Hub's exact payload. It passed locally against the real v1.0.0 releases (`store check passed`). `.github/workflows/build.yml` has a `store-check` job and every `uses:` is pinned to a full commit SHA with a version comment.

- [x] TASK 9: Encrypted backup and restore
  - WHAT: Save settings and themes to a passphrase-protected file and restore them later without the GitHub token.
  - DONE: `Backup.kt` (PBKDF2-HMAC-SHA256 210,000 rounds + AES-GCM, versioned envelope, 512 KB limit) and `SettingsBackup` (settings, theme packs, cache choices, pins, refresh rates, root consents). Settings → Security → Backup and restore uses Android's document picker and passphrase dialogs. The token, installed registry, APKs and logs are never included. `BackupTest` covers round trip, wrong passphrase, tamper, format checks and the no-token rule.
  - LEFT: Try save and restore with a real file on the phone.

- [ ] TASK 10: Separate process for plugins (crash isolation)
  - WHAT: Run plugins in a `:plugin` process with HubContext over IPC so an extension crash or memory spike cannot take Hub down. Design is in `docs/ISOLATION.md`.
  - LEFT: Not started. It is a large change to the plugin lifecycle and needs the owner's answers in `docs/ISOLATION.md` (20–40 MB per warm cached plugin; one installed package per extension for the real sandbox; who draws the close button). Do not start without that decision.

- [x] TASK 11: Per-extension activity and permission history
  - WHAT: Show when an extension used or was given a capability, so the revoke and panic buttons mean more.
  - DONE: The existing bounded usage log in `PermissionUsageLog` now also records granted, revoked, all-revoked, root allowed and root denied events from `HubViewModel`; `PermissionsScreen` labels them ("allowed", "turned off", "root allowed at open", "root denied at open"). Root commands stay in the Settings → Security root audit log (redacted). Uninstalling or clearing history still clears it.

- [x] TASK 12: Extension author kit
  - WHAT: Make the template a GitHub template repository, add a local manifest and signature checker, publish hub-sdk as a versioned package and bump its version.
  - DONE: `hub-sdk` version bumped to 1.1.0 (API level 1 unchanged) in `HubSdk.kt`, `hub-sdk/build.gradle.kts` and all 8 local copies (`scripts/sync_extension_sdk.py` keeps them in sync). `template-extension/scripts/check-extension.py` checks the manifest rules and the Ed25519 signature; it passed against the real v1.0.0 Calculator release. `template-extension/README.md` and `docs/SDK.md` describe the kit and the local SDK copy option. Standalone template repo `NotBlack777/hub-extension-template` verified via GitHub API: public, is_template=true, contains hub-sdk 1.1.0, scripts/check-extension.py, scripts/sync-sdk.py, scripts/sign-extension.sh, docs and the release workflow. scripts/check-extension.py pushed to all 8 extension repos via the GitHub API.
  - LEFT: none.

---

## Notes for the next run

- Re-run `docs/RELEASE_CHECKLIST.md` on the phone after installing v1.6.0, and fill in the result.
- Do not overwrite the 8 `EXT_SIGNING_KEY` secrets; see `docs/KEYS.md`.
- After a new Hub tag, update `hub_ref` (and the workflow `@ref`) in the extension repositories when
  their code changes.
