# QR Scanner & Generator — Hub extension

A Hub extension built from `template-extension`. It scans QR codes with the camera and generates a
QR code from text. It works fully offline, follows the active Hub theme, and asks only for the
`camera` permission (needed for scanning and for no other reason).

- `manifest.json` — id `qr`, version `1.0.0`, entry class
  `dev.hub.extensions.qr.QrExtension`, `permissions: ["camera"]`.
- `plugin/` — the Android plugin module. `QrEngine.kt` holds the encode/validate helpers and
  `QrExtension.kt` holds the Compose screen, Camera2 preview and ZXing decode/generate code.
- `plugin/src/test/` — JVM unit tests for the engine.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the same build, sign
  and release pipeline as the template.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-qr` under `NotBlack777`.
2. Copy this whole folder into that repository (keep `.github/`, `gradle/`, `gradlew`, `scripts/`,
   `manifest.json`, `plugin/`).
3. Make an Ed25519 signing key once, in Termux:

   ```bash
   pkg install openssl
   openssl genpkey -algorithm ED25519 -out ext-signing.pem
   base64 -w0 ext-signing.pem | termux-clipboard-set
   ```

   Back up `ext-signing.pem`. Add the copied text as the repository secret
   **`EXT_SIGNING_KEY`** (Settings → Secrets and variables → Actions).
4. Push the code and tag the release:

   ```bash
   git tag v1.0.0
   git push origin main
   git push origin v1.0.0
   ```

   GitHub Actions builds `plugin.apk`, signs it into `extension.sig` and attaches `plugin.apk`,
   `manifest.json` and `extension.sig` to the `v1.0.0` release.
5. After the release exists, add the repository to `store/store.json` in the Hub repo:

   ```json
   {
     "name": "QR Scanner & Generator",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-qr",
     "icon": "📷",
     "description": "Scan QR codes with the camera and generate a QR code from text."
   }
   ```

   Then paste `https://github.com/NotBlack777/hub-qr` in Hub's **Add extension** screen (or open
   it from the Store) to install it.
