#!/usr/bin/env bash
# Download the potato installer files for one kernel flavour and verify them
# against the checksums published in Debian's own md5sum.txt.
set -euo pipefail
source "$(dirname "$0")/common.sh"

# path-relative-to-current/   md5 (from the archive's md5sum.txt)
FILES="
base2_2.tgz                      8010d9f0467ebbb54d89ac84261cb696
basecont.txt                     96eae6a80fc6d8a182621618f0ea3625
compact/linux                    aabd3e79b0dd68c572f6a8636c4104c5
compact/drivers.tgz              bb5034f5fb71eea62601d5c6567e7e6a
compact/kernel-config            104a38c3d05ad4fe7ed5dd8f716b91c2
compact/README.txt               2c5e13b4541916c3bcb0ac56f490e609
compact/install.bat              9a76df028542c6785086979974679ebd
images-1.44/compact/rescue.bin   498314a9332fbae611ba7985b380f23b
images-1.44/compact/root.bin     64496977c1930c6414bcc5c7abdb5984
images-1.44/compact/driver-1.bin 7d06e4463951f37d16bd16962affb5e9
"

# Deliberately absent: images-2.88/compact/rescue.bin. The copy served by
# archive.debian.org (md5 911ba5fc77d11609e1fd4d3d49148cf9) does not match the
# archive's own md5sum.txt (018e54190e9f35831c9d5825de14c37a), so it is not
# used. The 1.44 MB rescue and root images below verify and do the same job.

mkdir -p "$DIST"
# Keep Debian's own list alongside, so any mismatch can be cross-checked.
[ -f "$DIST/md5sum.txt" ] || curl -fL -o "$DIST/md5sum.txt" "$BASE_URL/md5sum.txt"

fail=0
while read -r path sum; do
  [ -n "$path" ] || continue
  dest="$DIST/$path"
  mkdir -p "$(dirname "$dest")"
  if [ ! -f "$dest" ]; then
    echo "fetching $path"
    curl -fL -o "$dest" "$BASE_URL/$path"
  fi
  got="$(md5_of "$dest")"
  if [ "$got" = "$sum" ]; then
    echo "ok       $path"
  else
    echo "MISMATCH $path (expected $sum, got $got)"; fail=1
  fi
done <<< "$FILES"

exit $fail
