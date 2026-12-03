# Run in the guest. Passes when what a browser sends with a request reaches
# a servlet in Tomcat through Apache and mod_jserv: a header, a cookie, and
# the fields of a form sent by POST. Tomcat 3.0 as released reads none of
# them from mod_jserv 1.1 (it stops at the SSL fields the module sends before
# the headers). The servlets asked are Tomcat's own examples, in the
# system's Tomcat; it takes half a minute to start, so the first request is
# tried for two minutes.
python -c '
import httplib, sys, time, string

def ask(method, path, body):
    h = httplib.HTTP("127.0.0.1", 80)
    h.putrequest(method, path)
    h.putheader("Host", "127.0.0.1")
    h.putheader("X-Check", "header-seen-by-tomcat")
    h.putheader("Cookie", "check=cookie-seen-by-tomcat")
    if body:
        h.putheader("Content-Type", "application/x-www-form-urlencoded")
        h.putheader("Content-Length", str(len(body)))
    h.endheaders()
    if body:
        h.send(body)
    status, message, headers = h.getreply()
    return status, h.getfile().read()

def has(page, text):
    return string.find(page, text) >= 0

status = 0
for attempt in range(24):
    try:
        status, page = ask("GET", "/examples/servlet/SnoopServlet?a=1", "")
        if status == 200:
            break
    except (IOError, httplib.error):
        pass
    except:
        pass
    time.sleep(5)
if status != 200:
    print "Tomcat does not answer through Apache"
    sys.exit(1)
failed = 0
if not has(page, "header-seen-by-tomcat"):
    print "no header reached the servlet"
    failed = 1
if not has(page, "cookie-seen-by-tomcat"):
    print "no cookie reached the servlet"
    failed = 1
if has(page, "SnoopServlet?a=1"):
    print "the request URI still has the query in it"
    failed = 1
status, page = ask("POST", "/examples/servlet/RequestParamExample",
                   "firstname=posted-first&lastname=posted-last")
if status != 200 or not has(page, "posted-first") or not has(page, "posted-last"):
    print "the fields of a POST did not reach the servlet"
    failed = 1
sys.exit(failed)'
