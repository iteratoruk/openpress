# Run in the guest as an ordinary user. Passes when Tomcat gives a servlet
# mapped to "/*" its requests, with an empty servlet path and the whole of
# the path as path info. Tomcat 3.0 as released throws a
# NullPointerException instead. A Tomcat of the user's own is run for the
# trial, on port 8082, from a directory that is removed afterwards; the
# servlet is the examples' SnoopServlet, which prints both paths.
T=/tmp/tomcat-mapping-check.$$
rm -rf $T
mkdir -p $T/webapp/WEB-INF/classes || exit 1
cp -R /usr/local/tomcat/etc $T/etc
cp /usr/local/tomcat/examples/WEB-INF/classes/SnoopServlet.class $T/webapp/WEB-INF/classes/
cat > $T/webapp/WEB-INF/web.xml <<XML
<?xml version="1.0" encoding="ISO-8859-1"?>
<!DOCTYPE web-app
    PUBLIC "-//Sun Microsystems, Inc.//DTD Web Application 2.2//EN"
    "http://java.sun.com/j2ee/dtds/web-app_2.2.dtd">
<web-app>
    <servlet>
        <servlet-name>snoop</servlet-name>
        <servlet-class>SnoopServlet</servlet-class>
    </servlet>
    <servlet-mapping>
        <servlet-name>snoop</servlet-name>
        <url-pattern>/*</url-pattern>
    </servlet-mapping>
</web-app>
XML
cat > $T/server.xml <<XML
<?xml version="1.0" encoding="ISO-8859-1"?>
<!DOCTYPE Server
    PUBLIC "-//Sun Microsystems, Inc.//DTD Servlet Server 1.0//EN"
    "file:./etc/server.dtd">
<Server adminPort="-1" workDir="work">
    <ContextManager port="8082" hostName="" inet="">
        <Context path="/" docBase="$T/webapp"
            defaultSessionTimeOut="30" isWARExpanded="true"
            isWARValidated="false" isInvokerEnabled="false"
            isWorkDirPersistent="false"/>
        <Connector className="org.apache.tomcat.service.http.HttpAdapter">
        </Connector>
    </ContextManager>
</Server>
XML
cd $T
TOMCAT_HOME=/usr/local/tomcat JAVA_HOME=/usr/local/jdk1.2.2
export TOMCAT_HOME JAVA_HOME
sh /usr/local/tomcat/tomcat.sh start > $T/out 2>&1 < /dev/null
python -c '
import urllib, sys, time, string
for attempt in range(24):
    try:
        page = urllib.urlopen("http://127.0.0.1:8082/works/1999.1/0042").read()
        if (string.find(page, "Path Info: /works/1999.1/0042") >= 0
                and string.find(page, "Servlet Path: null") < 0
                and string.find(page, "Servlet Path: /") < 0):
            sys.exit(0)
        print page
        sys.exit(1)
    except IOError:
        pass
    time.sleep(5)
sys.exit(1)'
status=$?
sh /usr/local/tomcat/tomcat.sh stop >> $T/out 2>&1 < /dev/null
sleep 3
cd /
rm -rf $T
exit $status
