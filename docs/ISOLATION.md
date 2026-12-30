# Running plugins in an isolated process (design)

Design document for Master prompt 1, Phase 3. **No code until the owner approves one option.**
Branch: `feature/plugin-isolation`, date: 2026-12-30.

## 1. The problem today

- Every extension is loaded into Hub's own process with a `DexClassLoader` whose parent is Hub's
  class loader (`plugin/PluginRuntime.kt`). The plugin's `Content()` composable is drawn inside
  Hub's window (`ui/ExtensionHostScreen.kt`).
- The plugin runs with Hub's UID and all of Hub's Android permissions. It can read Hub's private
  files (including the encrypted token file and DataStore), call `su` through Hub's root
  approval, touch Hub's Compose tree and crash the whole app with a native crash or OOM.
- The install-screen warning already says this in plain words. Signature checks, key pinning,
  permission grants, revokes and root policy are enforced in Hub's process, but the plugin can
  bypass all of them once loaded because nothing at the operating-system level separates it from
  Hub.

The goal is to move untrusted plugin code out of Hub's main process so a plugin cannot read Hub's
memory, cannot keep Hub's process alive, and a crash or memory blow-up kills only the plugin.

## 2. What "isolated" must cover

1. **UI** — the plugin still draws its Compose `Content()` fullscreen, inside Hub's window flow,
   with the active theme and the existing close button and lifecycle.
2. **HubContext over IPC** — every `HubContext` call (`sensors`, `vibrate`, `toast`, `close`,
   `isPermissionGranted`, `requestPermission`, `hasRoot`, `execAsRoot`, `execAsRootAsync`,
   `approvedPermissions`, `filesDir`, `cacheDir`) must keep working across the process boundary.
3. **minSdk 26** — Hub supports Android 8.0 (API 26) and above. The design must not need a newer
   API level; it should note where API 26–37 background and process rules bite.
4. **Effect on existing plugins** — published plugins use `hub-sdk` API level 1 (`HubExtension`,
   `HubContext`, `HubSensors`). Existing APKs must keep loading and behaving the same without a
   rebuild, where possible. Signature pinning, permission logic and root policy stay in Hub's
   main process and are never moved into the plugin process.

## 3. Important fact: a separate process is not a separate sandbox

Android gives every app one UID and one set of permissions. A component declared with
`android:process=":plugin"` runs in a **new process with the same UID**:

| Property | Same UID, `:plugin` process | Separate package (own UID) |
| --- | --- | --- |
| Own memory space, crashes/OOM contained | Yes | Yes |
| Can kill/restart just the plugin | Yes | Yes |
| Read Hub's private files (token, settings, DataStore) | **Yes** (same UID) | No |
| Use Hub's Android permissions (camera, mic, location) | **Yes** | No (own grants needed) |
| Run `su` that Hub was allowed to use | **Yes** (su grants by UID) | No (own `su` request to the superuser app) |
| Draw an Activity window | Yes | Yes |
| Need a second APK / install step | No | Yes |

So "process" alone stops crashes, leaks and memory snooping of Hub's live heap, but it does **not**
stop a malicious plugin from reading Hub's token file or borrowing Hub's permissions. The options
below are honest about that difference. Any UI text that calls a same-UID process "sandboxed"
would be wrong.

## 4. Options

### Option 0 — keep in-process, keep the warning (do nothing)

- **What:** current behaviour.
- **Cost:** none now. Risk stays: one plugin crash, OOM or native fault can take Hub down; a
  malicious plugin has full access to Hub's token, files, permissions and root.
- **Verdict:** status quo only. Fine as a fallback while a better option is built.

### Option A — one process per plugin, same app UID (`android:process=":plugin"`)

- **What:** Hub declares a second process in its manifest. The plugin's `HubExtension.Content()`
  runs inside an Activity that lives in that process. Hub's main process stays the decision maker:
  it checks signatures, permissions and root and talks to the plugin process over Binder.
- **UI:** a pre-declared host Activity (e.g. `PluginHostActivity` with
  `android:process=":plugin"`) is started by Hub with the extension id. The plugin process loads
  Hub's own APK on a parent class loader and the plugin APK with `DexClassLoader`, creates the
  `HubExtension`, and composes `Content()` inside that Activity's Compose content. Theme colors,
  dark flag and shapes arrive with the launch intent (they are plain values). The plugin window
  applies the extension's refresh-rate override. Close sends `finish()` and returns the result;
  Back goes through the same "keep in cache?" flow as today. A fullscreen Activity in a second
  process costs one extra window transition (~100–250 ms cold).
