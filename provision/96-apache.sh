describe="Install Apache 1.3.9 from potato, and mod_jserv.so from potato's jserv package in /usr/local/lib/apache"

# The jserv package (contrib) holds the module already built for potato's
# Apache, but cannot be installed: it depends on a packaged Java
# (java-virtual-machine), which the Blackdown JDK is not, and it would set up
# its own servlet engine, which is not wanted. So the one file is taken out
# of the package. The checksum is the one in potato's Packages index.
JSERV_URL=http://archive.debian.org/debian/dists/potato/contrib/binary-i386/web/jserv_1.1-3.deb
JSERV_SUM=2b0af5c59835b45910e465cf4a685976

# In place when Apache serves a page and the module is there.
verify() {
  guest --via telnet --timeout 120 '
    test -f /usr/local/lib/apache/mod_jserv.so || exit 1
    python -c "
import urllib, sys
page = urllib.urlopen(\"http://127.0.0.1/\")
sys.exit(page.info().getheader(\"Server\", \"\")[:12] != \"Apache/1.3.9\")"'
}

apply() {
  guest_root --timeout 1800 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install apache </dev/null'
  # The machine has no domain, and Apache will not start until it is told
  # a name to call itself.
  guest_root '
    set -e
    f=/etc/apache/httpd.conf
    if ! grep "^ServerName " $f >/dev/null; then
      test -f $f.orig || cp -p $f $f.orig
      echo "ServerName openpress" >> $f
    fi
    /etc/init.d/apache restart >/dev/null 2>&1 || /etc/init.d/apache start
    sleep 3'
  guest_root --timeout 900 "
    set -e
    rm -rf /tmp/jserv && mkdir /tmp/jserv && cd /tmp/jserv
    python -c 'import urllib; urllib.urlretrieve(\"$JSERV_URL\", \"jserv.deb\")'
    test \"\`md5sum < jserv.deb | cut -c1-32\`\" = $JSERV_SUM
    dpkg --fsys-tarfile jserv.deb | tar xf - ./usr/lib/apache/1.3/mod_jserv.so
    mkdir -p /usr/local/lib/apache
    install -m 644 -o root -g staff usr/lib/apache/1.3/mod_jserv.so /usr/local/lib/apache/mod_jserv.so
    cd / && rm -rf /tmp/jserv"
}
