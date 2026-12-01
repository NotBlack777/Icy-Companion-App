# Hub

A native Android host for installable extensions. Extensions are real Kotlin/Compose APKs published
as GitHub Releases; Hub downloads them, validates them, stores them in app-private storage and loads
the plugin APK with a `DexClassLoader`. **There is no WebView and no scripting layer anywhere in
the app** — an extension is compiled native code running in Hub's process.

```
┌──────────────────────────────────────────────┐
│ Hub (dev.hub.app)                            │
│                                              │
│  Home / Store / Settings  ── Compose UI      │
│  ExtensionInstaller  ── GitHub Releases      │
│  PluginRuntime  ── DexClassLoader            │
│        │                                     │
│        └── /data/data/dev.hub.app/extensions │
│              └── <id>/plugin.apk + manifest   │
└──────────────────────────────────────────────┘
```

- `hub-sdk/` — the plugin ABI (`HubExtension`, `HubContext`, `HubPermission`). Published to plugins as
  `compileOnly`, compiled *into* Hub so those classes resolve from Hub's class loader at runtime.
- `app/` — the host: installer, registry, store, settings, root bridge and all UI.
- `extensions/compass`, `extensions/game2048` — two complete sample plugins, built by their own
  modules and packed into Hub's assets, so every fresh install exercises the real install path.
- `template-extension/` — a standalone forkable Gradle project with a release workflow. Copy that
  folder to a new repository to publish your own extension.
- `store/store.json` — the curated list the Store tab reads; edit it and push, no app update needed.

## Install Hub

Hub is built by GitHub Actions, so no build is needed on your machine.

1. Open the repository's **Actions** tab → **Build Hub** → newest successful run.
2. Download the **`hub-debug-apk`** artifact, unzip it and install `app-debug.apk` on Android 8.0+
   (you will have to allow installs from that app, e.g. your browser or file manager).
3. Alternatively, push a tag such as `v1.0.0`; the release job attaches `app-release.apk` to the
   GitHub Release, which you can download straight from the phone.

On first launch Hub installs the bundled **Compass** and **2048** extensions through the same
pipeline as a remote download, so the home grid is never empty.

## Using Hub

- **Home** — a grid of installed extensions with search and filter chips (All / Cached / Updates /
  Disabled, each showing its count). Tap to open; long-press or the three-dot
  button on the card for Update / Info / Uninstall plus the cache controls. A cached extension
  carries a small CACHED badge. An update compares the installed version against the newest GitHub
  release and only appears when the release is newer.
- **Add extension** — paste a repository URL (`https://github.com/owner/repo` or `owner/repo`). Hub
  reads the latest release, downloads its `manifest.json` and `.apk`, validates both, and shows the
  name, author, version, requested permissions and the native-code warning before anything is
  written to disk.
- **Store** — a list of extensions from a JSON file you curate yourself. Each entry has a name, a
  repository and an optional description; installing one goes through the normal Add flow.
- **Auto-update** — when Hub starts it checks every extension that came from a repository, at most
  once every six hours, and installs newer versions itself — as long as the new manifest asks for
  no permission the extension does not already have. An update that widens access keeps its UPDATE
  badge and opens the normal preview screen first. Safe mode and the Settings switch turn this off.
- **Cache** — every extension starts closed. When you leave one (back, gesture, Home or its close
  button) Hub asks whether to keep it in cache, unless you saved an answer for that extension.
  A cached extension stays loaded but **paused**: its `onPause` ran, its sensor listeners are
  unregistered and its composition is gone, so it uses no CPU until you open it again (which is
  instant and keeps its state). The cache lives in memory only: if Android kills Hub, everything
  starts closed on the next launch and nothing is reported as a crash. Picture sizes are the heap
  growth measured around the load (with a 128 KB floor for the class loader), so a small plugin
  reads as a few hundred KB instead of a fixed guess.
