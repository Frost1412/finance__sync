#!/usr/bin/env bash
# Sets versionName to $1 and raises versionCode by one. Prints nothing but errors.
set -euo pipefail
version="${1:-}"
file="${2:-app/build.gradle.kts}"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "Version must look like 1.6.0" >&2; exit 1; }
code=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' "$file")
old=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' "$file")
[[ -n "$code" && -n "$old" ]] || { echo "No version in $file" >&2; exit 1; }
[[ "$old" != "$version" && "$(printf '%s\n%s\n' "$old" "$version" | sort -V | tail -n 1)" == "$version" ]] ||
  { echo "$version is not newer than $old" >&2; exit 1; }
sed -i -E "s/^( *versionCode = )[0-9]+/\1$((code + 1))/; s/^( *versionName = \")[^\"]+/\1$version/" "$file"
