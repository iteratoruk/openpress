describe="Vacuum the test database every hour and at every boot: PostgreSQL 6.5 never does so by itself, and the tests make and drop tables all day"

# Every test of Open Press makes its tables in openpress_test and drops
# them again. PostgreSQL 6.5 keeps the dead rows of its system tables until
# a VACUUM, so the catalogue grows without end and every statement that
# reads it slows: on 5 December 2026 the database held 280 MB for 47
# tables, and a build of openpress took four minutes; vacuumed, 82 seconds.
#
# Potato's package vacuums every database at four in the morning
# (/etc/cron.d/postgresql). This machine is switched off at night, so that
# never happens. Hence an hourly vacuum of the test database while the
# machine is up, and one shortly after it starts.

verify() {
  guest_root --via telnet --timeout 300 "$(cat provision/checks/vacuum.sh)"
}

apply() {
  guest_root --timeout 600 '
    set -e
    PATH=/sbin:/usr/sbin:$PATH
    cat > /etc/cron.d/openpress-vacuum <<"CRON"
# The test database of Open Press, vacuumed every hour (provisioning step
# 87-vacuum). VACUUM reports each table as DEBUG even with -q; those lines
# are dropped, so that cron mails postgres only what went wrong.
37 * * * * postgres psql -q -d openpress_test -c vacuum 2>&1 | grep -v "^DEBUG:"
CRON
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
