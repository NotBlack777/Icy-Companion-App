# Unit Converter — Hub extension

A Hub extension built from `template-extension`. It asks for **no permissions**, works fully
offline, and follows the active Hub theme (colors, shapes, typography and spacing from the active
palette or theme pack, including format v2 tokens).

- `manifest.json` — id `unit-converter`, version `1.0.0`, entry class
  `dev.hub.extensions.unitconverter.UnitConverterExtension`, `permissions: []`.
- `plugin/` — the Android plugin module. `UnitConverterEngine.kt` holds the units and conversion
  math (length, weight, temperature, volume) and `UnitConverterExtension.kt` holds the Compose
  screen.
- `plugin/src/test/` — JVM unit tests for every category and the temperature formulas.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the same build, sign
  and release pipeline as the template.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-unit-converter` under `NotBlack777`.
2. Copy this whole folder into that repository (keep `.github/`, `gradle/`, `gradlew`,
   `scripts/`, `manifest.json`, `plugin/`).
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
     "name": "Unit Converter",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-unit-converter",
     "icon": "📐",
     "description": "Convert length, weight, temperature and volume units."
   }
   ```

   Then paste `https://github.com/NotBlack777/hub-unit-converter` in Hub's **Add extension**
   screen (or open it from the Store) to install it.
