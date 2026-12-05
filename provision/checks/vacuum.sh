# The test database is vacuumed every hour and at every boot, and a vacuum
# of it works now. Run as root.
set -e
grep "^[0-9][0-9]* \* \* \* \* postgres .*openpress_test.*vacuum.*grep -v \"^DEBUG:\"" /etc/cron.d/openpress-vacuum >/dev/null
test -x /etc/init.d/openpress-vacuum
ls /etc/rc2.d | grep "^S[0-9][0-9]openpress-vacuum$" >/dev/null
su postgres -c "psql -q -d openpress_test -c vacuum" >/dev/null
