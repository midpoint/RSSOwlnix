#!/usr/bin/env bash
# Bump the RSSOwlnix product version everywhere it is declared.
#
# Usage: bump-version.sh <major.minor.patch> [<previous-tag>]
#
# The previous tag (e.g. v3.0.4) is used to collect the commit subjects that go
# into the new CHANGELOG.md section. Everything is edited in place; the caller
# is expected to commit the result.
set -euo pipefail

NEW="${1:?usage: bump-version.sh <major.minor.patch> [<previous-tag>]}"
PREV_TAG="${2:-}"

if ! printf '%s' "$NEW" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then
  echo "error: '$NEW' is not a major.minor.patch version" >&2
  exit 1
fi

OLD=$(sed -n 's/^<product .* version="\([0-9][0-9.]*\)".*/\1/p' releng/product/rssowlnix.product | head -n1)
if [ -z "$OLD" ]; then
  echo "error: could not detect the current version in releng/product/rssowlnix.product" >&2
  exit 1
fi
if [ "$OLD" = "$NEW" ]; then
  echo "error: version is already $NEW" >&2
  exit 1
fi

OLD_RE=${OLD//./\\.}

FILES=(
  org.rssowl.feature/feature.xml
  org.rssowl.feature.eclipse/feature.xml
  org.rssowl.feature.dependencies/feature.xml
  org.rssowl.feature.dependencies.updater/feature.xml
  org.rssowl.feature.tests/feature.xml
  releng/update/category.xml
  releng/product/rssowlnix.product
  org.rssowl.core/src/org/rssowl/core/Owl.java
)

for file in "${FILES[@]}"; do
  if ! grep -q "$OLD" "$file"; then
    echo "warning: $OLD not found in $file" >&2
    continue
  fi
  sed -i "s/${OLD_RE}/${NEW}/g" "$file"
done

# About dialog: version plus build date.
BUILD_DATE=$(date -u +%F)
sed -i "s/Version: ${OLD_RE}/Version: ${NEW}/; s/Build Id: [0-9][0-9-]*/Build Id: ${BUILD_DATE}/" org.rssowl.ui/plugin.xml

# CHANGELOG: add a new top section with the commits since the previous tag.
if [ -n "$PREV_TAG" ] && git rev-parse -q --verify "refs/tags/${PREV_TAG}" >/dev/null; then
  ENTRIES=$(git log "${PREV_TAG}..HEAD" --no-merges --pretty=format:'- %s' | grep -v '^- Release ' || true)
else
  ENTRIES=""
fi
if [ -z "$ENTRIES" ]; then
  ENTRIES="- automated release"
fi

TMP=$(mktemp)
awk -v version="$NEW" -v entries="$ENTRIES" '
  !done && /^# / { print "# " version; print entries; print ""; done = 1 }
  { print }
' CHANGELOG.md > "$TMP"
mv "$TMP" CHANGELOG.md

echo "bumped $OLD -> $NEW"
git --no-pager diff --stat