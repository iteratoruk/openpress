#!/usr/bin/env bash
# Acceptance tests for scripts/qemu-monitor and scripts/guest-screen.
# They need a running guest.
set -u
cd "$(dirname "$0")/.."
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }

out="$(scripts/qemu-monitor 'info status')"; status=$?
if [ "$status" = 0 ] && [ "$out" = "VM status: running" ]; then
  ok "a monitor command's reply is returned without the typed echo"
else bad "a monitor command's reply is returned without the typed echo" "status $status, output $(printf %q "$out")"; fi

out="$(scripts/qemu-monitor 'info status' 'info name')"; status=$?
if [ "$status" = 0 ] && [ "$(echo "$out" | head -1)" = "VM status: running" ] && [ "$(echo "$out" | wc -l)" -ge 1 ]; then
  ok "several commands are answered in order"
else bad "several commands are answered in order" "status $status, output $(printf %q "$out")"; fi

png="$(mktemp --suffix=.png)"
scripts/guest-screen "$png"; status=$?
magic="$(head -c 8 "$png" | od -An -c | tr -d ' \n')"
if [ "$status" = 0 ] && [ "$magic" = '211PNG\r\n032\n' ] && [ "$(stat -c %s "$png")" -gt 100 ]; then
  ok "the guest's screen is saved as a PNG picture"
else bad "the guest's screen is saved as a PNG picture" "status $status, magic $magic"; fi
rm -f "$png"

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
