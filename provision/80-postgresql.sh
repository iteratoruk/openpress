describe="Install PostgreSQL 6.5.3 from potato, listening on TCP, with the user openpress and the databases openpress and openpress_test"

verify() {
  guest --via telnet '
    for d in openpress openpress_test; do
      PGUSER=openpress PGHOST=127.0.0.1 psql -q -t -d $d -c "select 6*7" 2>/dev/null |
        grep 42 >/dev/null || exit 1
    done'
}

apply() {
  # The package's install script asks two questions on its standard input:
  # the default character encoding, then the date style. apt-get does not
  # pass its own standard input on, so under apt-get the script reads
  # nothing and fails; that failure is expected and let through, and the
  # package is then configured by dpkg with the answers on its input.
  guest_root --timeout 1800 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    if ! dpkg -s postgresql 2>/dev/null | grep "^Status: install ok installed" >/dev/null; then
      apt-get -y install postgresql </dev/null || true
      printf "SQL_ASCII\nISO\n" | dpkg --configure postgresql
    fi'

  # The JDBC driver speaks TCP only. pg_hba.conf as shipped already trusts
  # the local socket and 127.0.0.1 and nothing else.
  guest_root '
    set -e
    f=/etc/postgresql/postmaster.init
    if ! grep "^PGALLOWTCPIP=yes" $f >/dev/null; then
      test -f $f.orig || cp -p $f $f.orig
      echo "PGALLOWTCPIP=yes" >> $f
      /etc/init.d/postgresql restart
      sleep 5
    fi'

  guest_root "$(cat <<'SCRIPT'
    set -e
    cd /tmp
    # In 6.5 the password is a name, not a string, and "password" is a
    # reserved word, so it goes in double quotes.
    su postgres -c 'psql -q -t -d template1 -c "select usename from pg_user"' | grep openpress >/dev/null ||
      su postgres -c 'psql -q -d template1 -c "CREATE USER openpress WITH PASSWORD \"password\" CREATEDB NOCREATEUSER"'
    for d in openpress openpress_test; do
      su postgres -c 'psql -q -t -d template1 -c "select datname from pg_database"' | grep "^ *$d *\$" >/dev/null ||
        PGUSER=openpress PGHOST=127.0.0.1 createdb $d
    done
SCRIPT
)"
}
