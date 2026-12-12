describe="Make the machine ready for Open Press (Tomcat's root context, the JDBC driver on its class path, Apache handing it every address that is not a file, an alias for the address its letters are from) and install it from the working copy: the web application and the program that sends its letters"

verify() {
  guest_root --via telnet --timeout 300 "$(cat provision/checks/openpress.sh)"
}

apply() {
  guest_root --timeout 600 "$(cat <<'SCRIPT'
    set -e

    # Tomcat 3.0 does not load jars from an application's WEB-INF/lib, so
    # the JDBC driver goes on Tomcat's own class path; tomcat.sh adds
    # whatever CLASSPATH holds.
    grep "^CLASSPATH=" /etc/init.d/tomcat >/dev/null || {
      sed 's|^export TOMCAT_HOME JAVA_HOME$|CLASSPATH=/usr/local/lib/postgresql.jar\
export TOMCAT_HOME JAVA_HOME CLASSPATH|' /etc/init.d/tomcat > /etc/init.d/tomcat.new
      grep "^CLASSPATH=" /etc/init.d/tomcat.new >/dev/null
      cat /etc/init.d/tomcat.new > /etc/init.d/tomcat
      rm /etc/init.d/tomcat.new
    }

    # Open Press is Tomcat's root context, in place of Tomcat's own pages.
    cd /usr/local/tomcat
    test -f server.xml.orig || cp -p server.xml server.xml.orig
    sed 's|<Context path="/" docBase="webpages"|<Context path="/" docBase="/usr/local/openpress/webapp"|' server.xml.orig > server.xml
    grep 'docBase="/usr/local/openpress/webapp"' server.xml >/dev/null

    # Apache serves what it has as a file and hands every other address
    # to Tomcat.  mod_rewrite puts such an address under /openpress, which
    # is mounted on Tomcat, and mod_jserv then sends Tomcat the address as
    # the browser gave it.  For that mod_rewrite must have its turn before
    # mod_jserv, and Apache gives the first turn to the module loaded
    # last: so mod_jserv is loaded before mod_rewrite, not at the end.
    cd /etc/apache
    grep -v "^Include /etc/apache/tomcat.conf$" httpd.conf |
      grep -v "^Include /etc/apache/openpress.conf$" |
      sed 's|^LoadModule rewrite_module |Include /etc/apache/tomcat.conf\
LoadModule rewrite_module |' > httpd.conf.new
    echo "Include /etc/apache/openpress.conf" >> httpd.conf.new
    test `grep -c "^Include /etc/apache/tomcat.conf$" httpd.conf.new` = 1
    cat httpd.conf.new > httpd.conf
    rm httpd.conf.new

    cat > /etc/apache/openpress.conf <<'CONF'
# Open Press answers at the root of the site.  What Apache has as a file
# under its document root it serves itself, and so with its own aliases
# and people's own pages; every other address is for the servlets.
#
# /openpress is never seen outside: it is only where mod_jserv is told to
# take requests from, and Tomcat is sent the address that was asked for.
# This depends on mod_jserv being loaded before mod_rewrite (httpd.conf).
<IfModule mod_jserv.c>
ApJServMount /openpress /root
</IfModule>
# Potato's /etc/mime.types does not know style sheets.
AddType text/css .css
RewriteEngine on
RewriteCond %{REQUEST_URI} !^/(examples|icons|cgi-bin|doc)/
RewriteCond %{REQUEST_URI} !^/~
RewriteCond %{DOCUMENT_ROOT}%{REQUEST_URI} !-f
RewriteRule ^/(.*)$ /openpress/$1 [PT]
# htsearch answers Open Press, which runs it as a program; as a CGI it
# would answer browsers in lines meant for a program, and is refused.
<Location /cgi-bin/htsearch>
order allow,deny
deny from all
</Location>
# What Apache answers by itself it answers with pages in the style of
# the press, which the install script of Open Press makes as files
# (its note STYLE-1, 8.4): they are there when Tomcat is not, and 500 is
# what mod_jserv gives when Tomcat does not answer.
ErrorDocument 403 /errors/403.html
ErrorDocument 404 /errors/404.html
ErrorDocument 500 /errors/500.html
CONF
SCRIPT
)"
  # This machine has made no changes of its own to the wiring, so it takes
  # whatever wiring the working copy comes with. On a machine that had, the
  # install script leaves the file alone and says that it differs.
  # Mail that comes back to the address the letters are from goes to
  # whoever looks after the machine.
  guest_root 'rm -f /etc/openpress/web /etc/openpress/mail /etc/openpress/typeset /etc/openpress/backup /etc/openpress/report
    grep "^press:" /etc/aliases >/dev/null || { printf "press:\t\troot\n" >> /etc/aliases; /usr/bin/newaliases; }'
  scripts/forge-install
  guest_root --timeout 120 '/etc/init.d/apache restart >/dev/null 2>&1; sleep 2'
}
