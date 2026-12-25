#!/usr/bin/env bash
# Runs Gradle and, when it fails, repeats the errors that matter as one annotation.
set -uo pipefail
gradle "$@" --continue 2>&1 | tee gradle.log
status=$?
if [ $status -ne 0 ]; then
  errors=$(grep -E '^e: |error:|^\s+>? ?(Dependency|Could not|Execution failed)|FAILED$|AssertionError|Exception:|What went wrong|^ERROR' gradle.log \
    | sed "s|file://$PWD/app/src/||" | awk '!seen[$0]++' | head -n 70 | cut -c1-400)
  echo "::error::$(printf '%s' "$errors" | sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"
fi
exit $status
