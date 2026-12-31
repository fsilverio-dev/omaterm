#!/usr/bin/env bash
# Download the manifests of all published releases of $GITHUB_REPOSITORY to a new directory. Only reads.
# Usage: fetch-previous-manifests.sh <new-directory> [<tag that must not have a release>]
set -euo pipefail

output="$1"
new_tag="${2:-}"
manifest="omaterm-release-manifest.json"
: "${GITHUB_REPOSITORY:?}"

mkdir "$output"
releases="$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[]
  | [.tag_name,
     (.draft | tostring),
     (any(.assets[]; .name | endswith(".apk")) | tostring),
     (any(.assets[]; .name == "omaterm-release-manifest.json") | tostring)]
  | @tsv')"

while IFS=$'\t' read -r tag draft has_apks has_manifest; do
  [ -n "$tag" ] || continue
  if [ "$tag" = "$new_tag" ]; then
    echo "error: a release or draft for $tag already exists, and releases must not be changed" >&2
    exit 1
  fi
  [ "$draft" = "false" ] || continue
  if [ "$has_manifest" = "true" ]; then
    gh release download "$tag" --repo "$GITHUB_REPOSITORY" --pattern "$manifest" --dir "$output/$tag"
  elif [ "$has_apks" = "true" ]; then
    echo "error: release $tag has APKs but no manifest, so its versionCode cannot be compared" >&2
    exit 1
  fi
done <<< "$releases"
