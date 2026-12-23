#!/usr/bin/env bash
# Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.
#
# Runs Gradle with the arguments given, and again after a minute, then after two, where Maven Central turned it away
# (429): it counts the requests of an address, and GitHub's runners share theirs. Gradle ends at once then, with nothing
# run that needed the file. Whatever else it ends with stays as it is: a test that failed is never run again.
set -uo pipefail

said=$(mktemp)

for pause in 60 120 none; do
  ./gradlew "$@" 2>&1 | tee "$said"
  ended=${PIPESTATUS[0]}
  if [ "$ended" -eq 0 ] || [ "$pause" = none ]; then exit "$ended"; fi
  grep -q 'Received status code 429' "$said" || exit "$ended"
  if grep -qE 'There were failing tests|AndroidTest FAILED' "$said"; then exit "$ended"; fi
  echo "::warning::Maven Central turned Gradle away (429): it is asked again in $pause seconds."
  sleep "$pause"
done
