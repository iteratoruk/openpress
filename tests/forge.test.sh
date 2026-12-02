#!/usr/bin/env bash
# Acceptance tests for the source workflow: the CVS server in the guest,
# scripts/guest-put, scripts/forge-push and scripts/forge-mirror.
#
# Needs a running, fully provisioned guest. Works on a scratch copy of the
# forge directory, so forge/ itself is not touched; a trial module is put in
# the guest's repository and removed again.
set -u
cd "$(dirname "$0")/.."
export FORGE="$(mktemp -d)"
trap 'rm -rf "$FORGE"' EXIT
mkdir -p "$FORGE/work" "$FORGE/cvsroot"
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }
expect() {  # NAME COMMAND...   passes if the command succeeds
  local name="$1" out; shift
  if out="$("$@" 2>&1)"; then ok "$name"; else bad "$name" "$(echo "$out" | tail -2)"; fi
}
refute() {  # NAME COMMAND...   passes if the command fails
  local name="$1" out; shift
  if out="$("$@" 2>&1)"; then bad "$name" "it succeeded"; else ok "$name"; fi
}
guest() { scripts/guest-run --via telnet "$@"; }

# The CVS server.
expect "miles can read the repository on the dev server" \
  guest 'cvs -d /var/lib/cvs checkout -p CVSROOT/modules >/dev/null 2>&1'
answer="$(python3 -c '
import socket
s = socket.create_connection(("127.0.0.1", 2401), timeout=20)
s.sendall(b"BEGIN AUTH REQUEST\n/var/lib/cvs\nmiles\nAnot-the-password\nEND AUTH REQUEST\n")
print(s.recv(100).decode("latin-1").strip())' 2>&1)"
if [ "$answer" = "I HATE YOU" ]; then ok "the pserver answers on host port 2401 and refuses a wrong password"
else bad "the pserver answers on host port 2401 and refuses a wrong password" "it said: $answer"; fi

# Sending one file.
head -c 300000 /dev/urandom > "$FORGE/blob"
sum="$(md5sum < "$FORGE/blob" | cut -c1-32)"
expect "guest-put sends a file" scripts/guest-put "$FORGE/blob" /tmp/forge-test-blob
expect "the file arrives byte for byte" guest "test \"\`md5sum < /tmp/forge-test-blob | cut -c1-32\`\" = $sum; s=\$?; rm -f /tmp/forge-test-blob; exit \$s"

# Pushing the working copy to the build tree.
mkdir -p "$FORGE/work/zz-trial/src/CVS"
echo "first"  > "$FORGE/work/zz-trial/src/One.java"
echo "second" > "$FORGE/work/zz-trial/src/Two.java"
echo "admin"  > "$FORGE/work/zz-trial/src/CVS/Entries"
expect "forge-push succeeds" scripts/forge-push
expect "pushed files are in the build tree"      guest 'test "`cat work/zz-trial/src/One.java`" = first && test -f work/zz-trial/src/Two.java'
refute "CVS administrative files are not pushed" guest 'test -e work/zz-trial/src/CVS'
rm "$FORGE/work/zz-trial/src/Two.java"; echo "changed" > "$FORGE/work/zz-trial/src/One.java"
scripts/forge-push >/dev/null 2>&1
expect "a changed file is changed in the build tree" guest 'test "`cat work/zz-trial/src/One.java`" = changed'
refute "a deleted file is gone from the build tree"  guest 'test -e work/zz-trial/src/Two.java'
rm -rf "$FORGE/work/zz-trial"; scripts/forge-push >/dev/null 2>&1

# Mirroring the repository.
guest 'rm -rf /tmp/zz && mkdir /tmp/zz && cd /tmp/zz && echo hello > hello.txt &&
       cvs -Q -d /var/lib/cvs import -m "Trial import." zz-trial trial start; cd /; rm -rf /tmp/zz' >/dev/null 2>&1
expect "forge-mirror succeeds" scripts/forge-mirror
expect "a committed file's history is in the mirror" test -f "$FORGE/cvsroot/zz-trial/hello.txt,v"
expect "the mirror holds the administrative files"   test -f "$FORGE/cvsroot/CVSROOT/modules,v"
refute "lock files are not mirrored" sh -c "find '$FORGE/cvsroot' -name '#cvs.*' | grep -q ."
guest 'rm -rf /var/lib/cvs/zz-trial' >/dev/null 2>&1
scripts/forge-mirror >/dev/null 2>&1
refute "what is gone from the repository is gone from the mirror" test -e "$FORGE/cvsroot/zz-trial"

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