- **Settings** — a short list of categories (Appearance, Display, Cache, Network and storage,
  Extensions and security, About), each opening its own page with a back arrow. The search box at
  the top finds a single setting and jumps to it. Appearance holds theme (system/light/dark),
  palette and ambient background; Display holds the refresh rate (Auto / 60 / 90 / 120 / Max, only
  the rates the screen reports, Max by default) and the optional FPS counter; Cache holds the
  memory-allocation control (slider, 16 MB arrows, tap-to-type value or Auto from the device's free
  RAM), the cached list with a per-extension Ask/Always/Never choice, and Clear all. Network and
  storage has the store URL, optional GitHub token, storage used and clear cache; Extensions and
  security has auto-update, safe mode, the per-device root switch with its audit log, developer
  mode and the installed list with uninstall; About has the Hub/SDK versions.

Everything except installing, updating and loading the Store works offline: the registry lives in
local storage, and installed extensions open without a network.

## How an extension is loaded

`PluginRuntime` creates a `DexClassLoader` whose **parent is Hub's own class loader**, pointing at
the stored APK:

```kotlin
DexClassLoader(apkPath, optimizedDir, null, HubExtension::class.java.classLoader)
```

Handing over the APK (rather than an extracted `classes.dex`) means multi-dex plugins load too:
the runtime reads every `classes*.dex` in the archive, and the entry class does not have to live in
the first one.

Because of that parent, the plugin's references to `dev.hub.sdk.*`, Compose, Kotlin and coroutines
resolve to the single copy already in Hub's process. Consequences, all of which are enforced or
documented:

- A plugin compiles against Hub's dependency versions and ships **no** copy of them. Its APK only
  needs to contain its own classes.
- `hub-sdk`, Compose, Kotlin and coroutines must be `compileOnly` in the plugin's build file, or the
  plugin will fail with duplicate-class errors.
- Hub and its plugins must use the same Compose compiler output expectations, which is why the
  template pins the same Compose BOM Hub uses.
- R8 runs on Hub's release build, with every symbol a plugin can link against (`dev.hub.sdk`,
  Compose, Kotlin, coroutines and serialization) kept by name in `proguard-rules.pro`, because
  renaming or removing them would break plugins. Plugin builds must keep shrinking off for the same
  reason (`entryClass` is found by name).
- Only `classes*.dex` matters from a plugin APK; its manifest, resources and native libraries are
  never used, so a plugin cannot declare Android components of its own.
- Plugin files are written to app-private storage and made **read-only before loading** (owner read
  only, mode 0444), which is what Android 14+ requires for dynamically loaded code.

The validated APK is copied to `/data/data/dev.hub.app/extensions/<id>/plugin.apk` together with its
`manifest.json`. The APK itself is never installed by Android and needs no Android signing key, but
each release must ship a detached Ed25519 signature `extension.sig` over the APK, the manifest, the
id and the version.

Hub verifies that signature on the staged file before anything enters the install directory and
before `DexClassLoader` opens it. The publisher key is pinned on first install (trust on first use,
with the SHA-256 fingerprint shown on the preview screen) and every later update must be signed by
the same key: a changed key, a bad signature or a missing file is refused, and auto-update reports
such a release as needing review instead of applying it. Settings → **Developer mode: allow unsigned
local installs** (off by default) exists for sideloading a local build; it never lets an unsigned
file replace an installed, signed extension.

## Writing an extension

Start from `template-extension/` — copy it to a new repository, then:

1. Set the `hubSdk` coordinate in `gradle.properties` and the package/`applicationId` in
   `plugin/build.gradle.kts`.
2. Implement `HubExtension`:

```kotlin
class MyExtension : HubExtension {
    private lateinit var ctx: HubContext

    override fun onCreate(ctx: HubContext) {
        this.ctx = ctx
    }

    @Composable
    override fun Content() {
        // Plain Compose. Fill the window; Hub provides the theme.
    }

    override fun onPause() {
        // Stop timers and background work. Hub has already unregistered your sensor
        // streams; they are armed again before onResume.
    }

    override fun onResume() {
        // Start the work paused in onPause. Also called when a cached extension reopens.
    }

    override fun onDestroy() {
        // Release everything else: files, listeners, native handles.
    }
}
```

