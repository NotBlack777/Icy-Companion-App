#!/usr/bin/env python3
"""Copies the Hub SDK Kotlin sources from a Hub checkout into this template's local hub-sdk.

Usage:
    python3 scripts/sync-sdk.py /path/to/Icy-Companion-App

The Hub repository's `hub-sdk/src/main/kotlin/dev/hub/sdk` is the source of truth. Run this
script after the SDK changes, then commit the updated `hub-sdk/` folder. The build needs no
network SDK download because `settings.gradle.kts` includes `:hub-sdk`.
"""
import filecmp
import os
import shutil
import sys

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOCAL = os.path.join(HERE, "hub-sdk", "src", "main", "kotlin", "dev", "hub", "sdk")


def main():
    if len(sys.argv) != 2:
        print("usage: python3 scripts/sync-sdk.py /path/to/Icy-Companion-App", file=sys.stderr)
        return 2
    source = os.path.join(
        os.path.abspath(sys.argv[1]),
        "hub-sdk", "src", "main", "kotlin", "dev", "hub", "sdk",
    )
    if not os.path.isdir(source):
        print(f"not a Hub checkout (missing SDK sources): {source}", file=sys.stderr)
        return 1
    os.makedirs(LOCAL, exist_ok=True)
    changed = 0
    wanted = set()
    for name in sorted(os.listdir(source)):
        if not name.endswith(".kt"):
            continue
        wanted.add(name)
        src = os.path.join(source, name)
        dst = os.path.join(LOCAL, name)
        if not os.path.exists(dst) or not filecmp.cmp(src, dst, shallow=False):
            shutil.copyfile(src, dst)
            changed += 1
    for name in sorted(os.listdir(LOCAL)):
        if name.endswith(".kt") and name not in wanted:
            os.remove(os.path.join(LOCAL, name))
            changed += 1
    print(f"hub-sdk synced from {source}: {changed} file(s) changed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
