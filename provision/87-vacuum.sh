describe="Vacuum the test database at every boot, and not from cron: PostgreSQL 6.5 never does so by itself, and a vacuum that meets a running test wrecks the database"

# Every test of Open Press makes its tables in openpress_test and drops
# them again. PostgreSQL 6.5 keeps the dead rows of its system tables until
# a VACUUM, so the catalogue grows without end and every statement that
# reads it slows: on 5 December 2026 the database held 280 MB for 47
# tables, and a build of openpress took four minutes; vacuumed, 82 seconds.
#
# Potato's package vacuums every database at four in the morning
# (/etc/cron.d/postgresql). This machine is switched off at night, so that
# never happens. Hence a vacuum of the test database shortly after the
# machine starts.
#
# Until 10 December 2026 there was an hourly one from cron as well
# (/etc/cron.d/openpress-vacuum, minute 37). That day it met a test that
# was making a table: pg_relcheck lost the table's constraints
# ("RelCheckFetch: 2 record not found"), the table could be neither read
# nor dropped, and every later test failed until the database was dropped
# and created. 6.5's VACUUM is not safe beside CREATE TABLE in another
# backend. The test database is now dropped and created before a whole
# build, which does what the hourly vacuum was for, so the cron line is
# removed and this step takes it away from a machine that has it.

verify() {
  guest_root --via telnet --timeout 300 "$(cat provision/checks/vacuum.sh)"
}

apply() {
  guest_root --timeout 600 '
    set -e
    PATH=/sbin:/usr/sbin:$PATH
    rm -f /etc/cron.d/openpress-vacuum
    cat > /etc/init.d/openpress-vacuum <<"SCRIPT"
#!/bin/sh
# Vacuum the test database of Open Press once the machine is up
# (provisioning step 87-vacuum). The postmaster may not take connections
# yet, so wait for it, in the background.
case "$1" in
  start)
    (
      i=0
      while [ $i -lt 60 ]; do
        su postgres -c "psql -q -d openpress_test -c vacuum" >/dev/null 2>&1 && exit 0
        i=`expr $i + 1`
        sleep 5
      done
    ) &
    ;;
  stop|restart|reload|force-reload)
    ;;
  *)
    echo "Usage: /etc/init.d/openpress-vacuum start" >&2
    exit 1
    ;;
esac
exit 0
SCRIPT
    chmod 755 /etc/init.d/openpress-vacuum
    ls /etc/rc2.d | grep "openpress-vacuum" >/dev/null || update-rc.d openpress-vacuum start 92 2 3 4 5 . >/dev/null
    su postgres -c "psql -q -d openpress_test -c vacuum" >/dev/null'
}
