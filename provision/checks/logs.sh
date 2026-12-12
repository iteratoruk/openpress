# Run in the guest as root. Passes when the logs that no package turns
# over are turned over each week: PostgreSQL's, Tomcat's, mod_jserv's and
# the file of kept mail are named in /etc/cron.weekly/local-logs, and that script,
# tried on a file of its own, copies a log and empties it in place,
# keeps four old ones with all but the newest compressed, and leaves an
# empty log alone.
set -e
s=/etc/cron.weekly/local-logs
test -x $s || { echo "nothing turns over the logs that no package does"; exit 1; }
for f in /var/log/postgres.log /var/log/tomcat/tomcat.log /var/log/apache/mod_jserv.log /var/mail/kept; do
  grep "^turn $f\$" $s >/dev/null || { echo "$f is not turned over"; exit 1; }
done
d=/tmp/turn.$$
rm -rf $d
mkdir $d
echo one > $d/a.log
$s $d/a.log
test ! -s $d/a.log || { echo "a log turned over was not emptied"; exit 1; }
test -f $d/a.log || { echo "a log turned over was moved, not emptied"; exit 1; }
test "`cat $d/a.log.0`" = one || { echo "what a log held was not kept"; exit 1; }
echo two >> $d/a.log
$s $d/a.log
test "`cat $d/a.log.0`" = two || { echo "the second turn kept the wrong thing"; exit 1; }
test "`zcat $d/a.log.1.gz`" = one || { echo "the older log was not compressed"; exit 1; }
for n in 3 4 5 6; do
  echo $n >> $d/a.log
  $s $d/a.log
done
test -f $d/a.log.3.gz || { echo "four old logs are not kept"; exit 1; }
test ! -f $d/a.log.4.gz || { echo "more than four old logs are kept"; exit 1; }
$s $d/a.log
test "`cat $d/a.log.0`" = 6 || { echo "an empty log was turned over"; exit 1; }
rm -rf $d
