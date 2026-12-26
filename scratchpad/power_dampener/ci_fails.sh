#!/bin/bash
# The failed gametests of a CI run, with their messages.   bash ci_fails.sh <scratch dir> <job id>...
R=$(gh repo view --json nameWithOwner -q .nameWithOwner); L="$1"; shift; mkdir -p "$L"
for j in "$@"; do gh api --allow-escape-sequences repos/$R/actions/jobs/$j/logs > "$L/$j.log" & done; wait
for j in "$@"; do echo "== $j"; sed 's/^[0-9TZ:.-]* //;s/\x1b\[[0-9;]*m//g' "$L/$j.log" | sed -n '/re-running/,$p' | grep -E "Minecraft\)    - |AssertException: |\[dampener sweep\]" | cut -c1-1500 | sort -u; done
