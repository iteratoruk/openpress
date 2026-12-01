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
qemu-img create -f qcow2 "$DISK" 6G