Hub closes an extension with `onPause` followed by `onDestroy`, so anything released in
`onDestroy` must also be safe to release twice.

3. Describe it in `manifest.json`, bump `version`, commit, and push a tag `v1.0.1`. The bundled
   workflow builds `plugin.apk` and attaches it plus `manifest.json` to the release — that is
   exactly what Hub downloads.

### `manifest.json`

| Field | Required | Meaning |
| --- | --- | --- |
| `id` | yes | Stable unique id, e.g. `compass`. Lowercase letters, digits, `.`, `_`, `-`. Never change it, or Hub treats the plugin as a different extension. |
| `name` | yes | Shown on the tile and install screen. |
| `version` | yes | Dotted numeric version, e.g. `1.2.0`. Drives update checks. |
| `icon` | no | A single emoji (or short text) used as the tile glyph. |
| `entryClass` | yes | Fully qualified class with a no-arg constructor implementing `HubExtension`. |
| `permissions` | no | Array of permission ids from the table below. |
| `author` | no | Shown on the install screen. |
| `description` | no | One or two sentences shown on the install screen. |
| `minHubVersion` | no | Lowest Hub version the plugin supports, e.g. `1.0.0`. |

Validation is strict: unknown permission ids, a malformed version, a missing `entryClass`, an `.apk`
whose dex does not contain that class, or a `minHubVersion` newer than Hub all abort the install with
a specific message instead of registering a broken extension.

### Permissions

Hub's own manifest declares the Android permissions; an extension can only use what it declares and
the user approves at install time, exposed through `HubContext.approvedPermissions`. Runtime requests
go through `HubContext.requestPermission`, which refuses anything not approved.

These checks gate the SDK calls below; they are not a sandbox. A native plugin runs inside Hub's own
process, so it also has Hub's Android permissions and can read Hub's private data whether or not a
given permission was approved. Only install extensions whose code you trust.

| id | Grants |
| --- | --- |
| `camera` | Camera access. |
| `location` | Fine and coarse location. |
| `microphone` | Audio recording. |
| `vibrate` | Vibration motor (no Android permission needed). |
| `sensors` | Motion/orientation sensors via `HubContext.sensors`. |
| `notifications` | Post notifications on Android 13+. |
| `wake_lock` | Keep the screen awake. |
| `root` | Superuser commands, subject to the extra rules below. |

## Root

Root is **opt-in three times**, and off by default at every level:

1. The extension declares `"permissions": ["root"]`. Its install screen shows a dedicated warning
   that the extension will be able to read and change anything on the device. The user can refuse
   and still install.
2. Hub's **Settings → Allow extensions to use root** switch is off by default. While it is off,
   `HubContext.hasRoot` is `false` and every `execAsRoot` call fails immediately, even for an
   approved extension.
3. Safe mode disables root entirely.

Only when all of that holds does `execAsRoot` run anything. `RootManager`:

- probes availability with `su -c id`, not by assuming `su` exists;
- serialises commands behind a mutex, with a timeout, so a hung `su` prompt cannot wedge Hub;
- takes argv (`List<String>`) and shell-quotes every element, so plugins cannot smuggle shell syntax
  into a command string;
- records the extension id, the command, the exit code and a timestamp in an audit log ring buffer
  (last 100 entries) shown in Settings → Root audit log, which the user can clear;
- never throws; failures come back as `RootResult`.

Example:

```kotlin
if (ctx.hasRoot) {
    val result = ctx.execAsRoot(listOf("cat", "/sys/class/thermal/thermal_zone0/temp"))
    ctx.toast(result.stdout.trim())
}
```

## Crash isolation — what is and is not guaranteed

