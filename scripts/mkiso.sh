#!/usr/bin/env bash
# Build a CD image holding the installer files in the same directory layout
# as a Debian archive, so the installer can find them on /dev/hdc.
set -euo pipefail
source "$(dirname "$0")/common.sh"

STAGE="$IMAGES/iso-stage"
rm -rf "$STAGE"
mkdir -p "$STAGE/dists/potato/main/disks-i386" "$IMAGES"
cp -R "$DIST" "$STAGE/dists/potato/main/disks-i386/current"
# The installer's default path uses "stable"; give it both names.
cp -R "$STAGE/dists/potato" "$STAGE/dists/stable"

# Rock Ridge (-r) is needed: "images-1.44" is not a legal plain ISO 9660 name.
if command -v xorriso >/dev/null 2>&1; then
  xorriso -as mkisofs -r -V POTATO_INST -o "$ISO" "$STAGE"
elif command -v genisoimage >/dev/null 2>&1; then
  genisoimage -r -V POTATO_INST -o "$ISO" "$STAGE"
elif command -v mkisofs >/dev/null 2>&1; then
  mkisofs -r -V POTATO_INST -o "$ISO" "$STAGE"
else
  echo "Need xorriso, genisoimage or mkisofs (e.g. 'brew install xorriso' or 'apt install xorriso')." >&2
  exit 1
fi
rm -rf "$STAGE"
echo "wrote $ISO"
