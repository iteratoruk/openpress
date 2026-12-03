# Run in the guest. Passes when Open Press, installed in the system's
# Tomcat, answers requests made to Apache:
#
#   the page of a work that does not exist is "not found", said by Open
#   Press itself (it carries a request identifier) after asking the
#   database, and a file that Apache has is still served by Apache;
#
#   the form for asking for an account is shown, with a session's cookie
#   and a token, and the same form sent back empty with both is refused
#   field by field, not as a form sent twice: so cookies and posted forms
#   make the whole journey, and sessions are kept in the database;
#
#   the nightly removal of ended sessions is in cron's hands.
#
# Nothing is registered: an empty form stores nothing but its session.
# Tomcat takes half a minute to start, so the first request is tried for
# three minutes.
test -f /etc/cron.d/openpress || { echo "no /etc/cron.d/openpress"; exit 1; }
python -c '
import httplib, urllib, sys, time, string, re

def ask(method, path, cookie, fields):
    h = httplib.HTTP("127.0.0.1", 80)
    h.putrequest(method, path)
    h.putheader("Host", "127.0.0.1")
    body = ""
    if fields is not None:
        body = urllib.urlencode(fields)
        h.putheader("Content-Type", "application/x-www-form-urlencoded")
        h.putheader("Content-Length", str(len(body)))
    if cookie:
        h.putheader("Cookie", "session=" + cookie)
    h.endheaders()
    if body:
        h.send(body)
    status, message, headers = h.getreply()
    return status, headers, h.getfile().read()

def has(page, text):
    return string.find(page, text) >= 0

def fail(why):
    print why
    sys.exit(1)

status = 0
for attempt in range(36):
    try:
        status, headers, page = ask("GET", "/works/1999.1/0000", None, None)
        if status == 404 and headers.getheader("X-Request"):
            break
    except:
        pass
    time.sleep(5)
if status != 404 or not headers.getheader("X-Request") or not has(page, "Not Found"):
    fail("Open Press does not answer through Apache")

status, headers, page = ask("GET", "/index.html", None, None)
if headers.getheader("X-Request") is not None or not has(page, "Debian"):
    fail("Apache no longer serves its own file")

status, headers, page = ask("GET", "/register", None, None)
cookie = re.search("session=([0-9a-f]+)", headers.getheader("Set-Cookie") or "")
token = re.search("name=\"token\" value=\"([0-9a-f]+)\"", page)
if status != 200 or not cookie or not token:
    fail("the form at /register came without a session or a token: %s" % status)

status, headers, page = ask("POST", "/register", cookie.group(1),
        {"token": token.group(1), "name": "", "address": "nobody", "password": "", "passwordAgain": ""})
if status != 200 or not has(page, "Please give the name") or not has(page, "value=\"nobody\""):
    fail("an empty form sent to /register was not refused field by field: %s" % status)
if has(page, "sent already"):
    fail("the form was taken for one sent twice: its session was not found")
sys.exit(0)'