Android/Kotlin cannot catch an exception thrown from inside a composition: the Compose compiler
rejects `try`/`catch` around composable calls, and a crash during measure/draw kills the process.
Hub therefore isolates what it can and is honest about the rest:

- Exceptions from the plugin's `onCreate`, `onResume`/`onPause`, `onDestroy` and a failed class load
  are caught and shown as an error screen with **Uninstall**, so a broken plugin never takes Hub down
  on those paths.
- Hub writes a session marker before composing a plugin's UI and clears it when the plugin closes
  normally. If Hub starts again with a marker still present, the previous launch did not finish
  cleanly; that counts as a strike. After **two** strikes the extension is auto-disabled and shows a
  blocked screen until the user re-enables it or uninstalls it.
- A crash while Compose is drawing the plugin's content still crashes the process, exactly as it
  would in a normal app. The strike counter is what stops it from crashing forever, and **Safe mode**
  (Settings) stops all plugins from loading at all.

## Building Hub yourself

Prerequisites: JDK 17+ (CI uses 21), Android SDK with platform `android-37.0` and build-tools
`36.0.0`.

```bash
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Building `:app` automatically builds the sample plugins and packs them into `assets/bundled/`.
The release build is signed with the keystore in `HUB_KEYSTORE_PATH` plus `HUB_KEYSTORE_PASSWORD`,
`HUB_KEY_ALIAS` and `HUB_KEY_PASSWORD`, and the version comes from the `v*` tag (or
`-PhubVersion`/`-PversionCode`). Without those variables a local release build is unsigned; in CI
it fails. Setup, secrets and the keystore backup warning are in `docs/RELEASING.md`.

Toolchain is pinned in `gradle/libs.versions.toml`: AGP 8.13.2, Gradle 8.14.3, Kotlin 2.4.21,
Compose BOM 2026.03.00, `compileSdk`/`targetSdk` 37, `minSdk` 26. `compileSdkMinor = 0` matches the
`android-37.0` platform package installed by CI. AGP 9 and newer Compose/Material versions require
each other, so do not bump one alone.

### CI

`.github/workflows/build.yml`:

- on every push to `main`/`master` and every pull request: installs the SDK, runs
  `:app:assembleDebug`, and uploads `hub-debug-apk` (30-day retention);
- on a `v*` tag: also builds `:app:assembleRelease`, signed with the release keystore from the
  repository secrets, and attaches `app-release.apk` to the release. Version name and code come
  from the tag.

## Store

`store/store.json` is fetched from the URL in Settings (default: this repository's `main` branch).
Edit and push it — the app picks it up the next time the Store tab refreshes:

```json
{
  "title": "Hub Store",
  "extensions": [
    { "name": "Compass", "repo": "NotBlack777/Icy-Companion-App", "description": "Optional blurb." }
  ]
}
```

See `store/README.md` for the schema.

## Limitations

- Extensions are native code with no sandbox beyond the app's own process and permissions, so the
  per-permission approvals only control the `HubContext` calls above; they do not stop plugin code
  from using Hub's own privileges or reading Hub's private data. That is the design, and why install
  shows a warning; only install extensions whose source you trust.
- Extensions are not installed apps: they have no launcher icon and no background services. The
  supported API is `HubContext` (its `filesDir`/`cacheDir`, `approvedPermissions`, sensors, toasts
  and root); plugin code still runs in Hub's own process, so as the point above says, the
  permission checks govern those calls and are not a sandbox.
- Hub targets API 37 but has been verified by compilation only; see the build log for the last
  successful `assembleDebug`/`assembleRelease`.
- `assembleRelease` runs R8 and resource shrinking with every symbol a plugin can link against kept
  by name (`proguard-rules.pro`), plus a small baseline profile for Hub's own start-up. Expect the
  release APK to be roughly half the debug APK and to start and scroll noticeably faster; the debug
  APK is unminified and includes Compose tooling, so it is only for development.