- **HubContext over IPC:** Hub exposes a bound `Service` in its main process. The plugin process
  gets a Binder proxy that implements the same `HubContext` interface, so `hub-sdk` does not
  change. One-way calls where possible; callbacks (`requestPermission`, `execAsRootAsync`)
  carry a Binder callback and are delivered on the plugin process's main thread, exactly as
  today. `approvedPermissions` is a snapshot pushed from Hub; a revoke sends a push message and
  Hub also re-checks every call in its own process. Sensor streams: Hub's sensor service stays in
  the main process, enforces approval/revoke per event and streams `FloatArray` samples over
  Binder (or a small shared-memory ring buffer if Binder traffic is high). Root commands always
  execute in Hub's process through `RootManager`, so `RootCommandPolicy` and `RootAuditLog` do
  not move.
- **Files:** the plugin process gets the same `<filesDir>/extensions/<id>/` and cache paths
  (same UID). They are passed to the plugin as `File` values, so plugins that only use
  `ctx.filesDir`/`ctx.cacheDir` need no change.
- **Crash handling:** Hub registers a `DeathRecipient` on the plugin binder. If the plugin process
  dies (native crash, OOM, `kill`), Hub sees it at once, keeps its own UI alive, shows the
  existing crash screen and records one crash strike (the existing session marker still covers
  process restart). This removes the "hub and plugin die together" failure.
- **Caching:** today a cached extension is a paused object in Hub's memory. In a separate process
  it becomes a warm plugin process that stays bound to Hub, paused and sensor-free. Each warm
  process costs roughly 20–40 MB of memory (its own Compose/Kotlin runtime copy, because classes
  cannot be shared across processes). The existing cache limit therefore needs to count a fixed
  per-process estimate plus the plugin's heap. Android 12+ limits "phantom" background
  processes; Hub must keep the service bound and must treat a killed warm process as a cold
  start, not a crash.
- **minSdk 26 notes:** explicit `bindService` and AIDL/Binder work from API 1. API 26 blocks
  background services from starting in the background — fine, Hub binds while visible or while a
  cached extension is kept. API 31+ needs explicit `android:exported` flags and immutable
  `PendingIntent`s if any are added. API 34+ needs a foreground-service type only if a plugin
  should keep running while Hub is in the background; the design keeps plugins paused in the
  background, so no foreground service is required. We must not use `QUERY_ALL_PACKAGES` for
  package checks.
- **Effect on existing plugins:** `hub-sdk` public API stays the same, so API level 1 plugins keep
  loading without a rebuild. `onCreate` still runs on a main thread (now the plugin process's
  main thread). `HubExtension.Content()` is still Compose and still sees `MaterialTheme` from the
  host theme values. Things that change: plugins that read Hub's static singletons or other
  in-process state see none (they were never part of the SDK); plugins that expect Hub's shared
  memory caches get a cold process instead; a plugin that used `ctx.context` to reach Hub's
  package services still can because the UID and package are the same; and a plugin that calls
  `su` directly without `ctx.execAsRoot` still runs as Hub's UID (same as today).
- **Cost:** medium (estimated 1–2 weeks). New manifest Activity and Service, a Binder interface
  for every `HubContext` member, a second class-loading path, cache accounting, process-death
  handling, and a lot of new tests (IPC permissions, revoke, root cancel, sensor pause/revoke,
  crash strikes). No new dependency if we use plain AIDL/Binder.
- **Security gained:** crash/OOM containment, memory isolation, ability to kill a plugin, no
  accidental access to Hub's heap. **Security not gained:** file, token, permission and direct
  `su` access stay at Hub's UID.

### Option B — each plugin as its own Android package with its own UID (real sandbox)

- **What:** the extension APK becomes an installable Android app (a thin wrapper package
  generated by the template, signed by the author, with a bound `Service` as entry point).
  Hub binds to it, verifies the package signature and pinned key with the existing
  `ExtensionSignature`/`PublisherKeys` code, and calls it with custom Binder calls. The plugin
  has its own UID and its own permission set.
