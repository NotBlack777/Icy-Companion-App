# CodeRabbit log

- 2026-12-02 12:02 UTC: Checked PR #3 on audit/repo-review (CI: Assemble debug APK success, release APK skipped). No new CodeRabbit review after latest pushes.

## Findings
- FIXED: Unattended auto-update restoring revoked permission — ExtensionInstaller.kt, AutoUpdater.kt, PinAndAutoUpdatePolicyTest.kt (3 tests). Unattended updates now keep only still-approved permissions.
- FIXED: Revoke made extension fail to reopen — PluginRuntime.kt now allows approved subset of requested permissions.
- FIXED: Quoted JSON secret keys not redacted — SecretRedactor.kt KEY_VALUE allows optional quote after key.
- FIXED: Settings token migration/save race — SettingsRepository.kt shared Mutex.
- FIXED: Compatibility required SDK ignored APK minSdk — CompatibilityChecker.kt uses max(manifest, apk).
- FIXED: Approved permissions mutable set — HubContextImpl.kt immutable @Volatile set.
- FIXED: Diagnostics export overwrite/no error handling — SettingsScreen.kt unique filename, write error, cleanup.
- FIXED: Default execAsRootAsync blocked caller thread — HubContext.kt runs off-thread and posts result.
- SKIPPED: SecretRedactor redactArgv/Authorization handling — already implemented.
- SKIPPED: SecureTokenStore failure propagation — already implemented.
- SKIPPED: ExtensionInstaller null APK minSdk — already returns null with manifest fallback.
- SKIPPED: ExtensionCache/HubViewModel revoke refresh — already refreshes active and drops cached.
- SKIPPED: HubSensorsImpl revoke unregistration — already implemented.
- SKIPPED: HomeScreen stale dialog — already resolves current record.
- SKIPPED: RootManager approval re-check under mutex — already implemented.
- SKIPPED: HubContextImpl protected reply helper — already present.
- SKIPPED: Root audit/command policy items — already implemented.
- SKIPPED: Root command queued work after pause/resume — lifecycle cancellation not wired; current mutex re-check keeps unapproved commands from running. Needs design decision.
- SKIPPED: Downgrade bridge for migrated token — design decision.
- NEEDS MY DECISION: None.

## Validation
- ./gradlew :app:assembleDebug :app:testDebugUnitTest — BUILD SUCCESSFUL (148 tests).

- 2026-12-02 12:11 UTC: NOTHING NEW. CodeRabbit review still in progress on f8f1e69; CI: Assemble debug APK success, release APK skipped. No new actionable findings available.
- 2026-12-02 13:05 UTC: NOTHING NEW. CodeRabbit review now complete on ff66378 (run 8e71fa6c, conclusion success, 0 annotations). Recent review covered only CODERABBIT_LOG.md and generated no actionable comments. CI: Assemble debug APK success, Attach release APK skipped. No new findings to address.
