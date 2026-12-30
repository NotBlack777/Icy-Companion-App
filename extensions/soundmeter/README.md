# Sound Meter — Hub extension

A Hub extension built from `template-extension`. It measures sound level with the microphone. It
works fully offline, follows the active Hub theme, and asks only for the `microphone` permission.

- `manifest.json` — id `soundmeter`, version `1.0.0`, entry class
  `dev.hub.extensions.soundmeter.SoundMeterExtension`, `permissions: ["microphone"]`.
- `plugin/` — the Android plugin module. `SoundMeterEngine.kt` holds the level math and
  `SoundMeterExtension.kt` holds the Compose screen and microphone capture.
- `plugin/src/test/` — JVM unit tests for the engine.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the same build, sign
  and release pipeline as the template.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-soundmeter` under `NotBlack777`.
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
     "name": "Sound Meter",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-soundmeter",
     "icon": "🔊",
     "description": "Measure sound level with the microphone."
   }
   ```
