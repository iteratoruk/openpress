#!/usr/bin/env bash
# Create the blank hard disk. 6 GB keeps the whole disk under the
# 1024-cylinder limit that period boot loaders care about.
set -euo pipefail
source "$(dirname "$0")/common.sh"

mkdir -p "$IMAGES"
if [ -e "$DISK" ]; then
  echo "$DISK already exists; delete it first if you really want a fresh disk." >&2
  exit 1
fi

# A wholly blank disk will not do: the installer's cfdisk stops with "FATAL
# ERROR: Bad signature on partition table". Give the disk an empty partition
# table carrying the two signature bytes (55 AA at offset 510), as a disk
# fresh from a PC vendor would have had.
raw="$DISK.raw"
truncate -s 6G "$raw"
printf '\x55\xaa' | dd of="$raw" bs=1 seek=510 conv=notrunc status=none
qemu-img convert -f raw -O qcow2 "$raw" "$DISK"
rm -f "$raw"
echo "wrote $DISK"
