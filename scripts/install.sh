#!/usr/bin/env bash
# Boot the real potato installer with the blank hard disk as /dev/hda and the
# installer files on a CD at /dev/hdc.
#
#   scripts/install.sh            boot the 1.44 MB rescue floppy, then swap
#                                 in the root floppy when asked
#   scripts/install.sh --direct   experimental: hand the kernel and the root
#                                 image straight to QEMU, with no floppies
#
# The QEMU monitor is on this terminal: type monitor commands at "(qemu)".
set -euo pipefail
source "$(dirname "$0")/common.sh"

RESCUE="$DIST/images-1.44/$FLAVOUR/rescue.bin"
ROOTFD="$DIST/images-1.44/$FLAVOUR/root.bin"
KERNEL="$DIST/$FLAVOUR/linux"

COMMON=(-M pc -cpu pentium3 -m "$MEM"
  -drive "file=$DISK,format=qcow2,if=ide,index=0,media=disk"
  -drive "file=$ISO,format=raw,if=ide,index=2,media=cdrom,readonly=on"
  -netdev user,id=n0 -device "$NIC,netdev=n0"
  -monitor stdio)

if [ "${1:-}" = "--direct" ]; then
  # Kernel arguments as Debian's own install.bat is believed to pass them;
  # check dist/current/compact/install.bat and adjust if it differs.
  exec "$QEMU" "${COMMON[@]}" \
    -kernel "$KERNEL" -initrd "$ROOTFD" -append "root=/dev/ram"
fi

cat <<MSG

Press Enter at the "boot:" prompt in the QEMU window.
When the installer asks for the root disk, type this here, then press
Enter in the QEMU window:

  change floppy0 $ROOTFD

MSG
exec "$QEMU" "${COMMON[@]}" \
  -drive "file=$RESCUE,format=raw,if=floppy,index=0,readonly=on" \
  -boot a
