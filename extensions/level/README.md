# Level — Hub extension

A Hub extension built from `template-extension`. It is a bubble level using device sensors. It
works fully offline, follows the active Hub theme, and asks only for the `sensors` permission.

- `manifest.json` — id `level`, version `1.0.0`, entry class
  `dev.hub.extensions.level.LevelExtension`, `permissions: ["sensors"]`.
- `plugin/` — the Android plugin module. `LevelEngine.kt` holds the tilt math and
  `LevelExtension.kt` holds the Compose screen and sensor collection.
- `plugin/src/test/` — JVM unit tests for the engine.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the same build, sign
  and release pipeline as the template.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-level` under `NotBlack777`.
2. Copy this whole folder into that repository.
3. Make an Ed25519 signing key once, in Termux:

   ```bash
   pkg install openssl
   openssl genpkey -algorithm ED25519 -out ext-signing.pem
   base64 -w0 ext-signing.pem | termux-clipboard-set
   ```

   Back up `ext-signing.pem`. Add the copied text as the repository secret **`EXT_SIGNING_KEY`**.
4. Push the code and tag the release:

   ```bash
   git tag v1.0.0
   git push origin main
   git push origin v1.0.0
   ```

5. After the release exists, add the repository to `store/store.json` in the Hub repo:

   ```json
   {
     "name": "Level",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-level",
     "icon": "📐",
     "description": "A bubble level using the device sensors."
   }
   ```
