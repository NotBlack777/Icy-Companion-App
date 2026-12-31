# Signing keys: backup, recovery and rotation

Hub trusts two different keys. They protect different things and are stored in different places.
This file says where each key lives, how to keep a copy, and what happens if one is lost.

## 1. What keys exist

| Key | What it signs | Where it lives |
|-----|---------------|----------------|
| **Hub release key** (`hub-release.jks`) | The `app-release.apk` you install | GitHub secrets `HUB_KEYSTORE_BASE64`, `HUB_KEYSTORE_PASSWORD`, `HUB_KEY_ALIAS`, `HUB_KEY_PASSWORD` on `NotBlack777/Icy-Companion-App`; a copy on your own phone or PC |
| **Extension signing key** (`ed25519` PEM) | Every extension `extension.sig` | GitHub secret `EXT_SIGNING_KEY` in each of the 8 extension repositories (`hub-calculator`, `hub-unit-converter`, `hub-notes`, `hub-stopwatch`, `hub-qr`, `hub-flashlight`, `hub-soundmeter`, `hub-level`); no other copy exists yet |
| **Dashboard keys** (optional) | Deploy keys and API tokens | Your password manager; never in this repository |

Public fingerprints are safe to share:

- Hub release certificate SHA-256: `6267de69eb3ddc6fe59503388681cffcb842c40c065532b83ce2d79b35be2475`
- Extension publisher key SHA-256 (all 8 repos): `A38F 50A0 6E2C B9C8 545F F8E6 8946 C9E7 255A F2B7 32BD 78CB EF2A 6E0B EE07 BF4D`

The extension key was generated for v1.5.0 and its local copy was deleted on purpose. It now
exists **only** in those 8 repository secrets. Losing it does not break installed extensions or
future Hub releases, but it blocks updates for extensions that already pinned it.

## 2. Where copies exist today

- **Hub release keystore:** follow `docs/RELEASING.md`. Keep `hub-release.jks` and both passwords
  in two separate safe places (for example an encrypted archive on a USB stick and a password
  manager attachment). The base64 copy can be re-created from the `.jks` file with
  `base64 -w0 hub-release.jks` and stored in `HUB_KEYSTORE_BASE64`.
- **Extension signing key:** the local copy used for v1.5.0 was deleted on purpose. Right now the
  only copies are the `EXT_SIGNING_KEY` secret in each of the 8 extension repositories. GitHub
  does not let you read a secret back, so no backup file exists yet. Treat those 8 secrets as the
  only copy and do not delete or overwrite them. A future planned rotation can mint a new key and
  write an encrypted backup at the same time; until then, keeping the 8 secrets untouched is the
  safe choice.
- **Never** paste a private key or password into a chat, a commit, an issue or a file in this
  repository. Keep backups only in encrypted form under your own passphrase.

## 3. Recovery: a secret was deleted or lost

| Lost item | What still works | What to do |
|-----------|------------------|------------|
| `EXT_SIGNING_KEY` in one repo | Installed extensions keep working; other 7 repos keep updating | Restore the same key from your backup into all 8 repos (actions secrets accept the same value). Then run the repo's release workflow again. |
| `EXT_SIGNING_KEY` everywhere with no backup | Existing installs keep working, no extension can update | Mint a new key, put it in all 8 repos, and release **new extension ids** (or ask every user to uninstall and reinstall). Hub will refuse in-place updates because the publisher key changed. |
| `HUB_KEYSTORE_BASE64` but you still have `hub-release.jks` | Releases pause | Re-create the base64 and update the secret with docs/RELEASING.md |
| The Hub release keystore with no backup | Old installs keep working | You cannot sign an update Android accepts. Generate a new keystore, release with a new applicationId or tell users to uninstall once (docs/RELEASING.md). |
| `HUB_KEYSTORE_PASSWORD` only | Keystore still exists | Use the password copy from your backup; if it is gone too, the keystore cannot be used. |
| A GitHub token or deploy key | Release workflows that use `GITHUB_TOKEN` keep working | Revoke the old token in GitHub settings and create a new one. |

## 4. Rotation: changing a key on purpose

### Extension key

1. Generate a new Ed25519 PEM (for example with `openssl genpkey -algorithm ED25519 -out ext-new.pem`).
2. Keep a backup of the old key and the new key before touching any secret.
3. Put the new key in `EXT_SIGNING_KEY` in the extension repositories. The next tagged release
   is signed by the new key.
4. Hub pins the publisher key on first install. A new key means Hub refuses the update for
   existing installs with "signed by a different key". The safe path is a **new extension id**
   (`notes2` etc.) or telling users to uninstall and install again, which also clears the old
   pinned key.
5. Do not rotate the key just to change a version. Keep it stable per extension id.

### Hub release key

Android identifies an app by its package name and signing certificate. A new Hub key cannot
update an installed Hub; users must uninstall once (which removes installed extension code and
data, so a backup file helps). Change the key only when the old one is truly gone, and announce
it in the release notes.

## 5. Rules that must not change

- No secret, keystore, `.env` or base64 key is ever committed to the repository.
- The builder never writes a key into a file, a chat or a command line output.
- Signature checks, key pinning, permission and root policy stay as strict as they are: losing a
  key is better than accepting an unsigned or mismatched update.
