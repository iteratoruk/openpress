# Run in the guest as root. Passes when logcheck is installed with a
# "mail" to write with, is run by cron each hour and writes to root; and
# when, run now, it mails an error sent to the system log as Open Press
# sends them (local0) and passes over the line of a night's copy that
# was made.
set -e
dpkg -s logcheck 2>/dev/null | grep "^Status: install ok installed" >/dev/null || { echo "logcheck is not installed"; exit 1; }
test -x /usr/bin/mail || { echo "there is no mail command for logcheck to write with"; exit 1; }
grep "/usr/sbin/logcheck.sh" /etc/cron.d/logcheck >/dev/null || { echo "cron does not run logcheck"; exit 1; }
grep "^SENDMAILTO=root" /etc/logcheck/logcheck.conf >/dev/null || { echo "logcheck does not write to root"; exit 1; }
grep "^openpress-backup: done:" /etc/logcheck/logcheck.ignore >/dev/null || { echo "logcheck is not told to pass over a copy that was made"; exit 1; }
grep "typeset-as" /etc/logcheck/logcheck.ignore >/dev/null || { echo "logcheck is not told to pass over the typesetting of a paper"; exit 1; }
grep "miles-root" /etc/logcheck/logcheck.ignore >/dev/null || { echo "logcheck is not told to pass over this reconstruction's own logging in"; exit 1; }
test "`postconf biff 2>/dev/null`" = "biff = no" || { echo "Postfix still tells a biff service that is not there, and logs that it could not"; exit 1; }
mark=check$$
logger -p local0.err -t openpress-check "something is wrong, $mark"
logger -p local0.info -t openpress-backup "done: a copy, $mark"
sleep 2
/usr/sbin/logcheck.sh
n=0
until grep "something is wrong, $mark" /var/mail/miles >/dev/null 2>&1; do
  n=`expr $n + 1`
  test $n -lt 20 || { echo "an error in the system log did not reach root's mail"; exit 1; }
  sleep 1
done
if grep "a copy, $mark" /var/mail/miles >/dev/null; then
  echo "logcheck mailed a line it is told to pass over"; exit 1
fi
sleep 3
if tail -5 /var/log/mail.log | grep "biff_notify" >/dev/null; then
  echo "delivering logcheck's letter made Postfix log a warning of its own"; exit 1
fi
