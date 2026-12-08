# Hub extension template

A complete, forkable Hub extension: one Kotlin class, one Compose screen, a toast, haptics and
private storage. Push a tag and GitHub Actions builds the plugin and attaches it to a Release, which
is exactly what Hub's **Add extension** screen downloads.

```
.
├── manifest.json                     what Hub reads: id, name, version, entry class, permissions
├── plugin/
│   ├── build.gradle.kts              compileOnly Hub SDK + Compose, no shrinking
│   └── src/main/
│       ├── AndroidManifest.xml       intentionally empty of components
│       └── kotlin/dev/hub/template/TemplateExtension.kt
├── scripts/sign-extension.sh         Ed25519-signs the APK and writes extension.sig
├── scripts/verify-extension.sh       checks a signature the same way Hub does
├── gradle/libs.versions.toml         pinned toolchain, same Compose as Hub
└── .github/workflows/release.yml     tag → build → sign → attach apk + manifest + signature
```

## Make it yours

1. **Fork or copy** this folder into a new repository. Keep `.github/` and `gradle/` (including the
   wrapper) so CI can build.
2. **Point at the SDK.** `gradle.properties` has a single line:

   ```properties
   hubSdk=com.github.NotBlack777.Icy-Companion-App:hub-sdk:v1.2.2
   ```

   The trailing segment is the git tag `v1.2.2`, `v` included: JitPack publishes the tag name
   verbatim, so the tag and the coordinate must match exactly. That coordinate is built by JitPack
   from the Hub repository's `hub-sdk` module at tag `v1.2.2`. The Hub repository is public, so no
   token is needed.

   If you work from a Hub fork, push a tag there first and change the owner/repository. JitPack
   builds the module the first time it is requested, so the very first CI run can fail while JitPack
   is still compiling; re-run it. If your fork stays private, `docs/SDK.md` in the Hub repository
   has the token options (`401` means no token, `403` means the token cannot see the repository).
3. **Rename the extension.** Change `applicationId` and `namespace` in `plugin/build.gradle.kts`, the
   package of `TemplateExtension.kt`, and in `manifest.json` the `id`, `name`, `entryClass` and
   `description`. The `id` is the identity Hub stores; changing it later makes Hub treat the plugin
   as a different extension.
4. **Build the UI** in `Content()`, using ordinary Compose and the `HubContext` you get in
   `onCreate`.
