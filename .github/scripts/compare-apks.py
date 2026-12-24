#!/usr/bin/env python3
# Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.
"""Says whether two APKs are the same to the last byte, and names what differs in them where they are not.

Usage: .github/scripts/compare-apks.py <apk> <apk>
"""
import hashlib
import pathlib
import sys
import zipfile

one, other = (pathlib.Path(path) for path in sys.argv[1:3])
if one.read_bytes() == other.read_bytes():
    print(f"The two are the same: SHA-256 {hashlib.sha256(one.read_bytes()).hexdigest()}, {one.stat().st_size} bytes.")
    sys.exit(0)

with zipfile.ZipFile(one) as a, zipfile.ZipFile(other) as b:
    held, held_too = a.namelist(), b.namelist()
    for name in sorted(set(held) ^ set(held_too)):
        print(f"only in the {'first' if name in held else 'second'}: {name}")
    for name in held:
        if name in held_too and a.read(name) != b.read(name):
            print(f"differs: {name} ({a.getinfo(name).file_size} and {b.getinfo(name).file_size} bytes)")
    if held != held_too and set(held) == set(held_too):
        print("the files stand in another order")
print("::error::The stores' APK built twice from one commit came out as two different files (above).")
sys.exit(1)
