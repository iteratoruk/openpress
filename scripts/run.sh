#!/usr/bin/env bash
# Boot the installed system from its hard disk.
#
#   scripts/run.sh                  with a window showing the guest's screen
#   scripts/run.sh -display none    headless; reach it through the ports below
#
# Host ports (bound to localhost only; never expose a 1999 system to a network):
#   2300  the guest's first serial port, as a telnet server provided by QEMU
#   2301  the QEMU monitor, as a telnet server ("quit" stops the machine)
#   2323  guest port 23   (telnetd, once installed)
#   2401  guest port 2401 (CVS pserver, once configured)
#   8080  guest port 80   (Apache, once installed)
set -euo pipefail
source "$(dirname "$0")/common.sh"

exec "$QEMU" -M pc -accel "$ACCEL" -cpu pentium3 -m "$MEM" \
  -drive file="$DISK",format=qcow2,if=ide,index=0,media=disk \
  -drive file="$ISO",format=raw,if=ide,index=2,media=cdrom,readonly=on \
  -boot c \
  -serial telnet:127.0.0.1:2300,server,nowait \
  -monitor telnet:127.0.0.1:2301,server,nowait \
  -netdev user,id=n0,hostfwd=tcp:127.0.0.1:2323-:23,hostfwd=tcp:127.0.0.1:2401-:2401,hostfwd=tcp:127.0.0.1:8080-:80 \
  -device "$NIC",netdev=n0 \
  "$@"
