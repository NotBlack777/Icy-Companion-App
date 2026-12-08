#!/usr/bin/env bash
#
# Checks an `extension.sig` against the exact files you are about to upload, the same way Hub does.
#
#   scripts/verify-extension.sh <plugin.apk> <manifest.json> <extension.sig>
#
# Exit code 0 means Hub will accept these three files, as long as you have not installed the
# extension from another key. Any other exit code means it will refuse them.
#
# It rebuilds the signed message from the files on disk, takes the raw public key out of the
# signature file and asks OpenSSL to verify it (RFC 8032 Ed25519). Requires OpenSSL 3.x and python3;
# both are on GitHub's runners and installable in Termux.
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "usage: $0 <plugin.apk> <manifest.json> <extension.sig>" >&2
  exit 2
fi

apk="$1"
manifest="$2"
sig="$3"

for file in "$apk" "$manifest" "$sig"; do
  if [ ! -f "$file" ]; then
    echo "error: $file does not exist" >&2
    exit 1
  fi
done

read_manifest_field() {
  python3 - "$manifest" "$1" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as handle:
    print(json.load(handle)[sys.argv[2]])
PY
}

id="$(read_manifest_field id)"
version="$(read_manifest_field version)"
apk_sha="$(sha256sum "$apk" | cut -d' ' -f1)"
manifest_sha="$(sha256sum "$manifest" | cut -d' ' -f1)"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

# The exact string Hub signs: no trailing newline.
printf 'hub-extension-signature-v1\n%s\n%s\n%s\n%s' \
  "$apk_sha" "$manifest_sha" "$id" "$version" > "$work/payload"

# Pull the envelope apart and turn the raw 32-byte key back into SubjectPublicKeyInfo DER
# (302a300506032b6570032100 || key), which is what `openssl pkeyutl -pubin -keyform DER` reads.
python3 - "$sig" "$work" <<'PY'
import base64, json, sys

envelope = json.load(open(sys.argv[1], encoding="utf-8"))
if envelope.get("algorithm", "").lower() != "ed25519":
    sys.exit("extension.sig is not an Ed25519 signature")
key = base64.b64decode(envelope["publicKey"])
signature = base64.b64decode(envelope["signature"])
if len(key) != 32:
    sys.exit(f"extension.sig public key is {len(key)} bytes, expected 32")
if len(signature) != 64:
    sys.exit(f"extension.sig signature is {len(signature)} bytes, expected 64")
open(sys.argv[2] + "/key.der", "wb").write(bytes.fromhex("302a300506032b6570032100") + key)
open(sys.argv[2] + "/signature.bin", "wb").write(signature)

# The same grouped fingerprint Hub shows on the install screen.
digest = __import__("hashlib").sha256(key).hexdigest().upper()
open(sys.argv[2] + "/fingerprint", "w").write(" ".join(digest[i:i + 4] for i in range(0, len(digest), 4)))
PY

if openssl pkeyutl -verify -pubin -inkey "$work/key.der" -keyform DER \
  -rawin -in "$work/payload" -sigfile "$work/signature.bin" > /dev/null 2>&1; then
  echo "OK: $id $version is signed correctly for these exact files"
  echo "  fingerprint: $(cat "$work/fingerprint")"
else
  echo "error: the signature does not match these files." >&2
  echo "  Re-sign the files you are actually uploading, and do not edit the APK or manifest after" >&2
  echo "  signing. Hub would refuse this release." >&2
  exit 1
fi
