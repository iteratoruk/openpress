# Run in the guest. Passes when a servlet in Tomcat answers a request made
# to Apache, which is the whole path a page of Open Press will travel:
# Apache, mod_jserv, the AJP protocol, Tomcat. Tomcat takes half a minute
# to start, so the request is tried for two minutes.
python -c '
import urllib, sys, time, string
for attempt in range(24):
    try:
        page = urllib.urlopen("http://127.0.0.1/examples/servlet/HelloWorldExample")
        server = page.info().getheader("Server", "")
        if string.find(page.read(), "Hello World!") >= 0 and string.find(server, "ApacheJServ") >= 0:
            sys.exit(0)
    except IOError:
        pass
    time.sleep(5)
sys.exit(1)'
