#!/usr/bin/env bash
# The guest's fetch of a file from outside (provision/fetch.sh) must outlast
# a far end that refuses for a moment, and must still fail when the far end
# stays away. On 13 December 2026 the rebuild from the golden image failed
# because the Debian archive refused one connection.
#
# Needs a running guest. Takes about three minutes.
set -u
cd "$(dirname "$0")/.."
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }

PORT=8765
dir="$(mktemp -d)"; echo "forty-two" > "$dir/file.txt"
server=
trap '[ -n "$server" ] && kill "$server" 2>/dev/null; rm -rf "$dir"' EXIT

# Nothing listens on the port yet, so the guest is refused; a server
# begins 45 seconds from now.
( sleep 45; cd "$dir" && exec python3 -m http.server "$PORT" --bind 127.0.0.1 >/dev/null 2>&1 ) &
server=$!
out="$(scripts/guest-run --via telnet --timeout 400 "
$(cat provision/fetch.sh)
cd /tmp && rm -f fetched.txt
fetch http://10.0.2.2:$PORT/file.txt fetched.txt 2>/dev/null && cat fetched.txt
rm -f fetched.txt" 2>&1)"
if [ "$out" = "forty-two" ]; then ok "a file is fetched though the far end refused at first"
else bad "a file is fetched though the far end refused at first" "$(echo "$out" | tail -2)"; fi
kill "$server" 2>/dev/null; wait "$server" 2>/dev/null; server=

# Nothing will ever listen now.
out="$(scripts/guest-run --via telnet --timeout 400 "
$(cat provision/fetch.sh)
cd /tmp
if fetch http://10.0.2.2:$PORT/file.txt fetched.txt 2>/dev/null; then echo fetched; else echo gave up; fi
rm -f fetched.txt" 2>&1)"
if [ "$out" = "gave up" ]; then ok "a far end that stays away fails the fetch in the end"
else bad "a far end that stays away fails the fetch in the end" "$(echo "$out" | tail -2)"; fi

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
