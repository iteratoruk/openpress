describe="Mend Tomcat 3.0 in two places (a servlet mapped to /*; headers from mod_jserv 1.1): the classes rebuilt from the release's own source with the patches in provision/patches and put into webserver.jar"

# The README this step writes in the guest says that the patches were sent
# to tomcat-dev. That is part of the fiction; they never were
# (provision/patches/README.md).

SRC_SUM=7f469f0f753771d125188e8cdcf2eca6

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/tomcat-mapping.sh)" &&
    guest --via telnet --timeout 300 "$(cat provision/checks/tomcat-ajp.sh)"
}

apply() {
  scripts/fetch-tomcat.sh
  GUEST_VIA=telnet scripts/guest-put dist/tomcat/jakarta-tomcat-src.tar.gz /tmp/jakarta-tomcat-src.tar.gz
  GUEST_VIA=telnet scripts/guest-put provision/patches/tomcat-3.0-requestmapper.diff /tmp/tomcat-3.0-requestmapper.diff
  GUEST_VIA=telnet scripts/guest-put provision/patches/tomcat-3.0-ajp12.diff /tmp/tomcat-3.0-ajp12.diff
  guest_root --timeout 900 "$(cat <<SCRIPT
    set -e
    test "\`md5sum < /tmp/jakarta-tomcat-src.tar.gz | cut -c1-32\`" = $SRC_SUM
SCRIPT
cat <<'SCRIPT'
    DEBIAN_FRONTEND=noninteractive apt-get -y install patch >/dev/null

    JDK=/usr/local/jdk1.2.2/bin
    TOMCAT=/usr/local/tomcat
    SHARE=jakarta-tomcat/src/share
    MAPPER=$SHARE/org/apache/tomcat/core/RequestMapper.java
    AJP=$SHARE/org/apache/tomcat/service/connector/Ajp12ConnectionHandler.java
    W=/usr/local/src/tomcat-3.0-iterator
    rm -rf $W
    mkdir -p $W/classes
    cd $W
    mv /tmp/tomcat-3.0-requestmapper.diff /tmp/tomcat-3.0-ajp12.diff .
    gzip -dc /tmp/jakarta-tomcat-src.tar.gz | tar xf - $MAPPER $AJP
    rm -f /tmp/jakarta-tomcat-src.tar.gz
    (cd jakarta-tomcat && patch -s -p1 < ../tomcat-3.0-requestmapper.diff)
    (cd jakarta-tomcat && patch -s -p1 < ../tomcat-3.0-ajp12.diff)

    # The jar as it was released is kept, and the mended one is always
    # made from it.
    test -f $TOMCAT/webserver.jar.orig || cp -p $TOMCAT/webserver.jar $TOMCAT/webserver.jar.orig
    $JDK/javac -d classes -classpath $TOMCAT/webserver.jar.orig:$TOMCAT/lib/servlet.jar $MAPPER $AJP
    cp $TOMCAT/webserver.jar.orig webserver.jar
    (cd classes && $JDK/jar uf ../webserver.jar org)

    cat > README <<'README'
Tomcat 3.0 mended in two places
===============================

1.  A servlet mapped to the whole of an application.

Tomcat 3.0 cannot give a servlet every request of an application: with
<url-pattern>/*</url-pattern> in web.xml each request ends in a
NullPointerException in org.apache.tomcat.core.RequestMapper.  The
servlet path of such a request is empty; getPrefixMatch() keeps an
empty path as null, getMapPath() then calls equals() on it, and the
path info is set to "/" whatever was asked for.

tomcat-3.0-requestmapper.diff mends that file.

2.  What the browser sends, when the request comes through Apache.

mod_jserv 1.1 ends what it says of a request with two fields about
SSL certificates, and then sends the headers.  Tomcat 3.0 does not
read the two fields: the lines are there in
org.apache.tomcat.service.connector.Ajp12ConnectionHandler, commented
out until that mod_jserv should be released.  It is the one we have.
An empty field comes as two bytes of 255, Tomcat takes the first for
the mark that ends a request, and no header is read: a servlet behind
Apache gets no cookie, no Host, and no content length, without which
the fields of a form sent by POST are not read either.

tomcat-3.0-ajp12.diff reads the two fields, and leaves the loop at
the end of the request without leaving the method, so that the query
is cut from the request URI and the content's length and type are
noted as the code below the loop intends.

How it was built
----------------

Both patches are against the source of the 3.0 release.  The classes
were compiled here against the released jar and put into a copy of
it:

    javac -d classes -classpath webserver.jar.orig:lib/servlet.jar \
        jakarta-tomcat/src/share/org/apache/tomcat/core/RequestMapper.java \
        jakarta-tomcat/src/share/org/apache/tomcat/service/connector/Ajp12ConnectionHandler.java
    cp webserver.jar.orig webserver.jar
    (cd classes; jar uf ../webserver.jar org)

/usr/local/tomcat/webserver.jar is that copy.  The jar as released is
beside it as webserver.jar.orig; to go back, copy it over and restart
Tomcat.  Nothing else in Tomcat is changed.

The patches were sent to tomcat-dev@jakarta.apache.org on 30 and 31
January 2000.  When a release of Tomcat has both faults mended, use
the release and remove this directory.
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
