#!/usr/bin/env bash
#
# Publish a new xRTeleport release.
#
#   ./scripts/release.sh minor   # big update:   1.0.0 -> 1.1.0
#   ./scripts/release.sh patch   # small update: 1.0.0 -> 1.0.1
#   ./scripts/release.sh major   # breaking:    1.4.2 -> 2.0.0
#
# The script needs a clean working tree, the main branch, an authenticated
# `gh` CLI and an updated CHANGELOG.md entry for the new version.

set -euo pipefail

bump="${1:-}"
case "$bump" in
    major|minor|patch) ;;
    *) echo "usage: $0 {major|minor|patch}" >&2; exit 1 ;;
esac

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

branch="$(git rev-parse --abbrev-ref HEAD)"
if [ "$branch" != "main" ]; then
    echo "error: releases are made from main, not '$branch'" >&2
    exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
    echo "error: working tree is not clean" >&2
    exit 1
fi

current="$(sed -n 's/^version = "\(.*\)"$/\1/p' build.gradle.kts)"
if [ -z "$current" ]; then
    echo "error: could not read the version from build.gradle.kts" >&2
    exit 1
fi

IFS=. read -r major minor patch <<< "$current"
case "$bump" in
    major) major=$((major + 1)); minor=0; patch=0 ;;
    minor) minor=$((minor + 1)); patch=0 ;;
    patch) patch=$((patch + 1)) ;;
esac
next="${major}.${minor}.${patch}"

if ! grep -q "^## \[${next}\]" CHANGELOG.md; then
    echo "error: add a '## [${next}]' section to CHANGELOG.md first" >&2
    exit 1
fi

if git rev-parse -q --verify "refs/tags/v${next}" >/dev/null; then
    echo "error: tag v${next} already exists" >&2
    exit 1
fi

echo "Releasing ${current} -> ${next}"

sed -i.bak "s/^version = \"${current}\"$/version = \"${next}\"/" build.gradle.kts
rm -f build.gradle.kts.bak

./gradlew clean build --no-daemon --console=plain

jar="build/libs/xRTeleport-${next}.jar"
if [ ! -f "$jar" ]; then
    echo "error: $jar was not produced" >&2
    exit 1
fi

(cd build/libs && sha256sum "xRTeleport-${next}.jar" > "xRTeleport-${next}.jar.sha256")

git add build.gradle.kts CHANGELOG.md
git commit -m "Release ${next}"
git tag -a "v${next}" -m "xRTeleport ${next}"
git push origin main "v${next}"

gh release create "v${next}" \
    "$jar" "build/libs/xRTeleport-${next}.jar.sha256" \
    --title "xRTeleport ${next}" \
    --notes-file <(sed -n "/^## \[${next}\]/,/^## \[/p" CHANGELOG.md | sed '$d') \
    --latest

echo "Released https://github.com/SirXradar/xRTeleport/releases/tag/v${next}"
