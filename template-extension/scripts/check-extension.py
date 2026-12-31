#!/usr/bin/env python3
"""Checks an extension before you tag a release.

Usage:
  scripts/check-extension.py [extension_dir]
  scripts/check-extension.py [extension_dir] --apk plugin.apk --sig extension.sig [--manifest manifest.json]

It repeats Hub's manifest rules (the same limits as ManifestValidator.kt) and, when you pass the
built files, checks the tag/version, the APK size and the Ed25519 signature over the exact
message Hub verifies. Run it on a phone in Termux or on GitHub Actions; it needs Python 3 and,
only for the signature check, PyNaCl (`pip install pynacl`).
"""
import argparse
import base64
import hashlib
import json
import os
import re
import sys

ALLOWED_PERMISSIONS = [
    "camera", "location", "microphone", "vibrate", "sensors", "notifications", "wake_lock", "root",
]
ID = re.compile(r"^[a-z][a-z0-9]{0,31}(?:[._-][a-z0-9]{1,32}){0,6}$")
RESERVED_SUFFIX = re.compile(r".*[.](staging|previous|rollback)$")
ENTRY_CLASS = re.compile(r"^[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+$")
VERSION = re.compile(r"^[vV]?\d+(?:\.\d+)*$")
MAX_APK_BYTES = 40 * 1024 * 1024
PAYLOAD_PREFIX = "hub-extension-signature-v1"


def check_manifest(manifest, manifest_dir, problems):
    def text(field):
        value = manifest.get(field)
        return value.strip() if isinstance(value, str) else ""

    if not ID.match(text("id")) or RESERVED_SUFFIX.match(text("id")):
        problems.append("id must be lowercase letters, digits, dots, dashes or underscores, start with a letter, and not end with .staging/.previous/.rollback")
    if not 1 <= len(text("name")) <= 48:
        problems.append("name must be 1 to 48 characters")
    if not VERSION.match(text("version")):
        problems.append("version must look like 1.2.3")
    if not ENTRY_CLASS.match(text("entryClass")):
        problems.append("entryClass must be a fully qualified class name such as com.example.MyExtension")
    if len(str(manifest.get("icon", ""))) > 16:
        problems.append("icon must be short: an emoji or one or two characters")
    if len(text("author")) > 64:
        problems.append("author must be 64 characters or fewer")
    if len(text("description")) > 400:
        problems.append("description must be 400 characters or fewer")
    if not VERSION.match(text("minHubVersion") or "1.0.0"):
        problems.append("minHubVersion must look like 1.0.0")
    permissions = manifest.get("permissions", [])
    if not isinstance(permissions, list) or any(not isinstance(p, str) for p in permissions):
        problems.append("permissions must be a list of strings")
        permissions = []
    normal = [p.strip().lower() for p in permissions if p.strip()]
    unknown = [p for p in normal if p not in ALLOWED_PERMISSIONS]
    if unknown:
        problems.append("unknown permissions: " + ", ".join(unknown) + " (allowed: " + ", ".join(ALLOWED_PERMISSIONS) + ")")
    if len(set(normal)) > 12:
        problems.append("a plugin may request at most 12 permissions")

    entry = text("entryClass")
    if ENTRY_CLASS.match(entry):
        package_dir = os.path.join(manifest_dir, "plugin", "src", "main", "kotlin", *entry.split(".")[:-1])
        expected = os.path.join(package_dir, entry.split(".")[-1] + ".kt")
        if not os.path.isfile(expected):
            problems.append(f"entry class {entry} has no source file at {os.path.relpath(expected, manifest_dir)} (check the package and class name)")
    return manifest


def check_signature(manifest_bytes, apk_path, sig_path, manifest, problems):
    try:
        import nacl.exceptions
        import nacl.signing
    except ImportError:
        problems.append("PyNaCl is not installed, so the signature could not be checked (pip install pynacl)")
        return
    try:
        envelope = json.load(open(sig_path, encoding="utf-8"))
        public_key = base64.b64decode(envelope["publicKey"], validate=True)
        signature = base64.b64decode(envelope["signature"], validate=True)
    except Exception:
        problems.append("extension.sig is not readable JSON with publicKey and signature")
        return
    if str(envelope.get("algorithm", "")).lower() != "ed25519" or len(public_key) != 32 or len(signature) != 64:
        problems.append("extension.sig is not an Ed25519 signature")
        return
    with open(apk_path, "rb") as handle:
        apk_bytes = handle.read()
    if len(apk_bytes) > MAX_APK_BYTES:
        problems.append(f"plugin APK is {len(apk_bytes)} bytes, over Hub's 40 MB limit")
    payload = (
        f"{PAYLOAD_PREFIX}\n{hashlib.sha256(apk_bytes).hexdigest()}\n"
        f"{hashlib.sha256(manifest_bytes).hexdigest()}\n{manifest['id']}\n{manifest['version']}"
    ).encode("utf-8")
    try:
        nacl.signing.VerifyKey(public_key).verify(payload, signature)
    except nacl.exceptions.BadSignatureError:
        problems.append("extension.sig does not match the APK, manifest, id and version")
        return
    fingerprint = hashlib.sha256(public_key).hexdigest().upper()
    print("signature ok, publisher key fingerprint: " + " ".join(fingerprint[i:i + 4] for i in range(0, 64, 4)))


def main():
    parser = argparse.ArgumentParser(description="Check a Hub extension before release")
    parser.add_argument("extension_dir", nargs="?", default=".")
    parser.add_argument("--apk", help="built plugin APK")
    parser.add_argument("--sig", help="extension.sig next to the APK")
    parser.add_argument("--manifest", help="manifest.json (default: <extension_dir>/manifest.json)")
    parser.add_argument("--tag", help="release tag to compare with the manifest version, for example v1.0.1")
    args = parser.parse_args()

    manifest_path = args.manifest or os.path.join(args.extension_dir, "manifest.json")
    problems = []
    try:
        manifest_bytes = open(manifest_path, "rb").read()
        manifest = json.loads(manifest_bytes.decode("utf-8"))
    except Exception as error:  # noqa: BLE001
        print(f"error: cannot read {manifest_path}: {error}", file=sys.stderr)
        return 1
    manifest = check_manifest(manifest, args.extension_dir, problems)
    if args.tag and manifest.get("version") and args.tag.lstrip("vV") != str(manifest["version"]):
        problems.append(f"tag {args.tag} does not match manifest version {manifest['version']}")
    if args.apk or args.sig:
        if not (args.apk and args.sig):
            problems.append("pass both --apk and --sig to check the signature")
        elif not os.path.isfile(args.apk) or not os.path.isfile(args.sig):
            problems.append("the APK or signature file does not exist")
        else:
            check_signature(manifest_bytes, args.apk, args.sig, manifest, problems)

    if problems:
        print("extension check failed:", file=sys.stderr)
        for problem in problems:
            print("  - " + problem, file=sys.stderr)
        return 1
    print(f"extension check passed: {manifest.get('id')} {manifest.get('version')} ({manifest.get('name')})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
