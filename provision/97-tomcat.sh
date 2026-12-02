describe="Install Tomcat 3.0 of December 1999 in /usr/local/tomcat (not a Debian package), started at boot, behind Apache through mod_jserv"

TOMCAT_SUM=44fde5f06fa9bd9087b197b2cd9551f1

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/tomcat.sh)"
}

apply() {
  scripts/fetch-tomcat.sh
  GUEST_VIA=telnet scripts/guest-put dist/tomcat/tomcat.tar.gz /tmp/tomcat.tar.gz
  guest_root --timeout 900 "$(cat <<SCRIPT
    set -e
    test "\`md5sum < /tmp/tomcat.tar.gz | cut -c1-32\`" = $TOMCAT_SUM
SCRIPT
cat <<'SCRIPT'
    test ! -x /etc/init.d/tomcat || /etc/init.d/tomcat stop >/dev/null 2>&1 || true

    # Tomcat runs as a user of its own, which owns nothing but the two
    # directories it writes in.
    grep "^tomcat:" /etc/passwd >/dev/null ||
      adduser --system --group --home /usr/local/tomcat --no-create-home tomcat >/dev/null
    cd /usr/local
    rm -rf tomcat
    tar xzf /tmp/tomcat.tar.gz
    rm -f /tmp/tomcat.tar.gz
    chown -R root.staff tomcat
    chmod -R a+rX tomcat
    mkdir -p tomcat/work /var/log/tomcat
    chown tomcat.tomcat tomcat/work /var/log/tomcat

    # Tomcat's two ports, 8080 (its own web server, kept for trying things)
    # and 8007 (requests from Apache, with no password), listen on every
    # address of the machine: inet="127.0.0.1" in server.xml was tried and
    # ignored. Nothing forwards them to the host.

    cat > /etc/init.d/tomcat <<'INIT'
#!/bin/sh
# Start and stop Tomcat, the servlet container, as the user tomcat.
# Tomcat is in /usr/local/tomcat and is not a Debian package.

TOMCAT_HOME=/usr/local/tomcat
JAVA_HOME=/usr/local/jdk1.2.2
LOG=/var/log/tomcat/tomcat.log
export TOMCAT_HOME JAVA_HOME

test -f $TOMCAT_HOME/tomcat.sh || exit 0

as_tomcat() {
    su tomcat -s /bin/sh -c "cd $TOMCAT_HOME && sh tomcat.sh $1 >> $LOG 2>&1 < /dev/null"
}

case "$1" in
  start)
    echo -n "Starting servlet container: tomcat"
    as_tomcat start
    echo "."
    ;;
  stop)
    echo -n "Stopping servlet container: tomcat"
    as_tomcat stop
    echo "."
    ;;
  restart|force-reload)
    $0 stop
    sleep 5
    $0 start
    ;;
  *)
    echo "Usage: /etc/init.d/tomcat {start|stop|restart|force-reload}"
    exit 1
    ;;
esac
exit 0
INIT
    chmod 755 /etc/init.d/tomcat
    update-rc.d tomcat defaults 90 >/dev/null

    cat > /etc/apache/tomcat.conf <<'CONF'
# Requests for servlets are passed to Tomcat by mod_jserv, in the AJP
# protocol version 1.2.  Tomcat is started by /etc/init.d/tomcat, not by
# Apache (ApJServManual).  The module is the one from potato's jserv
# package; see /usr/local/lib/apache.
LoadModule jserv_module /usr/local/lib/apache/mod_jserv.so
<IfModule mod_jserv.c>
ApJServManual on
ApJServDefaultProtocol ajpv12
ApJServDefaultHost 127.0.0.1
ApJServDefaultPort 8007
ApJServSecretKey DISABLED
ApJServMountCopy on
ApJServLogFile /var/log/apache/mod_jserv.log
ApJServLogLevel notice
ApJServMount /examples /root
</IfModule>
CONF
    grep "^Include /etc/apache/tomcat.conf" /etc/apache/httpd.conf >/dev/null ||
      echo "Include /etc/apache/tomcat.conf" >> /etc/apache/httpd.conf

    /etc/init.d/tomcat start
    /etc/init.d/apache restart
SCRIPT
)"
}
