describe="Build the JDBC 2 driver from the PostgreSQL 6.5.3 source with the JDK, as /usr/local/lib/postgresql.jar"

# Potato has a driver already built (libpgjava, in contrib), but it was
# built with JDK 1.1 and holds the JDBC 1 classes only. The source is
# potato's own: the upstream tarball of its postgresql source package, with
# the checksum from the archive's Sources index.
PG_SRC_URL=http://archive.debian.org/debian/dists/potato/main/source/misc/postgresql_6.5.3.orig.tar.gz
PG_SRC_SUM=098d1ee4316500a2d033ced3ebd5b831

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/jdbc.sh)" >/dev/null 2>&1
}

apply() {
  # Built by miles; only the copy into /usr/local/lib is root's.
  guest --via telnet --timeout 2400 "
    set -e
    rm -rf /tmp/pgsrc && mkdir /tmp/pgsrc && cd /tmp/pgsrc
    python -c 'import urllib; urllib.urlretrieve(\"$PG_SRC_URL\", \"pg.tar.gz\")'
    test \"\`md5sum < pg.tar.gz | cut -c1-32\`\" = $PG_SRC_SUM
    tar xzf pg.tar.gz postgresql-6.5.3/src/interfaces/jdbc
    cd postgresql-6.5.3/src/interfaces/jdbc
    make >/tmp/pgsrc/make.log 2>&1 || { tail -20 /tmp/pgsrc/make.log; exit 1; }
    jar tf postgresql.jar | grep postgresql/jdbc2/Connection.class >/dev/null"
  guest_root '
    set -e
    install -m 644 -o root -g staff /tmp/pgsrc/postgresql-6.5.3/src/interfaces/jdbc/postgresql.jar /usr/local/lib/postgresql.jar
    rm -rf /tmp/pgsrc'
}
