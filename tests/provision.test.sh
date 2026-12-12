#!/usr/bin/env bash
# Acceptance test for scripts/provision.sh: from the golden image to a
# fully provisioned machine, on a scratch copy of the disk.
#
# Needs images/potato-base.qcow2, dist/jdk (scripts/fetch-jdk.sh),
# dist/junit (scripts/fetch-junit.sh), a mirror in
# forge/cvsroot, and no guest running. Takes several minutes. The scratch disk,
# images/provision-test.qcow2, is kept only if a check fails.
set -u
cd "$(dirname "$0")/.."
export DISK="$PWD/images/provision-test.qcow2"
export JDK_LICENCE=accept
pass=0; fail=0
ok()  { pass=$((pass+1)); echo "ok    $1"; }
bad() { fail=$((fail+1)); echo "FAIL  $1"; echo "      $2"; }
in_guest() { scripts/guest-run "$@"; }

if (exec 3<>/dev/tcp/127.0.0.1/2301) 2>/dev/null; then
  echo "A guest is already running; stop it first." >&2; exit 2
fi
cp images/potato-base.qcow2 "$DISK" || exit 2

out="$(scripts/provision.sh 2>&1)"; status=$?
if [ "$status" = 0 ]; then ok "provisioning the golden image succeeds"
else bad "provisioning the golden image succeeds" "status $status: $(echo "$out" | tail -25)"; fi
echo "$out" | grep -E "^(built|installed) in " | sed "s/^/      /"

if (exec 3<>/dev/tcp/127.0.0.1/2301) 2>/dev/null; then
  bad "the guest is stopped again afterwards, since provisioning started it" "QEMU still running"
else ok "the guest is stopped again afterwards, since provisioning started it"; fi

scripts/run.sh -display none >/dev/null 2>&1 &
for i in $(seq 1 30); do in_guest true >/dev/null 2>&1 && break; sleep 5; done

check() {  # NAME COMMAND...
  local name="$1"; shift
  if out="$(in_guest "$@" 2>&1)"; then ok "$name"; else bad "$name" "$(echo "$out" | tail -2)"; fi
}
check "kernel messages go to the serial line"   'grep -q "console=ttyS0" /proc/cmdline'
check "the guest can be reached through telnetd" --via telnet 'true'
check "no package is behind the archive"        --root 'apt-get -s upgrade | grep -q "^0 packages upgraded"'
check "a C program can be built with make"      'cd /tmp && printf "int main(){return 0;}\n" > t.c && make t >/dev/null && ./t'
check "python and cvs are present"              'python -c "print 1" >/dev/null && cvs --version >/dev/null'
check "the Java 2 SDK answers as 1.2.2"         'java -version 2>&1 | grep -q "1\.2\.2"'
check "JUnit passes the tests that come with it" 'java -classpath /usr/local/junit2/junit.jar:/usr/local/junit2 junit.textui.TestRunner junit.tests.AllTests 2>&1 | grep "^OK" >/dev/null'
check "PostgreSQL answers the user openpress over TCP in both databases" 'for d in openpress openpress_test; do PGUSER=openpress PGHOST=127.0.0.1 psql -q -t -d $d -c "select 6*7" | grep 42 >/dev/null || exit 1; done'
check "dates come out of PostgreSQL year-month-day" 'PGUSER=openpress PGHOST=127.0.0.1 psql -q -t -d openpress_test -c "select date_trunc('"'"'day'"'"', '"'"'31 Jan 2000'"'"'::datetime)" | grep "2000-01-31" >/dev/null'
check "the postmaster writes to its log and not to the console" --root --via telnet --timeout 120 "$(cat provision/checks/postgres-log.sh)"
check "a Java program reaches PostgreSQL through the JDBC 2 driver" --via telnet --timeout 900 "$(cat provision/checks/jdbc.sh)"
check "syslogd keeps a datagram of facility local0" --root --via telnet "$(cat provision/checks/syslog.sh)"
check "Apache 1.3.9 serves a page"               --via telnet 'python -c "
import urllib, sys
sys.exit(urllib.urlopen(\"http://127.0.0.1/\").info().getheader(\"Server\", \"\")[:12] != \"Apache/1.3.9\")"'
check "a servlet in Tomcat answers through Apache" --via telnet --timeout 300 "$(cat provision/checks/tomcat.sh)"
check "Tomcat gives a servlet mapped to /* its requests" --via telnet --timeout 300 "$(cat provision/checks/tomcat-mapping.sh)"
check "headers, cookies and posted forms reach Tomcat through Apache" --via telnet --timeout 300 "$(cat provision/checks/tomcat-ajp.sh)"
check "the disk is driven by DMA, and will be after a boot" --root --via telnet --timeout 120 "$(cat provision/checks/disk-dma.sh)"
check "cron is running" --via telnet 'test -x /usr/sbin/cron && ps ax | grep "[/]usr/sbin/cron" >/dev/null'
check "the test database is vacuumed at every boot and not from cron" --root --via telnet --timeout 300 "$(cat provision/checks/vacuum.sh)"
check "Postfix keeps mail for outside addresses and can send nothing" --root --via telnet --timeout 120 "$(cat provision/checks/postfix.sh)"
check "Lynx, nsgmls with the HTML 4.01 DTDs and mutt are installed" --via telnet --timeout 120 "$(cat provision/checks/readers.sh)"
check "ht://Dig digs two pages and htsearch answers as a program" --via telnet --timeout 300 "$(cat provision/checks/htdig.sh)"
check "the logs that no package turns over are turned over each week" --root --via telnet --timeout 120 "$(cat provision/checks/logs.sh)"
check "logcheck mails root what is unusual in the system log, and Postfix logs no warning of its own for it" --root --via telnet --timeout 120 "$(cat provision/checks/logcheck.sh)"
check "Open Press answers through Apache, with sessions and its registration form, and sends its letters" --root --via telnet --timeout 300 "$(cat provision/checks/openpress.sh)"
want="$(md5sum < forge/cvsroot/CVSROOT/modules,v | cut -c1-32)"
check "the CVS repository is restored from the mirror" "test \"\`md5sum < /var/lib/cvs/CVSROOT/modules,v | cut -c1-32\`\" = $want"
check "the restored repository can be read"     'cvs -d /var/lib/cvs checkout -p CVSROOT/modules >/dev/null 2>&1'

out="$(scripts/provision.sh 2>&1)"; status=$?
if [ "$status" = 0 ] && ! echo "$out" | grep -q '^applying'; then ok "a second run finds nothing left to do"
else bad "a second run finds nothing left to do" "status $status: $(echo "$out" | grep '^applying' | head -3)"; fi

if (exec 3<>/dev/tcp/127.0.0.1/2301) 2>/dev/null; then ok "a guest that was already running is left running"
else bad "a guest that was already running is left running" "QEMU stopped"; fi

scripts/stop.sh >/dev/null 2>&1 || bad "the provisioned guest shuts down cleanly" "stop.sh failed"

# Keep the scratch disk only when there is something to look into.
[ "$fail" = 0 ] && rm -f "$DISK"

echo; echo "$pass passed, $fail failed"
[ "$fail" = 0 ]
