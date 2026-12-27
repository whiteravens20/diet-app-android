#!/usr/bin/env bash
# Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.
#
# Runs Gradle with the arguments given, and again after a minute, after two more and after five, where Maven Central turned it
# away (429): it counts the requests of an address, and GitHub's runners share theirs. Gradle ends at once then, with nothing
# run that needed the file. Whatever else it ends with stays as it is: a test that failed is never run again.
set -uo pipefail

# How a refusal shows: as the status itself; as a plugin that is nowhere, Maven Central being shut out for the rest of
# the build; or as the Plugin Portal's own copy of a plugin's POM, which is not the file the build trusts.
refused='Received status code 429|was not found in any of the following sources|from repository Gradle Central Plugin'
said=$(mktemp)

for pause in 60 120 300 none; do
  ./gradlew "$@" 2>&1 | tee "$said"
  ended=${PIPESTATUS[0]}
  if [ "$ended" -eq 0 ] || [ "$pause" = none ]; then exit "$ended"; fi
  grep -qE "$refused" "$said" || exit "$ended"
  if grep -qE 'There were failing tests|AndroidTest FAILED' "$said"; then exit "$ended"; fi
  echo "::warning::Maven Central turned Gradle away (429): it is asked again in $pause seconds."
  sleep "$pause"
done
