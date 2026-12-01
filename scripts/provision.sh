#!/usr/bin/env bash
# Bring the guest from the freshly installed base system to the current
# state of the project, one step at a time.
#
#   scripts/provision.sh           apply every step that is not yet in place
#   scripts/provision.sh --list    say what the steps are and stop
#
# The steps are the files in provision/, taken in the order of their numbers.
# Each one says what it is for, how to tell whether it is already in place,
# and how to put it in place. A step that is in place is skipped, so running
# this again after adding a step applies only the new one, and running it on
# a finished machine changes nothing.
#
# If no guest is running, this starts one headless on $DISK (default
# images/potato.qcow2) and shuts it down again at the end. A guest that is
# already running is used and left running.
set -euo pipefail
source "$(dirname "$0")/common.sh"
cd "$ROOT"

# What a step may use.
guest()      { scripts/guest-run "$@"; }            # as miles
guest_root() { scripts/guest-run --root "$@"; }     # as root
wait_for_guest() {                                  # after a start or a reboot
  local i
  for i in $(seq 1 40); do
    guest --timeout 20 true >/dev/null 2>&1 && return 0
    sleep 5
  done
  echo "the guest did not come up" >&2; return 1
}
running() { (exec 3<>/dev/tcp/127.0.0.1/2301) 2>/dev/null; }

if [ "${1:-}" = "--list" ]; then
  for step in provision/[0-9]*.sh; do
    ( source "$step"; printf '%-22s %s\n' "$(basename "$step" .sh)" "$describe" )
  done
  exit 0
fi

started=no
if ! running; then
  [ -f "$DISK" ] || { echo "No disk at $DISK. See README.md for the base install." >&2; exit 1; }
  echo "starting the guest on $DISK"
  scripts/run.sh -display none >/dev/null 2>&1 &
  started=yes
fi
wait_for_guest

for step in provision/[0-9]*.sh; do
  name="$(basename "$step" .sh)"
  unset -f verify apply; describe=
  source "$step"
  if verify >/dev/null 2>&1; then
    echo "in place  $name"
    continue
  fi
  echo "applying  $name: $describe"
  apply
  if ! verify; then
    echo "FAILED    $name: applied, but its check does not pass" >&2
    exit 1
  fi
  echo "done      $name"
done

if [ "$started" = yes ]; then
  echo "stopping the guest"
  scripts/stop.sh >/dev/null
fi