- **UI:** the plugin package cannot reuse Hub's Activity. Two sub-options:
  1. **Plugin Activity in the plugin package** (cheapest): Hub starts it with `startActivityForResult`
     and passes theme values; it draws Compose in its own window. Lifecycle, close and the
     "keep in cache?" flow go through activity results. The close button must be drawn by the
     plugin process (or an overlay is not possible without `SYSTEM_ALERT_WINDOW`), so the template
     provides it.
  2. **Surface rendering** (expensive): the plugin renders into a `Surface` that Hub presents.
     Not practical with Compose without rewriting how the plugin's content is hosted.
- **HubContext over IPC:** same Binder service design as Option A. Android enforces that the
  plugin cannot read Hub's files or borrow Hub's permissions. Every capability is a Hub call that
  Hub approves and audits. Root: Hub runs the command in Hub's process; the plugin never holds
  `su` for Hub's UID. Its own `su` attempt would prompt the superuser app for a new, separate
  UID (outside Hub's control), which the docs and install screen must state.
- **minSdk 26 notes:** binding to another package's service works on API 26+ with an explicit
  component. Package visibility on Android 11+ needs a `<queries>` entry or a known component
  (Hub creates and launches it, so the component is explicit). Installing a second APK needs
  Android's own installer and "unknown apps" permission; the in-app updater already handles a
  similar flow for Hub itself. `REQUEST_INSTALL_PACKAGES` is already in Hub's manifest. The
  plugin package needs its own notification/permission prompts for camera/mic/location — Hub
  cannot grant those for it; Hub's permission page would become a guide to the plugin's own
  prompts instead of granting for it.
- **Effect on existing plugins:** breaks the current single-APK model. Each extension needs a
  new release with a generated wrapper manifest and a Service entry point; the template changes;
  `hub-sdk` API can stay source-compatible, but the plugin must be built as a library plus
  wrapper. Existing published extension APKs cannot be installed this way until rebuilt. The
  store, signature assets, update and share-link flows all need to know about the wrapper. The
  "Hub never needs a second install" property is lost.
- **Cost:** large (estimated 3–5 weeks plus ecosystem work: template, docs, sample rebuilds,
  install/update/rollback, storage page, permission UI). Highest security value.
- **Security gained:** true OS sandbox — separate UID, separate data directory, no access to
  Hub's token or files, no use of Hub's permissions, separate root approval.

### Option C — `android:isolatedProcess="true"` service

- **What:** put plugin code in a Service with `android:isolatedProcess="true"`. Android gives it a
  fresh UID with no permissions and no access to app data, and it can only talk over Binder.
- **Problem:** isolated processes cannot have Activities or create normal windows, cannot access
  most system services, and cannot load arbitrary UI. There is no supported way to show Compose
  content from an isolated process. It could only run headless work (hashing, math), not a plugin
  UI.
- **Cost:** very high for the UI part; not viable for Hub's plugin model. Could later be a place
  to run pure helper code, but not a replacement for the plugin host.

### Option D — WebView / JavaScript sandbox

- **What:** replace native Kotlin plugins with HTML/JS running inside a WebView or a JS engine,
  with a narrow bridge to Hub.
- **Problem:** throws away the native Kotlin/Compose plugin model, `hub-sdk` API level 1, all
  existing extensions, bundled samples and templates. Also a WebView is not a strong security
  boundary unless the bridge is very small and carefully audited.
- **Cost:** very high (complete plugin platform rewrite). Not recommended unless the product
  changes direction.

## 5. Comparison

| | Option 0 (today) | Option A (`:plugin` process) | Option B (separate package) | Option C (isolatedProcess) | Option D (WebView) |
| --- | --- | --- | --- | --- | --- |
| Crash/OOM containment | No | Yes | Yes | Yes | Yes |
| Blocks reading Hub's token/files | No | **No** (same UID) | Yes | Yes | Yes |
| Stops borrowing Hub's permissions | No | **No** (same UID) | Yes | Yes | Yes |
| Root stays in Hub's process | Only by convention | Yes (policy unchanged) | Yes | Yes | Yes |
| Plugin UI (Compose) | In Hub's window | Own Activity, second process | Own Activity in plugin package | Not possible | WebView |
| Existing plugins work without rebuild | Yes | Yes (SDK API kept) | No (need wrapper APK) | No | No |
| Extra install step for user | No | No | Yes (per plugin) | No | No |
| Extra memory per warm plugin | Small (object in Hub) | 20–40 MB per process | 20–40 MB per process | Low (no UI) | WebView process |
| Effort | None | Medium | Large | Very high (no UI) | Very high |
| Real security boundary | No | No | **Yes** | Yes (no UI) | Medium |

## 6. Recommendation

1. **Do not claim isolation yet.** Keep the current in-process warning text until a process
   option ships.
2. **Option A next, for crash and memory isolation, with honest wording.** It keeps every
   existing plugin working, keeps the UI and lifecycle model, and removes the "one plugin can
   kill Hub" risk. Plain words for the UI: "runs in its own process; it still shares Hub's
   permissions and storage." The install warning keeps saying plugins are not fully sandboxed.
3. **Plan Option B as the real sandbox.** Before starting B, decide whether the product is
   willing to make each extension a separate installed package and update the template, store
   and docs. That is an owner decision; Option A does not block it because the IPC interface
   designed for A is the same one B needs.
4. **Reject Option C and Option D** for Hub's plugin model (C cannot draw UI; D breaks every
   existing plugin).

