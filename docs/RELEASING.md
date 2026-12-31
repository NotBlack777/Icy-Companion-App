# Releasing Hub from a phone

Everything here can be done in Termux and a mobile browser. There is no PC step.

Hub's release APK is signed with **your own keystore**. Android refuses to install an update whose
signing key differs from the installed app's, so the key and its passwords are the one thing you
must never lose.

## 1. Create the keystore (once, ever)

In Termux:

```bash
pkg update
pkg install openjdk-21
keytool -genkeypair -v \
  -keystore ~/hub-release.jks \
  -alias hub \
  -keyalg RSA -keysize 4096 -validity 10000
```

`keytool` asks for a store password, then your name/organisation. With JDK 21's defaults it does
**not** ask for a separate key password: the key uses the store password. So `HUB_KEY_PASSWORD` must
be the same value as `HUB_KEYSTORE_PASSWORD` for this keystore. (If you create the key with an
explicitly different `-keypass`, then the two secrets differ; nothing else changes.)

This file is your app-signing identity. **If you lose it, you cannot update Hub for anyone who
already installed it**: they have to uninstall and reinstall, losing Hub's settings and extension
data. Back up `hub-release.jks` *and* the passwords somewhere you will still have them in five
years: a password manager, an encrypted archive in cloud storage, or both.

## 2. Base64 the keystore and copy it

```bash
base64 -w0 ~/hub-release.jks > ~/hub-release.b64
```

Copy the contents of `hub-release.b64` to the clipboard. Two phone-friendly ways:

- `pkg install termux-api`, install the Termux:API app, then `termux-clipboard-set < ~/hub-release.b64`
- or copy the file into a folder your file manager can read and open it in a text editor.

The output is one long line. Do not add line breaks; the workflow strips them anyway.

## 3. Add four repository secrets

GitHub mobile web → your repository → **Settings** → **Secrets and variables** → **Actions** →
**New repository secret**, four times:

| Name | Value |
| --- | --- |
| `HUB_KEYSTORE_BASE64` | the whole contents of `hub-release.b64` |
| `HUB_KEYSTORE_PASSWORD` | the store password you typed in `keytool` |
| `HUB_KEY_ALIAS` | `hub` (or whatever `-alias` you used) |
| `HUB_KEY_PASSWORD` | the same value as `HUB_KEYSTORE_PASSWORD` (JDK 21 uses the store password for the key; only different if you passed `-keypass`) |

They are write-only: GitHub never shows them again, and the workflow only reads them into
environment variables. Nothing prints them. If one is missing, the release job stops immediately
with a message naming it before starting the build.

## 4. Publish a release

The version name and code are derived from the tag, so the tag *is* the release:

- `v1.2.3` → `versionName = "1.2.3"`, `versionCode = 1*10000 + 2*100 + 3 = 10203`
- keep `minor` and `patch` below 100, otherwise the ordering breaks (that is the whole scheme)

From the GitHub mobile site: **Releases** → **Draft a new release** → **Choose a tag** → type
`v1.0.1` → **Create new tag on publish** → give it a title → **Publish release**.

Publishing the tag triggers `.github/workflows/build.yml`, whose `release` job:

1. checks the four secrets exist,
2. decodes the keystore into the runner's temp directory and sets `HUB_KEYSTORE_PATH`,
3. runs `:app:assembleRelease` with `HUB_VERSION_NAME` set to the tag,
4. verifies with `apksigner` that the APK really is signed, then
5. attaches `app-release.apk` to the release.

From a terminal instead of the web UI:

```bash
git tag v1.0.1
git push origin v1.0.1
```

Wait for the run to turn green, open the Release, and download `app-release.apk` on the phone. If
the run fails, the log names the step; missing-secret and signature failures are explicit.

## 5. One-time uninstall for old installs

Releases up to and including `v1.0.0` were signed with the debug key. That key is not the one in
`hub-release.jks`, so Android will report "App not installed" when you try to install this release
over it. Uninstall Hub once, then install the new `app-release.apk`. This happens exactly once;
every release after it can update in place.

