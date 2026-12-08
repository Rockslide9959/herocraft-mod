#!/bin/bash
# bash scratchpad/ci_for.sh <commit> : waits for a finished master build (not a cancelled one) that contains this commit.
while true; do
  git fetch -q
  while read -r id sha con; do
    if git merge-base --is-ancestor "$1" "$sha" 2>/dev/null; then
      echo "$id $sha $con"
      gh run view "$id" --json jobs -q '.jobs[]|select(.conclusion=="failure")|.name'
      [ "$con" = failure ] && gh run view "$id" --log-failed 2>/dev/null | grep -iE "failed!|GameTestAssert|error:" | cut -c1-300 | head -20
      exit
    fi
  done < <(gh run list --workflow build.yml --branch master -L 15 --json databaseId,headSha,conclusion -q '.[]|select(.conclusion=="success" or .conclusion=="failure")|"\(.databaseId) \(.headSha) \(.conclusion)"' | tr -d '\r')
  sleep 45
done
