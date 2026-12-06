#!/usr/bin/env bash
# Prints version=, sha= and play= for the checked-out commit. An empty version means nothing to release.
set -euo pipefail
ver="${1:-}"
play="${2:-false}"
sha=$(git rev-parse HEAD)
if [ -z "$ver" ]; then
  latest=$(git tag --list 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -n1)
  range="${latest:+$latest..}HEAD"
  paths=(app gradle/libs.versions.toml)
  subjects=$(git log "$range" --no-merges --format=%s -- "${paths[@]}")
  bodies=$(git log "$range" --no-merges --format=%B -- "${paths[@]}")
  if grep -qE '^[a-z]+(\([^)]*\))?!:' <<<"$subjects" || grep -q '^BREAKING CHANGE:' <<<"$bodies"; then bump=major
  elif grep -qE '^feat(\([^)]*\))?:' <<<"$subjects"; then bump=minor
  elif grep -qE '^(fix|perf)(\([^)]*\))?:' <<<"$subjects"; then bump=patch
  else
    echo "No breaking, feat, fix or perf commits touched the app since ${latest:-the first commit}; nothing to release." >&2
    printf 'version=\nsha=%s\nplay=false\n' "$sha"
    exit 0
  fi
  IFS=. read -r major minor patch <<<"${latest#v}"
  major=${major:-0}; minor=${minor:-0}; patch=${patch:-0}
  case $bump in
    major) ver="$((major + 1)).0.0" ;;
    minor) ver="$major.$((minor + 1)).0" ;;
    patch) ver="$major.$minor.$((patch + 1))" ;;
  esac
  play=false
  [ -d "distribution/whatsnew/$ver" ] && play=true
  echo "Derived $ver ($bump bump since ${latest:-the first commit}); Play upload: $play." >&2
fi
printf 'version=%s\nsha=%s\nplay=%s\n' "$ver" "$sha" "$play"
