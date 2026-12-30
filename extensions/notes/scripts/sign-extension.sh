#!/usr/bin/env bash
#
# Signs a built extension for Hub and writes `extension.sig` next to the APK.
#
#   scripts/sign-extension.sh <plugin.apk> <manifest.json> <ed25519-private-key.pem> <extension.sig>
#
# Hub verifies this file before it installs or updates an extension, so the release workflow that
# publishes a plugin must produce it. The signed message is, byte for byte:
#
#   hub-extension-signature-v1\n
#   <SHA-256 of the APK, lowercase hex>\n
#   <SHA-256 of manifest.json, lowercase hex>\n
#   <manifest id>\n
#   <manifest version>
#
# The Ed25519 signature is over that string, base64-encoded next to the raw public key in a small
# JSON document. Requires OpenSSL 3.x, sha256sum and python3 — all present on GitHub's Ubuntu
# runners and installable in Termux.
set -euo pipefail

if [ "$#" -ne 4 ]; then
  echo "usage: $0 <plugin.apk> <manifest.json> <ed25519-private-key.pem> <output-extension.sig>" >&2
  exit 2
fi

apk="$1"
manifest="$2"
key="$3"
out="$4"

for file in "$apk" "$manifest" "$key"; do
  if [ ! -f "$file" ]; then
    echo "error: $file does not exist" >&2
    exit 1
  fi
done

read_manifest_field() {
  python3 - "$manifest" "$1" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as handle:
    value = json.load(handle)[sys.argv[2]]
print(value)
PY
}

id="$(read_manifest_field id)"
version="$(read_manifest_field version)"

apk_sha="$(sha256sum "$apk" | cut -d' ' -f1)"
manifest_sha="$(sha256sum "$manifest" | cut -d' ' -f1)"

payload="$(mktemp)"
trap 'rm -f "$payload"' EXIT
# No trailing newline: Hub hashes exactly the string below.
printf 'hub-extension-signature-v1\n%s\n%s\n%s\n%s' \
  "$apk_sha" "$manifest_sha" "$id" "$version" > "$payload"

# The raw 32-byte key is the tail of the SubjectPublicKeyInfo DER encoding.
public_key="$(openssl pkey -in "$key" -pubout -outform DER | tail -c 32 | base64 | tr -d '\n')"
signature="$(openssl pkeyutl -sign -rawin -inkey "$key" -in "$payload" | base64 | tr -d '\n')"

printf '{\n  "algorithm": "Ed25519",\n  "publicKey": "%s",\n  "signature": "%s"\n}\n' \
  "$public_key" "$signature" > "$out"

echo "signed $id $version"
echo "  fingerprint: $(printf '%s' "$public_key" | base64 -d | sha256sum | cut -d' ' -f1 | tr 'a-f' 'A-F' | fold -w4 | paste -sd' ' -)"
echo "  wrote:       $out"
