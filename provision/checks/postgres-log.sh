# The postmaster and its backends write their messages to
# /var/log/postgres.log and not to the console, which on this machine is
# the serial line that guest-run types on. A statement that fails by a
# name of its own must be found in the log. Run as root.
set -e
grep "^PGDEBUG=0" /etc/postgresql/postmaster.init >/dev/null || { echo "postmaster.init sets no PGDEBUG"; exit 1; }
mark=no_such_function_$$
PGUSER=openpress PGHOST=127.0.0.1 psql -q -d openpress_test -c "select $mark()" >/dev/null 2>&1 || true
sleep 1
grep "$mark" /var/log/postgres.log >/dev/null || { echo "the backend's message is not in /var/log/postgres.log"; exit 1; }
