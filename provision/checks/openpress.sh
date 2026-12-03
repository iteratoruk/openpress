# Run in the guest. Passes when Open Press, installed in the system's
# Tomcat, answers a request made to Apache for an address that only it
# knows: the page of a work that does not exist is "not found", said by
# Open Press itself (it carries a request identifier) after asking the
# database, and a file that Apache has is still served by Apache. Tomcat
# takes half a minute to start, so the request is tried for two minutes.
python -c '
import urllib, sys, time, string
for attempt in range(24):
    try:
        page = urllib.urlopen("http://127.0.0.1/works/1999.1/0000")
        headers = page.info()
        if (headers.getheader("X-Request") and string.find(page.read(), "Not Found") >= 0
                and string.find(headers.getheader("Server", ""), "ApacheJServ") >= 0):
            own = urllib.urlopen("http://127.0.0.1/index.html")
            if own.info().getheader("X-Request") is None and string.find(own.read(), "Debian") >= 0:
                sys.exit(0)
            print "Apache no longer serves its own file"
            sys.exit(1)
    except IOError:
        pass
    time.sleep(5)
sys.exit(1)'
