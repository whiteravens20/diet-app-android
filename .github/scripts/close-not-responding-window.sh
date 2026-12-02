#!/usr/bin/env bash
# Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.
#
# Closes the system's window saying that an app is not responding, where the emulator's start left
# one. In its first minute the system is busy enough for the launcher to answer a key or a change
# of focus later than the five seconds it has. Where it answers again while the system still
# prepares the window, the window comes all the same and nothing takes it away: it keeps the focus,
# and every test that asks Espresso for the focused window fails under it. The setting that hides
# such windows (settle-emulator.sh) can be written only once the settings service answers, later
# than that, and leaves a window already shown. Closing the window ends the launcher, which the
# system starts again; a window that stays ends the part here, by its name.
set -euo pipefail

shown() {
  adb shell dumpsys window windows 2> /dev/null | tr -d '\r' |
    grep -oE 'Application Not Responding: [A-Za-z0-9_.:]+' | sort -u | paste -sd, - || true
}
focus() {
  adb shell dumpsys window 2> /dev/null | tr -d '\r' | grep -m1 -oE 'mCurrentFocus=.*' || true
}

window="$(shown)"
if [ -z "$window" ]; then
  echo "No window of an app not responding is shown."
  exit 0
fi
for _ in 1 2 3; do
  echo "The system shows \"$window\": the window is closed."
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
  for _ in $(seq 1 10); do
    sleep 2
    window="$(shown)"
    [ -z "$window" ] && break
  done
  [ -z "$window" ] && break
done
if [ -n "$window" ]; then
  echo "::error::The system's window \"$window\" stays over the tests; $(focus)"
  exit 1
fi
# The launcher ended with its window: the tests start once a window has the focus again.
for _ in $(seq 1 15); do
  now="$(focus)"
  if [[ "$now" == mCurrentFocus=Window* ]]; then
    echo "The window is closed; $now"
    exit 0
  fi
  sleep 2
done
echo "The window is closed; no window took the focus in half a minute: ${now:-nothing answered}"
