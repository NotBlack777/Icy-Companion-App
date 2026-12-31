#!/usr/bin/env python3
"""Checks that every Store entry points at something real and safely installable.

For each extension entry in store/store.json:
  * the repository exists and has a published (non-draft) latest release;
  * the release has plugin.apk, manifest.json and extension.sig;
  * the manifest is valid JSON, its id matches the Store entry id (when one is given) and its
    version matches the release tag;
  * extension.sig is a valid Ed25519 signature over the exact payload Hub checks.

Theme entries only need an https url. Needs the GITHUB_TOKEN env (rate limits) and PyNaCl.
Exits non-zero with a short list of problems. Reads no secrets and writes nothing.
"""
import base64
import hashlib
import json
import os
import sys
import urllib.error
import urllib.request

try:
    import nacl.signing
    import nacl.exceptions
except ImportError:
    print("PyNaCl is required: pip install pynacl", file=sys.stderr)
    sys.exit(2)

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
STORE = os.path.join(ROOT, "store", "store.json")
TOKEN = os.environ.get("GITHUB_TOKEN", "")
API = "https://api.github.com"
PAYLOAD_PREFIX = "hub-extension-signature-v1"
MAX_APK_BYTES = 40 * 1024 * 1024


def get(url, binary=False, max_bytes=None):
    request = urllib.request.Request(url, headers={
        "Accept": "application/vnd.github+json",
        "User-Agent": "hub-store-check",
        **({"Authorization": f"Bearer {TOKEN}"} if TOKEN else {}),
    })
    with urllib.request.urlopen(request, timeout=60) as response:
        data = response.read(max_bytes + 1 if max_bytes else None)
        if max_bytes and len(data) > max_bytes:
            raise ValueError("file is larger than allowed")
        return data if binary else data.decode("utf-8")


def sha256_hex(data):
    return hashlib.sha256(data).hexdigest()


def check_extension(entry, problems):
    repo = (entry.get("repo") or "").strip()
    name = entry.get("name") or repo
    if not repo or repo.count("/") != 1:
        problems.append(f"{name}: missing or invalid repo")
        return
    try:
        release = json.loads(get(f"{API}/repos/{repo}/releases/latest"))
    except urllib.error.HTTPError as error:
        problems.append(f"{name} ({repo}): no published release ({error.code})")
        return
    except Exception as error:  # noqa: BLE001 - report every network failure as a problem
        problems.append(f"{name} ({repo}): could not read the latest release: {error}")
        return
    if release.get("draft"):
        problems.append(f"{name} ({repo}): latest release is a draft")
        return
    assets = {asset["name"]: asset for asset in release.get("assets", [])}
    missing = [n for n in ("plugin.apk", "manifest.json", "extension.sig") if n not in assets]
    if missing:
        problems.append(f"{name} ({repo}): release {release.get('tag_name')} is missing {', '.join(missing)}")
        return
    try:
        manifest_bytes = get(assets["manifest.json"]["browser_download_url"], binary=True, max_bytes=512 * 1024)
        manifest = json.loads(manifest_bytes.decode("utf-8"))
        sig = json.loads(get(assets["extension.sig"]["browser_download_url"], binary=True, max_bytes=64 * 1024))
        apk = get(assets["plugin.apk"]["browser_download_url"], binary=True, max_bytes=MAX_APK_BYTES)
    except Exception as error:  # noqa: BLE001
        problems.append(f"{name} ({repo}): could not download release assets: {error}")
        return

    store_id = (entry.get("id") or "").strip()
    manifest_id = str(manifest.get("id", "")).strip()
    version = str(manifest.get("version", "")).strip()
    if not manifest_id or not version:
        problems.append(f"{name} ({repo}): manifest.json has no id or version")
        return
    if store_id and store_id != manifest_id:
        problems.append(f"{name} ({repo}): store id '{store_id}' does not match manifest id '{manifest_id}'")
    tag = str(release.get("tag_name", "")).strip()
    if tag.startswith("v") and tag[1:] != version:
        problems.append(f"{name} ({repo}): release tag {tag} does not match manifest version {version}")
    try:
        public_key = base64.b64decode(sig["publicKey"], validate=True)
        signature = base64.b64decode(sig["signature"], validate=True)
    except Exception:  # noqa: BLE001
        problems.append(f"{name} ({repo}): extension.sig has a malformed key or signature")
        return
    if str(sig.get("algorithm", "")).lower() != "ed25519" or len(public_key) != 32 or len(signature) != 64:
        problems.append(f"{name} ({repo}): extension.sig is not an Ed25519 signature")
        return
    payload = (
        f"{PAYLOAD_PREFIX}\n{sha256_hex(apk)}\n{sha256_hex(manifest_bytes)}\n{manifest_id}\n{version}"
    ).encode("utf-8")
    try:
        nacl.signing.VerifyKey(public_key).verify(payload, signature)
    except nacl.exceptions.BadSignatureError:
        problems.append(f"{name} ({repo}): extension.sig does not match the APK, manifest, id and version")
        return
    print(f"ok extension {name} ({repo}) {manifest_id} {version} key {sha256_hex(public_key)[:12]}...")


def main():
    with open(STORE, encoding="utf-8") as handle:
        store = json.load(handle)
    entries = store.get("extensions", [])
    if not entries:
        print("store/store.json has no entries", file=sys.stderr)
        return 1
    problems = []
    extensions = 0
    themes = 0
    for entry in entries:
        if str(entry.get("type", "extension")).lower() == "theme":
            themes += 1
            url = str(entry.get("url", "")).strip()
            if not url.startswith("https://"):
                problems.append(f"theme {entry.get('name')}: url must be https")
            continue
        extensions += 1
        check_extension(entry, problems)
    print(f"checked {extensions} extension entries and {themes} theme entries")
    if problems:
        print("\nStore problems:", file=sys.stderr)
        for problem in problems:
            print(f"  - {problem}", file=sys.stderr)
        return 1
    print("store check passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