## 7. HubContext over IPC — member-by-member plan (for Option A and B)

| `HubContext` member | Across processes | Notes |
| --- | --- | --- |
| `context` | App context of the process the plugin runs in | Same API. In Option A it is Hub's package context; in B the plugin's own. |
| `sensors` | Calls `HubSensors` over Binder; Hub process owns `SensorManager` | Enforce `SENSORS` approval, pause/resume and revoke per event in Hub. Batch samples; drop when the plugin is paused. |
| `filesDir`, `cacheDir` | Paths from Hub in A; plugin's own dirs in B | `File` values only; Hub still clears on uninstall/cache clear. |
| `approvedPermissions` | Snapshot pushed on open and on every change | Revoke must reach the plugin process at once; Hub re-checks every call anyway. |
| `vibrate` | One-way Binder call | Hub checks approval and the active flag before vibrating. |
| `toast` | One-way call; Hub posts on its main thread | Hub truncates and checks active as today. |
| `close` | One-way call; Hub runs the normal leave flow | Plugin process finishes its Activity after Hub confirms. |
| `isPermissionGranted` | Binder call to Hub | Hub checks approval and Android's current grant. |
| `requestPermission` | Binder call with a callback binder | Hub shows the OS dialog, answers once on the plugin main thread. Pending answers survive Hub reinstantiation as in `PermissionBridge`. |
| `hasRoot` | Binder call to Hub | Hub evaluates approval + `Allow root` + root state; never cached in the plugin process. |
| `execAsRoot` / `execAsRootAsync` | Binder call to Hub's `RootManager` | Hub runs policy and audit; result returns via callback on the plugin main thread; cancellation on session dispose. |

Other cross-process messages: theme values and extension metadata at launch; pause/resume/stop
lifecycle; sensor stream control; policy updates (permission revoke, root off, panic switch,
uninstall, update); close request. All payloads are plain data (no `Intent` extras with
`Parcelable` objects from plugin code, no reflection from the plugin process into Hub).

All security decisions — signature verification, key pinning, permission approval, revoke, safe
mode, root policy and audit — stay in Hub's main process. The plugin process only asks; it never
decides.

## 8. Rollout and verification plan (when approved)

1. Build the Binder service and proxy behind a setting (off by default) so both engines exist.
2. Add parity tests: same permission/revoke/root outcomes through the proxy as in-process; sensor
   pause/revoke; crash strike counting when the plugin process is killed; cache eviction kills a
   warm process; update/uninstall closes it.
3. Manually verify on a device: open, home, rotate, lock screen, background/foreground, kill the
   plugin process with the system, large plugin, sensor plugin, root plugin, panic switch.
4. For Option B: rebuild the two bundled samples and the template as wrapper packages and prove
   signature pinning and update/rollback still work before changing the store entries.
5. Update `docs/SDK.md` (how a plugin is hosted), the install warning, and this document with the
   measured startup and memory costs.

## 9. Open questions for the owner

- Is the extra 20–40 MB per warm cached plugin acceptable, or should the cache keep fewer
  processes (or only one)?
- For the real sandbox (Option B): is it acceptable that each extension becomes its own installed
  app and that users may see an install prompt per extension (and per extension update)?
- Should the plugin close button stay Hub-drawn (Option A) or be drawn by the plugin (needed for
  Option B's separate Activity)?
