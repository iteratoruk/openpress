#!/usr/bin/env bash
# Acceptance test for scripts/stop.sh. It needs a running guest, and it
# stops it: start the guest again afterwards.
set -u
cd "$(dirname "$0")/.."
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }

out="$(scripts/stop.sh 2>&1)"; status=$?
if [ "$status" = 0 ]; then ok "stopping a running guest succeeds"
else bad "stopping a running guest succeeds" "status $status: $(echo "$out" | tail -3)"; fi

if echo "$out" | grep -q 'Power down\.'; then ok "the guest's last message was seen before QEMU was told to quit"
else bad "the guest's last message was seen before QEMU was told to quit" "$(echo "$out" | tail -3)"; fi

sleep 1
if ! (exec 3<>/dev/tcp/127.0.0.1/2301) 2>/dev/null; then ok "QEMU is no longer running"
else bad "QEMU is no longer running" "the monitor port still answers"; fi

if qemu-img check images/potato.qcow2 >/dev/null 2>&1; then ok "the disk image is consistent"
else bad "the disk image is consistent" "qemu-img check failed"; fi

out="$(scripts/stop.sh 2>&1)"; status=$?
if [ "$status" != 0 ]; then ok "stopping when nothing is running is reported as a failure"
else bad "stopping when nothing is running is reported as a failure" "status 0"; fi

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
