#!/usr/bin/env python3
# Copyright (C) Rhn 2026
# bump the qemu version used by qubevm
# Renames every folder, file and the file content
# Usage: python3 qbump.py <old major.minor.patch> <new major.minor.patch>
# Add --dry-run (-n) to only preview the changes

import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# never touch these
SKIP_DIRS = {".git", ".gradle", ".idea", "build"}
# never touch changelog
SKIP_FILES = {
    ROOT / "qube-android-lib/src/main/assets/CHANGELOG",
    Path(__file__).resolve(),
}
# a real qemu version always has one of these
VERSION_DIRS = [
    "qube-android-lib/src/main/jni/qemu-addons",
    "qube-android-lib/qemu-values",
]


def usage():
    print(f"Usage: python3 {sys.argv[0]} <old major.minor.patch> <new major.minor.patch> [--dry-run]")
    sys.exit(1)


args = [a for a in sys.argv[1:] if a not in ("--dry-run", "-n")]
dry_run = len(args) != len(sys.argv) - 1
if len(args) != 2:
    usage()

old, new = args
for v in (old, new):
    if not re.fullmatch(r"\d+(\.\d+)+", v):
        print(f"Invalid format {v}, Expected: major.minor.patch")
        sys.exit(1)
if old == new:
    print("Old and new versions are the same")
    sys.exit(1)

# make sure this is really a qemu version and not some other directory
if not any((ROOT / d / old).is_dir() for d in VERSION_DIRS):
    print(f"No qemu {old} folder found. Are you inside QubeVM directory?")
    sys.exit(1)

# match the exact version only, so 1.2.3 won't touch 11.2.3 or 1.2.30
pattern = re.compile(rb"(?<![\d.])" + re.escape(old.encode()) + rb"(?!\d|\.\d)")
name_pattern = re.compile(r"(?<![\d.])" + re.escape(old) + r"(?!\d|\.\d)")

content_changes = []
renames = []  # (old path, new path)

for dirpath, dirnames, filenames in os.walk(ROOT):
    dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
    base = Path(dirpath)
    for name in dirnames + filenames:
        if name_pattern.search(name):
            renames.append((base / name, base / name_pattern.sub(new, name)))
    for name in filenames:
        path = base / name
        if path in SKIP_FILES:
            continue
        data = path.read_bytes()
        if b"\0" in data[:8192]:  # binary, skip
            continue
        if pattern.search(data):
            content_changes.append(path)

# stop before changing anything if a rename would overwrite something
for src, dst in renames:
    if dst.exists():
        print(f"{dst.relative_to(ROOT)} already exists, stopping")
        sys.exit(1)

if not dry_run:
    for path in content_changes:
        path.write_bytes(pattern.sub(new.encode(), path.read_bytes()))
    # rename files before the folders that contain them
    for src, dst in sorted(renames, key=lambda r: len(r[0].parts), reverse=True):
        src.rename(dst)


def shown(path):
    # show the path after renaming, the file is renamed once its content is patched
    return "/" + name_pattern.sub(new, path.relative_to(ROOT).as_posix())


rename_verb, patch_verb = ("would rename", "would patch") if dry_run else ("renamed", "patched")
for src, dst in sorted(renames):
    print(f"{rename_verb} /{src.relative_to(ROOT).as_posix()} -> {dst.name}")
for path in sorted(content_changes):
    print(f"{patch_verb} {shown(path)}")

print(f"{'Would bump' if dry_run else 'Bumped'} QEMU from {old} to {new}")
