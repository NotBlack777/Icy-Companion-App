#!/usr/bin/env python3
"""Copies the root hub-sdk Kotlin sources into every extension's local hub-sdk module.

Each extension repository carries its own copy of hub-sdk so it builds without JitPack. The
root `hub-sdk/` is the source of truth; run this script after changing SDK files, then commit
the updated copies. It never touches anything except `src/main/kotlin/dev/hub/sdk` inside
`extensions/*/hub-sdk` and `template-extension/hub-sdk` when that folder exists.
"""
import filecmp
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = os.path.join(ROOT, "hub-sdk", "src", "main", "kotlin", "dev", "hub", "sdk")


def sync(target_root):
    destination = os.path.join(target_root, "hub-sdk", "src", "main", "kotlin", "dev", "hub", "sdk")
    if not os.path.isdir(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(destination))))):
        return 0
    os.makedirs(destination, exist_ok=True)
    changed = 0
    for name in sorted(os.listdir(SOURCE)):
        if not name.endswith(".kt"):
            continue
        src = os.path.join(SOURCE, name)
        dst = os.path.join(destination, name)
        if not os.path.exists(dst) or not filecmp.cmp(src, dst, shallow=False):
            shutil.copyfile(src, dst)
            changed += 1
    return changed


def main():
    targets = [
        os.path.join(ROOT, "extensions", name)
        for name in sorted(os.listdir(os.path.join(ROOT, "extensions")))
        if os.path.isfile(os.path.join(ROOT, "extensions", name, "manifest.json"))
    ]
    template = os.path.join(ROOT, "template-extension")
    if os.path.isdir(os.path.join(template, "hub-sdk")):
        targets.append(template)
    total = 0
    for target in targets:
        changed = sync(target)
        total += changed
        if changed:
            print(f"updated {os.path.relpath(target, ROOT)}/hub-sdk ({changed} file(s))")
    print(f"sdk copies updated: {len(targets)} target(s), {total} changed file(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
