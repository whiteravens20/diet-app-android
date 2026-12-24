#!/usr/bin/env bash
# Checks the build for the stores (`bundleRelease -Pstore`, app/build.gradle.kts) against what Google Play asks of an
# application and what the project promises of every build: no updater of its own (no permission to install packages,
# no receiver of the installer's answers, no look for Samsung's Auto Blocker, which stops such an update, no code that
# hands a package to the system's installer), no permission the application never uses, no Google library in what it
# ships, and native code aligned for phones with 16 KB pages. And that the release built without -Pstore, the build
# handed out on GitHub, still holds its updater. Used by .github/workflows/test.yml.
#
# Usage: .github/scripts/check-store-build.sh <stores' build's merged manifest> <release's merged manifest> <bundle> <lockfile>
set -euo pipefail

store=$1
release=$2
bundle=$3
lockfile=$4
failed=0
fail() {
  echo "::error::$1"
  failed=1
}

for gone in android.permission.REQUEST_INSTALL_PACKAGES android.permission.FOREGROUND_SERVICE android.permission.USE_FINGERPRINT \
  net.whiteravens.dietapp.data.update.UpdateStatusReceiver com.samsung.android.rampart; do
  if grep -q "android:name=\"$gone\"" "$store"; then fail "The manifest of the stores' build holds $gone."; fi
done
for kept in android.permission.REQUEST_INSTALL_PACKAGES net.whiteravens.dietapp.data.update.UpdateStatusReceiver \
  com.samsung.android.rampart; do
  if ! grep -q "android:name=\"$kept\"" "$release"; then fail "The release built without -Pstore lost $kept: the build handed out on GitHub updates itself."; fi
done

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
read=0
unzip -q -o "$bundle" 'base/dex/*' 'base/lib/*' -d "$work" || read=$?
# 11: a pattern matched nothing, as base/lib does in a bundle with no native code.
if [ "$read" -ne 0 ] && [ "$read" -ne 11 ]; then
  echo "::error::The bundle $bundle could not be read."
  exit 1
fi

# The installer's API and the updater's own action appear in the code only where the application installs a build.
if grep -a -q -e 'Landroid/content/pm/PackageInstaller' -e 'net.whiteravens.dietapp.UPDATE_STATUS' "$work"/base/dex/*.dex; then
  fail "The bundle's code hands packages to the system's installer."
fi

# What the release ships, as the lockfile pins it: no Google Play services, Firebase, Play libraries, install referrer,
# ML Kit, Google's transport of their data, or crash reporting.
if grep -E '=.*\breleaseRuntimeClasspath\b' "$lockfile" |
  grep -E '^(com\.google\.android\.gms|com\.google\.firebase|com\.google\.android\.play|com\.android\.installreferrer|com\.google\.mlkit|com\.google\.android\.datatransport|io\.sentry|com\.bugsnag|com\.crashlytics):'; then
  fail "The release ships a library of Google's services, its analytics or crash reporting (above)."
fi

# Every loaded segment of 64-bit native code aligned to at least 16 KB, which Google Play asks for phones with 16 KB pages.
if [ -d "$work/base/lib" ]; then
  if ! python3 - "$work/base/lib" <<'PY'
import os, struct, sys

bad = []
for abi in ("arm64-v8a", "x86_64"):
    folder = os.path.join(sys.argv[1], abi)
    if not os.path.isdir(folder):
        continue
    for name in sorted(os.listdir(folder)):
        data = open(os.path.join(folder, name), "rb").read()
        if data[:4] != b"\x7fELF" or data[4] != 2:
            bad.append(f"{abi}/{name}: no 64-bit ELF")
            continue
        order = "<" if data[5] == 1 else ">"
        offset = struct.unpack_from(order + "Q", data, 0x20)[0]
        size, count = struct.unpack_from(order + "HH", data, 0x36)
        loads = [offset + index * size for index in range(count) if struct.unpack_from(order + "I", data, offset + index * size)[0] == 1]
        if any(struct.unpack_from(order + "Q", data, at + 0x30)[0] < 0x4000 for at in loads):
            bad.append(f"{abi}/{name}: a loaded segment aligned below 16 KB")
        else:
            print(f"{abi}/{name}: 16 KB")
for line in bad:
    print(line)
sys.exit(1 if bad else 0)
PY
  then
    fail "Native code in the bundle is not aligned for 16 KB pages (above)."
  fi
fi

if [ "$failed" -ne 0 ]; then exit 1; fi
echo "The stores' build holds no updater, no unused permission and no Google library; its native code is aligned for 16 KB pages."
