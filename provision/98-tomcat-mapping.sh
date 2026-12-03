describe="Mend Tomcat 3.0's RequestMapper so that a servlet can be mapped to /* (one class rebuilt from the release's own source and put into webserver.jar)"

SRC_SUM=7f469f0f753771d125188e8cdcf2eca6

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/tomcat-mapping.sh)"
}

apply() {
  scripts/fetch-tomcat.sh
  GUEST_VIA=telnet scripts/guest-put dist/tomcat/jakarta-tomcat-src.tar.gz /tmp/jakarta-tomcat-src.tar.gz
  GUEST_VIA=telnet scripts/guest-put provision/patches/tomcat-3.0-requestmapper.diff /tmp/tomcat-3.0-requestmapper.diff
  guest_root --timeout 900 "$(cat <<SCRIPT
    set -e
    test "\`md5sum < /tmp/jakarta-tomcat-src.tar.gz | cut -c1-32\`" = $SRC_SUM
SCRIPT
cat <<'SCRIPT'
    DEBIAN_FRONTEND=noninteractive apt-get -y install patch >/dev/null

    JDK=/usr/local/jdk1.2.2/bin
    TOMCAT=/usr/local/tomcat
    FILE=jakarta-tomcat/src/share/org/apache/tomcat/core/RequestMapper.java
    W=/usr/local/src/tomcat-3.0-iterator
    rm -rf $W
    mkdir -p $W/classes
    cd $W
    mv /tmp/tomcat-3.0-requestmapper.diff .
    gzip -dc /tmp/jakarta-tomcat-src.tar.gz | tar xf - $FILE
    rm -f /tmp/jakarta-tomcat-src.tar.gz
    (cd jakarta-tomcat && patch -s -p1 < ../tomcat-3.0-requestmapper.diff)

    # The jar as it was released is kept, and the mended one is always
    # made from it.
    test -f $TOMCAT/webserver.jar.orig || cp -p $TOMCAT/webserver.jar $TOMCAT/webserver.jar.orig
    $JDK/javac -d classes -classpath $TOMCAT/webserver.jar.orig:$TOMCAT/lib/servlet.jar $FILE
    cp $TOMCAT/webserver.jar.orig webserver.jar
    (cd classes && $JDK/jar uf ../webserver.jar org/apache/tomcat/core/RequestMapper.class)

    cat > README <<'README'
Tomcat 3.0 with one class mended
================================

Tomcat 3.0 cannot give a servlet every request of an application: with
<url-pattern>/*</url-pattern> in web.xml each request ends in a
NullPointerException in org.apache.tomcat.core.RequestMapper.  The
servlet path of such a request is empty; getPrefixMatch() keeps an
empty path as null, getMapPath() then calls equals() on it, and the
path info is set to "/" whatever was asked for.

tomcat-3.0-requestmapper.diff mends the one file, against the source of
the 3.0 release.  The class was compiled here against the released jar
and put into a copy of it:

    javac -d classes -classpath webserver.jar.orig:lib/servlet.jar \
        jakarta-tomcat/src/share/org/apache/tomcat/core/RequestMapper.java
    cp webserver.jar.orig webserver.jar
    (cd classes; jar uf ../webserver.jar \
        org/apache/tomcat/core/RequestMapper.class)

/usr/local/tomcat/webserver.jar is that copy.  The jar as released is
beside it as webserver.jar.orig; to go back, copy it over and restart
Tomcat.  Nothing else in Tomcat is changed.

The patch was sent to tomcat-dev@jakarta.apache.org on 30 January 2000.
When a release of Tomcat has the fault mended, use the release and
remove this directory.
README

    /etc/init.d/tomcat stop >/dev/null 2>&1 || true
    sleep 5
    cp webserver.jar $TOMCAT/webserver.jar
    chown root.staff $TOMCAT/webserver.jar
    chmod 644 $TOMCAT/webserver.jar
    /etc/init.d/tomcat start >/dev/null
SCRIPT
)"
}
