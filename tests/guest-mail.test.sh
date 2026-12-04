#!/usr/bin/env bash
# Acceptance tests for scripts/guest-mail, which shows on the host the mail
# the guest has kept instead of sending. They need a running guest with
# Postfix (step 86), and leave one more message in /var/mail/kept.
set -u
cd "$(dirname "$0")/.."
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }

mark="trial-$$-$(date +%s)"
scripts/guest-run --via telnet "printf 'From: Open Press <press@openpress.example.org>\nTo: =?ISO-8859-1?Q?Zo=EB?= <reader@example.invalid>\nSubject: $mark\nMIME-Version: 1.0\nContent-Type: text/plain; charset=ISO-8859-1\nContent-Transfer-Encoding: quoted-printable\n\nDear Zo=EB,\n\nFollow this link:\n\nhttp://127.0.0.1:8080/confirm/$mark\n' | /usr/sbin/sendmail -f press@openpress.example.org reader@example.invalid; sleep 4" >/dev/null

out="$(scripts/guest-mail)"; status=$?
last="$(echo "$out" | tail -1)"
if [ "$status" = 0 ] && echo "$last" | grep -q "reader@example.invalid" && echo "$last" | grep -q "$mark" && echo "$last" | grep -Eq '^ *[0-9]+ '; then
  ok "with no argument, the kept messages are listed, one numbered line each, the newest last"
else bad "with no argument, the kept messages are listed, one numbered line each, the newest last" "status $status, last line $(printf %q "$last")"; fi

out="$(scripts/guest-mail last)"; status=$?
if [ "$status" = 0 ] && echo "$out" | grep -q "^Subject: $mark\$" && echo "$out" | grep -q "^To: Zoë <reader@example.invalid>\$" && echo "$out" | grep -q "^Dear Zoë,\$" && echo "$out" | grep -q "^http://127.0.0.1:8080/confirm/$mark\$"; then
  ok "'last' shows the newest message, its headers and text decoded"
else bad "'last' shows the newest message, its headers and text decoded" "status $status, output $(printf %q "$out")"; fi

number="$(echo "$last" | awk '{print $1}')"
if [ "$(scripts/guest-mail "$number")" = "$out" ]; then
  ok "a message is shown by its number in the list"
else bad "a message is shown by its number in the list" "number $number"; fi

out="$(scripts/guest-mail 99999 2>&1)"; status=$?
if [ "$status" = 1 ] && echo "$out" | grep -q "no message 99999"; then
  ok "a number with no message is an error"
else bad "a number with no message is an error" "status $status, output $(printf %q "$out")"; fi

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
