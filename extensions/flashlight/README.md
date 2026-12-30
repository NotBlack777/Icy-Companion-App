# Flashlight — Hub extension

A Hub extension built from `template-extension`. It turns the device flashlight on and off. It
works fully offline, follows the active Hub theme, and asks only for the `camera` permission (needed
to control the torch).

- `manifest.json` — id `flashlight`, version `1.0.0`, entry class
  `dev.hub.extensions.flashlight.FlashlightExtension`, `permissions: ["camera"]`.
- `plugin/` — the Android plugin module. `FlashlightEngine.kt` holds the state rules and
  `FlashlightExtension.kt` holds the Compose screen and CameraManager torch control.
- `plugin/src/test/` — JVM unit tests for the engine.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the same build, sign
  and release pipeline as the template.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-flashlight` under `NotBlack777`.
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
     "name": "Flashlight",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-flashlight",
     "icon": "🔦",
     "description": "Turn the device flashlight on and off."
   }
   ```

   Then paste `https://github.com/NotBlack777/hub-flashlight` in Hub's **Add extension** screen (or
   open it from the Store) to install it.
