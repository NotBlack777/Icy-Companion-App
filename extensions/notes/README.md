# Notes — Hub extension

A Hub extension built from `template-extension`. It asks for **no permissions**, works fully
offline, and follows the active Hub theme (colors, shapes, typography and spacing from the active
palette or theme pack, including format v2 tokens).

- `manifest.json` — id `notes`, version `1.0.0`, entry class
  `dev.hub.extensions.notes.NotesExtension`, `permissions: []`.
- `plugin/` — the Android plugin module. `NotesCodec.kt` holds the note model, file format and
  storage; `NotesExtension.kt` holds the Compose list and editor screens.
- `plugin/src/test/` — JVM unit tests for the codec, editing rules and file storage.
- Notes are saved in Hub's private storage (`ctx.filesDir`), so no storage permission is needed.
- `.github/workflows/release.yml`, `scripts/sign-extension.sh`, `gradle/` — the template build,
  sign and release pipeline.

## Publish it as its own repository

1. Create a new public GitHub repository named `hub-notes` under `NotBlack777`.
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
5. After the release exists, add the repository to `store/store.json`:

   ```json
   {
     "name": "Notes",
     "author": "NotBlack777",
     "repo": "NotBlack777/hub-notes",
     "icon": "📝",
     "description": "Simple offline notes: write, edit and delete."
   }
   ```
