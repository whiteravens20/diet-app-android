#!/usr/bin/env bash
# Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.
#
# One part of the screens' tests ($PART of 3, or the classes $ONLY names) on the emulator the workflow's action
# booted: the emulator made ready, the part's journeys run on the build $BUILD_TYPE (debug by default), and the
# emulator stopped here, however the part ends. The action stops it too, with `adb emu kill`, and its step lasts until the emulator's
# process ends: an emulator that answered "bye bye" and went on running held the step until the job's limit, which
# ended the steps that keep the part's results and logs as well. Here it is asked, given half a minute, and ended
# if it is still there; the action's own stop then finds no emulator and passes on.
set -euo pipefail

build_type=${BUILD_TYPE:-debug}
variant=${VARIANT:-Debug}

stop_emulator() {
  adb emu kill > /dev/null 2>&1 || true
  for _ in $(seq 1 15); do
    pgrep -f 'qemu-syste[m]' > /dev/null || return 0
    sleep 2
  done
  echo "::warning::The emulator went on running after it was asked to stop: it is ended."
  pkill -9 -f 'qemu-syste[m]' || true
}
# What the part left of the runner's memory, while the emulator still runs: one that keeps what the ended
# apps held shows here before it costs a part.
finish() {
  free -m
  stop_emulator
}
trap finish EXIT

.github/scripts/set-locale.sh "${LOCALE:-}"
.github/scripts/keep-emulator-log.sh
.github/scripts/settle-emulator.sh
.github/scripts/install-test-authority.sh
.github/scripts/wait-for-installs.sh "app/build/outputs/apk/$build_type/app-$build_type.apk" net.whiteravens.dietapp
.github/scripts/wait-for-play-services.sh
.github/scripts/close-not-responding-window.sh
free -m
# The part's journeys: those of the classes a configuration names, as the tablet's does, or a third of them all.
if [ -n "${ONLY:-}" ]; then
  journeys=("-Pandroid.testInstrumentationRunnerArguments.class=$ONLY")
else
  journeys=(-Pandroid.testInstrumentationRunnerArguments.numShards=3 "-Pandroid.testInstrumentationRunnerArguments.shardIndex=$((PART - 1))")
fi
# A configuration whose window is wide says so to its journeys, which then fail on a window that is not.
if [ -n "${WIDE:-}" ]; then
  journeys+=(-Pandroid.testInstrumentationRunnerArguments.wide=true)
fi
# The tests stop after 35 minutes, so that a part that hangs ends within the job's limit. A part's take 12 to 19, and
# half as long again on the slowest of GitHub's runners, one in six or seven: at 25 minutes the largest part was stopped
# there twice in a row, its last tests not begun and none of the others red.
# shellcheck disable=SC2086 # each holds Gradle's arguments, one or more, or nothing.
timeout -k 1m 35m .github/scripts/gradle-again.sh -PtestBuildType="$build_type" ${AUTHORITY_ARGUMENT:-} ${NOTIFIED_ACCOUNT:-} \
  "${journeys[@]}" "connected${variant}AndroidTest"
