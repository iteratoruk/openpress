#!/usr/bin/env bash
# Acceptance tests for scripts/guest-run. They need a running guest.
#
#   tests/guest-run.test.sh            through the serial console (port 2300)
#   tests/guest-run.test.sh telnet     through the guest's telnetd (port 2323)
#
# Each case states what a caller on the host observes: the text the command
# wrote, and its exit status. Nothing here looks inside the helper.
set -u
cd "$(dirname "$0")/.."
VIA="${1:-serial}"
RUN=(scripts/guest-run --via "$VIA")
pass=0; fail=0

# check NAME EXPECTED_STATUS EXPECTED_OUTPUT guest-run-arguments...
check() {
  local name="$1" want_status="$2" want_out="$3"; shift 3
  local out status
  # The x keeps a trailing newline that $(...) would otherwise strip.
  out="$("${RUN[@]}" "$@"; s=$?; printf x; exit $s)"; status=$?
  out="${out%x}"
  if [ "$status" = "$want_status" ] && [ "$out" = "$want_out" ]; then
    pass=$((pass+1)); echo "ok    $name"
  else
    fail=$((fail+1)); echo "FAIL  $name"
    echo "      status: wanted $want_status, got $status"
    printf '      output: wanted %q\n              got    %q\n' "$want_out" "$out"
  fi
}

check "output of a command is returned"        0 $'hello\n'          'echo hello'
check "a failing command's status is returned" 1 ''                  'false'
check "an arbitrary status is returned"        3 ''                  'exit 3'
check "status comes with output"               7 $'before\n'         'echo before; exit 7'
check "the command is not echoed back"         0 $'a  b\nc\n'        'echo "a  b"; echo c'
check "quoting reaches the guest intact"       0 $'single double /home/miles $x `y` \\ !\n' \
      "echo 'single' \"double\" \$HOME '\$x \`y\` \\ !'"
check "a script of several lines runs"         0 $'1\n2\n3\n'        $'for i in 1 2 3\ndo\n  echo $i\ndone'
check "output without a final newline"         0 'abc'               'printf abc'
check "empty lines are kept"                   0 $'\na\n\n\nb\n\n'   'echo; echo a; echo; echo; echo b; echo'
check "standard error is part of the output"   0 $'oops\n'           'echo oops >&2'
check "output that looks like a prompt"        0 $'login: \nmiles@openpress:~$ \nPassword: \n' \
      'echo "login: "; echo "miles@openpress:~\$ "; echo "Password: "'
check "a command that reads its input ends"    0 ''                  'cat'
check "runs as miles in miles's home"          0 $'miles\n/home/miles\n' 'whoami; pwd'
check "runs as root when asked"                0 $'root\n'           --root 'whoami'
check "root status is returned"                4 $'r\n'              --root 'echo r; exit 4'
check "the next run is an ordinary user again" 0 $'miles\n'          'whoami'
check "long output arrives whole"              0 "$(seq 1 3000)"$'\n' \
      'i=1; while [ $i -le 3000 ]; do echo $i; i=$(($i+1)); done'
check "a long script arrives whole"            0 $'400\n' \
      "$(for i in $(seq 1 400); do echo "v$i=$i # padding padding padding padding padding"; done; echo 'echo $v400')"
check "a command that overruns is reported"    124 $'started\n'      --timeout 5 'echo started; sleep 60'
check "the guest is usable after an overrun"   0 $'still here\n'     'echo still here'
check "an overrunning command was stopped"     1 ''                  'ps ax | grep "[s]leep 60"'

echo
echo "$pass passed, $fail failed (via $VIA)"
[ "$fail" = 0 ]
