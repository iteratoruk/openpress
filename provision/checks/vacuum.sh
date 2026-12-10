# The test database is vacuumed at every boot and never from cron, and a
# vacuum of it works now. Run as root, and not while tests are running.
set -e
test ! -e /etc/cron.d/openpress-vacuum
test -x /etc/init.d/openpress-vacuum
ls /etc/rc2.d | grep "^S[0-9][0-9]openpress-vacuum$" >/dev/null
su postgres -c "psql -q -d openpress_test -c vacuum" >/dev/null