5. **Publish.** Bump `version` in `manifest.json`, commit, then:

   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```

   The tag and the manifest must agree: tag `v1.0.1` needs `"version": "1.0.1"` in
   `manifest.json`. The workflow stops before signing when they differ, so a forgotten version bump
   cannot publish a release that Hub would treat as an update that never arrives.

   The workflow runs `:plugin:assembleRelease`, signs the result, re-checks the signature against
   the exact files it is about to upload, and attaches `plugin.apk`, `manifest.json` and
   `extension.sig` to the release. In Hub, paste the repository URL on the Add extension screen, or
   ask for the repository to be added to `store/store.json`.

A plugin APK is never installed by Android, so it needs no APK keystore. It **does** need the
detached Ed25519 signature below: Hub refuses to install or update an unsigned release, because the
signature is how it knows an update comes from the same author.

## Add it to the Store

A pasted repository URL is enough to install your extension in Hub. To make it show up in the
**Store** tab for everybody, add one entry to `store/store.json` in the Hub repository (see
`store/README.md`) after the release is published:

```json
{
  "name": "Compass",
  "repo": "NotBlack777/hub-compass",
  "id": "compass",
  "icon": "🧭",
  "author": "NotBlack777",
  "description": "A live compass driven by the rotation vector sensor.",
  "addedAt": "2026-12-08"
}
```

`repo` is the only required field. Hub installs from that repository's **latest release**, so the
newest release there must be the extension (one repository per extension). The `id` is optional: Hub
resolves the real id from the release manifest, and it is what makes the Store show "Installed" for
the right card.

## Signing your extension (required)

Each release carries `extension.sig`, an Ed25519 signature over the APK, `manifest.json`, the
extension id and the version. On the first install Hub shows the key's SHA-256 fingerprint and pins
it when you approve. Every later update must be signed by that same key; a different key, a bad
signature or a missing file is refused, including by auto-update.

1. **Create the key once**, in Termux or any machine with OpenSSL 3:

   ```bash
   pkg install openssl   # Termux
   openssl genpkey -algorithm ED25519 -out ext-signing.pem
   ```

   Back this file up. If you lose it you cannot publish updates for anyone who already installed
   your extension: they would have to uninstall and reinstall, because Hub treats a new key as a
   different publisher.

2. **Store it as a repository secret.** Base64 the key and add it as `EXT_SIGNING_KEY` in
   **Settings → Secrets and variables → Actions**:

   ```bash
   base64 -w0 ext-signing.pem | termux-clipboard-set
   ```

3. **Push a tag.** The workflow decodes the secret, runs `scripts/sign-extension.sh` and attaches
   `extension.sig` next to the APK and manifest. The script prints the fingerprint, which should be
   the same one Hub shows on the install screen.

To sign by hand (a laptop, or a local build):

```bash
scripts/sign-extension.sh out/plugin.apk out/manifest.json ext-signing.pem out/extension.sig
```

### Check the signature before you publish

```bash
scripts/verify-extension.sh out/plugin.apk out/manifest.json out/extension.sig
```

It rebuilds the signed message from the files on disk, reads the raw key out of `extension.sig` and
verifies it with OpenSSL, which is the same check Hub performs. `OK` with a fingerprint means Hub
will accept the three files; any error means Hub would refuse them, usually because the APK or the
manifest changed after signing. The release workflow runs this between signing and uploading.

### What exactly is signed

The signature is over this UTF-8 string, with no trailing newline:

```
hub-extension-signature-v1
<lowercase hex SHA-256 of plugin.apk>
<lowercase hex SHA-256 of manifest.json>
<manifest id>
<manifest version>
```

`extension.sig` is JSON so it can be inspected:

```json
{
  "algorithm": "Ed25519",
  "publicKey": "<base64 raw 32-byte key>",
  "signature": "<base64 64-byte signature>"
}
```

Hub hashes the downloaded files on disk, so what it verifies is exactly what it later loads. For
local testing without a key, Settings → **Developer mode: allow unsigned local installs** permits a
first install of an unsigned build. It never permits replacing signed code.

## The plugin contract

```kotlin
interface HubExtension {
    fun onCreate(ctx: HubContext)
    @Composable fun Content()
    fun onPause() {}
    fun onResume() {}
    fun onDestroy() {}
}
```

- `onCreate` runs once on the main thread before the first composition. Restore state, start
  listeners there.
- `Content` fills Hub's window and is composed under Hub's Material 3 theme, so use
  `MaterialTheme.colorScheme` instead of hard-coded colours to stay dark-mode friendly.
- `onResume`/`onPause` mirror the host lifecycle; `onDestroy` is where sensors, coroutines and timers
  must be released.
- Exceptions thrown from these methods are caught by Hub and shown as an error screen. An exception
  thrown *during composition/drawing* still crashes the process, so validate data before you draw
  it. Two failed launches disable the extension automatically.

### `HubContext`

| Member | What it gives you |
| --- | --- |
| `context` | Application context, for system services. |
| `sensors` | `HubSensors` — rotation vector, accelerometer and friends, with cleanup. |
| `filesDir` | Persistent private storage for this extension. |
| `cacheDir` | Private cache Hub may clear at any time. |
| `approvedPermissions` | Exactly what the user approved at install. |
| `vibrate(ms)` | Haptic pulse, if approved. |
| `toast(text)` | Short message over the plugin. |
| `close()` | Return to Hub's home screen. |
| `isPermissionGranted(p)` | Whether the OS has granted an approved permission. |
| `requestPermission(p, onResult)` | Ask the OS, only for approved permissions. |
| `hasRoot` | True only with approved `root`, a device with root, and Hub's global switch on. |
| `execAsRoot(argv, timeoutMs)` | Run a command as root; quoted per argument, audited, never throws. |

## `manifest.json`

```json
{
  "id": "template",
  "name": "Template Extension",
  "version": "1.0.0",
  "icon": "🧩",
  "entryClass": "dev.hub.template.TemplateExtension",
  "permissions": ["vibrate"],
  "author": "Your Name",
  "description": "A starter extension: one class, one Compose screen, a toast, haptics and private storage.",
  "minHubVersion": "1.0.0"
}
```

Permission ids: `camera`, `location`, `microphone`, `vibrate`, `sensors`, `notifications`,
`wake_lock`, `root`. An unknown id fails validation at install, so a typo is reported instead of
silently ignored. `root` additionally requires the user to approve it **and** to turn on Hub's
off-by-default global root switch; without both, `hasRoot` is false and `execAsRoot` returns a
failure.

## Rules that keep a plugin loadable

1. **Hub SDK, Compose, Kotlin and coroutines are `compileOnly`.** Hub already has them in its
   process; packaging them creates duplicate classes and a plugin that will not load. Keep the
   dependency block as it is and only add `implementation` for libraries Hub does not ship.
2. **Never enable R8/minification.** Hub finds `entryClass` by name in the dex.
3. **Keep the pinned toolchain.** The Compose BOM and Kotlin version in
   `gradle/libs.versions.toml` must match Hub's (`gradle/libs.versions.toml` in the Hub repository).
   A plugin compiled against a much newer Compose can fail at runtime when Hub's older Compose is
   the one actually loaded.
4. **Declare every permission you use.** `HubContext` refuses anything not approved, and the install
   screen shows the list to the user before they accept.
5. **No `Activity`, `Service` or `BroadcastReceiver`.** A plugin's APK is never installed; only its
   dex is loaded. All UI is `Content()`.

## Building locally (optional)

```bash
./gradlew :plugin:assembleRelease
# plugin/build/outputs/apk/release/plugin-release-unsigned.apk
```

Requires JDK 17+ and the Android SDK with platform `android-37.0` and build-tools `36.0.0`. You do
not need to build locally: pushing a tag is enough, and that is the recommended path if you only
have a phone.

To try it before publishing, build the plugin, then create a GitHub Release by hand with
`plugin-release-unsigned.apk` renamed to `plugin.apk` plus `manifest.json` and an `extension.sig`
made by `scripts/sign-extension.sh`, and add that repository in Hub. Without a key at all, turn on
Settings → Developer mode in Hub and install the unsigned release as a first-time install.

## Troubleshooting

| Symptom in Hub | Cause |
| --- | --- |
| `entryClass … was not found in the plugin` | Class name or package in `manifest.json` does not match the Kotlin package, or the class is not public. |
| `entryClass … does not implement dev.hub.sdk.HubExtension` | The class does not implement the interface, or you packaged your own copy of the SDK instead of using `compileOnly`. |
| `… needs Hub X or newer` | `minHubVersion` is higher than the installed Hub. |
| `The manifest … has problems` | Missing required field, malformed version, or an unknown permission id. |
| `… is not signed` | The release has no `extension.sig`. Sign it with `scripts/sign-extension.sh`, or use Developer mode for a first local install. |
| `… failed its signature check` | The APK or manifest changed after signing, the signature was made for another version, or the wrong key signed it. Re-sign the exact files you upload. |
| `… is signed by a different publisher key` | The release uses a new key. Restore the original `ext-signing.pem`, or uninstall the extension so the new key can be approved as a first install. |
| Workflow stops at "manifest version" | The tag says one version and `manifest.json` says another. Bump `version`, commit, push a new tag. |
| Plugin opens then shows Hub's error screen | An exception in `onCreate`; the message includes the exception type. |
| Hub crashed and the plugin is disabled | Two failed launches; open its info sheet and re-enable, or uninstall it. |