Debug builds (`dev.hub.app.debug`) have a different application id and are unaffected.

## Version overrides

For a local build, or to re-cut a build without a new tag:

```bash
./gradlew :app:assembleRelease -PhubVersion=1.2.3 -PversionCode=10203
```

`-PversionCode` wins over the value derived from the version name. Untagged local builds report
`0.0.0` and version code `1` instead of pretending to be a release. A release build without the
four environment variables is unsigned (and in CI, `assembleRelease` fails on purpose).

## 6. Pin the release certificate (optional, recommended)

Android will only install an update whose signing certificate matches the installed app. The
workflow always prints the certificate SHA-256 in the "Verify the release APK" step and in the
release notes. To make the workflow **fail** if a release was ever signed with another key, add a
repository variable (Settings → Secrets and variables → Actions → **Variables** → New variable):

| Name | Value |
| --- | --- |
| `HUB_CERT_SHA256` | `6267de69eb3ddc6fe59503388681cffcb842c40c065532b83ce2d79b35be2475` |

That value is the certificate of `v1.0.1`, `v1.1.0` and `v1.2.0`. Without the variable every
release still checks that the APK is signed, zip-aligned and carries the tag's version.

## 7. What the workflow refuses to publish

The `Verify the release APK` step fails the run, before anything is attached, when:

- `app-release-unsigned.apk` exists (signing was not applied),
- `apksigner verify` does not report a valid signature,
- `zipalign -c` says the archive is not aligned,
- `versionName` does not match the tag (`v1.2.3` → `1.2.3`),
- `versionCode` does not match the tag (1.2.3 → 10203),
- the signing certificate differs from `HUB_CERT_SHA256` (when it is set),
- the APK is smaller than 1 MB (a truncated file).

It also writes `app-release.apk.sha256`, which is published next to the APK, and puts the size,
SHA-256 and certificate fingerprint in the release notes.

## 8. "App not installed as package appears to be invalid"

That message comes from Android, not from Hub, and it has two usual causes:

1. **The file on the phone is not the file that was published.** Compare the size and SHA-256 in
   the release notes with the downloaded file (a file manager that shows a checksum, or
   `sha256sum` in Termux). A truncated download fails exactly this way. Download again on Wi-Fi.
2. **The installed Hub was signed with another key.** Releases up to `v1.0.0` used the debug key,
   and any chat-built or debug APK has a different key too. Uninstall Hub once, then install the
   new `app-release.apk`. Hub's own updater now checks the downloaded file's SHA-256 and signing
   certificate against the installed app *before* offering Install, so it reports this instead of
   handing Android a file it will reject.

Hub never installs silently: the last step is always Android's own installer screen.


## Extension releases (shared workflow)

The eight Store extensions live in their own repositories (`hub-calculator`, `hub-unit-converter`,
`hub-notes`, `hub-stopwatch`, `hub-qr`, `hub-flashlight`, `hub-soundmeter`, `hub-level`). Their
release workflow is a short caller for the shared pipeline in this repository:

```yaml
jobs:
  release:
    uses: NotBlack777/Icy-Companion-App/.github/workflows/extension-release.yml@v1.6.0
    with:
      extension: calculator
      hub_ref: v1.6.0
    secrets: inherit
```

`EXT_SIGNING_KEY` is a repository secret in each extension repository. The shared workflow:
checks out `extensions/<name>` from this repository at `hub_ref`, checks that the tag matches
`manifest.json`, builds `:plugin:assembleRelease`, signs the APK and publishes `plugin.apk`,
`manifest.json` and `extension.sig`.

To release an extension: bump `version` in its `manifest.json` inside this repository, push a new
Hub tag (for example `v1.6.1`), then update `hub_ref` (and the workflow `@ref` if you want the
latest pipeline) in the extension repository and push a matching tag there (for example `v1.0.1`).
CI's **Check Store releases and signatures** job verifies every Store entry against the latest
published release, so a broken or unsigned release fails the build.

Key safety and recovery steps: `docs/KEYS.md`. Phone test steps: `docs/RELEASE_CHECKLIST.md`.
