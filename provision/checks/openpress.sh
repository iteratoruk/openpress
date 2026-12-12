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
#   the home page is there in the house style, and Apache serves the
#   style sheet as a file;
#
#   the form for a forgotten password is shown, and a link that was
#   never sent is refused;
#
#   the form for signing in is shown, and the page of an account sends
#   whoever is not signed in to it;
#
#   the page for submitting a paper sends whoever is not signed in to
#   sign in, whether they ask for it or send it a form with a file (which
#   is read, so the place for uploads works); a body of eleven million
#   bytes is refused by Open Press itself with 413 through Apache; and no
#   upload is left behind;
#
#   the nightly removal of ended sessions is in cron's hands.
#
#   the search (note SEARCH-1): ht://Dig's configuration is Open Press's,
#   a dig of the site as it stands succeeds, the page of the search then
#   gives the home page for a word of it, with the word marked, and
#   htsearch as a CGI is refused by Apache.
#
#   the program that sends the letters is running, and a job put on the
#   queue "mail" becomes a letter that Postfix keeps (/var/mail/kept).
#
#   the program that typesets is running; tomcat may run TeX as the user
#   typeset through sudo and typeset-as, and nothing else as typeset;
#   typeset can read neither the file store nor the wiring (note
#   TYPESET-1, 5).
#
#   the table of reviews returned has been made and the wiring has the
#   page on which one is written (note REVIEW-2); likewise the table of
#   decisions and the page on which an editor decides (note DECISION-1),
#   and the table of replies and the page on which an author sends a
#   revised paper (note REVISE-1); and the wiring has the page of the
#   earlier rounds (note ROUND-1).
#
# Nothing is registered: an empty form stores nothing but its session, and
# the letter is the one for an address that has an account already, sent
# to a name under .invalid. Run as root, to read the kept mail.
# Tomcat takes half a minute to start, so the first request is tried for
# three minutes.
test -f /etc/cron.d/openpress || { echo "no /etc/cron.d/openpress"; exit 1; }

# Returning a review (REVIEW-2): its table has been made and the wiring
# has its page. Nothing a stranger can ask for tells an install with
# these pages from one without, so the check looks behind them.
reviews=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_review" 2>&1`
case "$reviews" in
  *ERROR*|"") echo "no table of reviews: $reviews"; exit 1;;
esac
# The numbered changes are in the one directory (TABLES-1): both wirings
# that have a migrator of the series name the class that lists them there.
for w in web typeset; do
  grep "org.openpress.tables.Tables" /etc/openpress/$w >/dev/null || { echo "the wiring $w does not take the changes from the one directory"; exit 1; }
done
grep "org.openpress.web.WriteReview" /etc/openpress/web >/dev/null || { echo "the wiring has no page for writing a review"; exit 1; }
decisions=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_decision" 2>&1`
case "$decisions" in
  *ERROR*|"") echo "no table of decisions: $decisions"; exit 1;;
esac
grep "org.openpress.web.DecideWork" /etc/openpress/web >/dev/null || { echo "the wiring has no page for deciding on a paper"; exit 1; }
replies=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_reply" 2>&1`
case "$replies" in
  *ERROR*|"") echo "no table of replies: $replies"; exit 1;;
esac
grep "org.openpress.web.ReviseWork" /etc/openpress/web >/dev/null || { echo "the wiring has no page for sending a revised paper"; exit 1; }
passings=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_passing" 2>&1`
case "$passings" in
  *ERROR*|"") echo "no table of passings for press: $passings"; exit 1;;
esac
grep "org.openpress.web.ShowRounds" /etc/openpress/web >/dev/null || { echo "the wiring has no page of the earlier rounds"; exit 1; }
grep "org.openpress.web.PassForPress" /etc/openpress/web >/dev/null || { echo "the wiring has no page for passing a proof for press"; exit 1; }
articles=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_article" 2>&1`
case "$articles" in
  *ERROR*|"") echo "no table of articles: $articles"; exit 1;;
esac
grep "org.openpress.web.PublishWork" /etc/openpress/web >/dev/null || { echo "the wiring has no page for publishing a paper"; exit 1; }
corrections=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_correction_outcome" 2>&1`
case "$corrections" in
  *ERROR*|"") echo "no table of corrections: $corrections"; exit 1;;
esac
grep "org.openpress.web.ProposeCorrection" /etc/openpress/web >/dev/null || { echo "the wiring has no page for correcting an article"; exit 1; }
withdrawals=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_withdrawal" 2>&1`
case "$withdrawals" in
  *ERROR*|"") echo "no table of withdrawals: $withdrawals"; exit 1;;
esac
grep "org.openpress.web.WithdrawWork" /etc/openpress/web >/dev/null || { echo "the wiring has no page for withdrawing a paper"; exit 1; }
retractions=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_retraction" 2>&1`
case "$retractions" in
  *ERROR*|"") echo "no table of retractions: $retractions"; exit 1;;
esac
grep "org.openpress.web.RetractArticle" /etc/openpress/web >/dev/null || { echo "the wiring has no page for retracting an article"; exit 1; }
withholdings=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_withholding" 2>&1`
case "$withholdings" in
  *ERROR*|"") echo "no table of withholdings: $withholdings"; exit 1;;
esac
grep "org.openpress.journal.Withholdings" /etc/openpress/web >/dev/null || { echo "the wiring cannot withhold a text"; exit 1; }
grep "org.openpress.journal.Listings" /etc/openpress/web >/dev/null || { echo "the wiring does not divide the editors' list"; exit 1; }
grep "^press:" /etc/aliases >/dev/null || { echo "no alias for press"; exit 1; }

n=0
until ps axww | grep "[c]ontainer.Program /etc/openpress/typeset " >/dev/null; do
  n=`expr $n + 1`
  if test $n -gt 12; then echo "nothing is typeset: no worker"; exit 1; fi
  sleep 5
done
AS="/usr/bin/sudo -u typeset /usr/local/lib/openpress/typeset-as /tmp 30"
su tomcat -s /bin/sh -c "$AS pdflatex -version" </dev/null 2>&1 | grep pdfTeX >/dev/null || { echo "tomcat cannot run pdfTeX as typeset"; exit 1; }
if su tomcat -s /bin/sh -c "$AS cat /etc/hostname" </dev/null >/dev/null 2>&1; then
  echo "typeset-as runs what is not a program of typesetting"; exit 1
fi
if su tomcat -s /bin/sh -c "/usr/bin/sudo -S -u typeset /bin/cat /etc/hostname" </dev/null >/dev/null 2>&1; then
  echo "tomcat may run anything as typeset"; exit 1
fi
if su typeset -s /bin/sh -c "ls /var/lib/openpress/store" </dev/null >/dev/null 2>&1; then
  echo "typeset can look in the file store"; exit 1
fi
for private in /etc/openpress/web /etc/openpress/typeset; do
  if su typeset -s /bin/sh -c "cat $private" </dev/null >/dev/null 2>&1; then
    echo "typeset can read $private"; exit 1
  fi
done

n=0
until ps axww | grep "[c]ontainer.Program /etc/openpress/mail " >/dev/null; do
  n=`expr $n + 1`
  if test $n -gt 12; then echo "the letters are not being sent: no worker"; exit 1; fi
  sleep 5
done
mark=check-$$-`date +%s`
PGUSER=openpress PGHOST=127.0.0.1 psql -q -d openpress -c "insert into job (queue, content_type, body, state, attempts) values ('mail', 'text/x-object-literal', '{ message: \"already-registered\", to: \"$mark@example.invalid\" }', 'waiting', 0)" >/dev/null || { echo "no job could be put on the queue"; exit 1; }
n=0
until grep "^To: $mark@example.invalid\$" /var/mail/kept >/dev/null 2>&1; do
  n=`expr $n + 1`
  if test $n -gt 90; then
    echo "no letter to $mark@example.invalid in /var/mail/kept"
    tail -3 /var/log/openpress/mail.out; exit 1
  fi
  sleep 1
done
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

status, headers, page = ask("GET", "/", None, None)
if status != 200 or not has(page, "<h1>Open Press</h1>") \
        or not has(page, "DTD HTML 4.01//EN"):
    fail("no home page in the house style at /: %s" % status)
status, headers, sheet = ask("GET", "/style/openpress.css", None, None)
if status != 200 or headers.getheader("Content-Type", "")[:8] != "text/css":
    fail("Apache does not serve the style sheet: %s" % status)

status, headers, page = ask("GET", "/sign-in", None, None)
if status != 200 or not has(page, "<label for=\"password\">"):
    fail("no form at /sign-in: %s" % status)
status, headers, page = ask("GET", "/forgotten", None, None)
if status != 200 or not has(page, "<label for=\"address\">"):
    fail("no form at /forgotten: %s" % status)
status, headers, page = ask("GET", "/reset/0123456789abcdef", None, None)
if status != 404 or not has(page, "This link cannot be used"):
    fail("a reset link that is none was not refused: %s" % status)
status, headers, page = ask("GET", "/account", None, None)
if status != 302 or not has(headers.getheader("Location") or "", "/sign-in"):
    fail("/account did not send a stranger to /sign-in: %s" % status)

status, headers, page = ask("GET", "/submit", None, None)
if status != 302 or not has(headers.getheader("Location") or "", "/sign-in"):
    fail("/submit did not send a stranger to /sign-in: %s" % status)

# Review (REVIEW-1): a link that is none is refused by its own page,
# before anybody is asked to sign in.
status, headers, page = ask("GET", "/review/0123456789abcdef0123456789abcdef", None, None)
if status != 404 or not has(page, "This link cannot be used"):
    fail("a review link that is none was not refused: %s" % status)

def sending(size):
    boundary = "----------check" + str(size)
    body = ("--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"title\"\r\n\r\nA check\r\n"
            + "--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"paper\"; filename=\"check.tex\"\r\n"
            + "Content-Type: application/x-tex\r\n\r\n"
            + "x" * size + "\r\n--" + boundary + "--\r\n")
    h = httplib.HTTP("127.0.0.1", 80)
    h.putrequest("POST", "/submit")
    h.putheader("Host", "127.0.0.1")
    h.putheader("Content-Type", "multipart/form-data; boundary=" + boundary)
    h.putheader("Content-Length", str(len(body)))
    h.endheaders()
    h.send(body)
    status, message, headers = h.getreply()
    return status, headers, h.getfile().read()

status, headers, page = sending(1000)
if status != 302 or not has(headers.getheader("Location") or "", "/sign-in"):
    fail("a form with a file sent to /submit was not read: %s" % status)
status, headers, page = sending(11000000)
if status != 413 or not headers.getheader("X-Request"):
    fail("eleven million bytes were not refused by Open Press: %s" % status)
sys.exit(0)' || exit 1
left=`ls /var/lib/openpress/uploads | wc -l`
test $left -eq 0 || { echo "$left uploads left in /var/lib/openpress/uploads"; exit 1; }

# The search (SEARCH-1).
# The entry of an article for BibTeX (CITE-1): a fresh machine has no
# article to ask for, so the check looks for the page in the wiring.
grep "org.openpress.web.ShowBibtex" /etc/openpress/web >/dev/null || { echo "the wiring has no page of an article's entry for BibTeX"; exit 1; }
grep "org.openpress.web.ShowReferences" /etc/openpress/web >/dev/null || { echo "the wiring has no page of an article's references"; exit 1; }
cited=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_cited_handle" 2>&1`
case "$cited" in
  *ERROR*|"") echo "no table of the handles that references name: $cited"; exit 1;;
esac
grep "org.openpress.citation.Citations" /etc/openpress/web >/dev/null || { echo "the wiring knows no citations"; exit 1; }
grep "org.openpress.citation.Citations" /etc/openpress/typeset >/dev/null || { echo "the typesetter's wiring cannot record the handles a paper names"; exit 1; }
identified=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_identification" 2>&1`
case "$identified" in
  *ERROR*|"") echo "no table of the identifications of authors: $identified"; exit 1;;
esac
grep "org.openpress.web.IdentifyAuthors" /etc/openpress/web >/dev/null || { echo "the wiring has no page on which authors are identified"; exit 1; }
claimed=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_claim" 2>&1`
case "$claimed" in
  *ERROR*|"") echo "no table of the claims of authors: $claimed"; exit 1;;
esac
grep "org.openpress.web.ClaimAuthorship" /etc/openpress/web >/dev/null || { echo "the wiring has no page on which a name is claimed"; exit 1; }
objected=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_objection" 2>&1`
case "$objected" in
  *ERROR*|"") echo "no table of the objections of persons: $objected"; exit 1;;
esac
grep "org.openpress.web.ObjectToAuthorship" /etc/openpress/web >/dev/null || { echo "the wiring has no page on which a person objects"; exit 1; }
same=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from op_sameness" 2>&1`
case "$same" in
  *ERROR*|"") echo "no table of the records that are one person: $same"; exit 1;;
esac
grep "org.openpress.web.ClaimRecord" /etc/openpress/web >/dev/null || { echo "the wiring has no page on which a record is claimed"; exit 1; }
grep "org.openpress.web.SamePerson" /etc/openpress/web >/dev/null || { echo "the wiring has no page on which records are stated to be one person"; exit 1; }
grep "root /usr/local/lib/openpress/morning-report /etc/openpress/report" /etc/cron.d/openpress >/dev/null || { echo "cron is not told to write the morning report"; exit 1; }
before=`grep -c "^Subject: Open Press on " /var/mail/miles 2>/dev/null || true`
/usr/local/lib/openpress/morning-report /etc/openpress/report || { echo "the morning report could not be written"; exit 1; }
n=0
until test "`grep -c "^Subject: Open Press on " /var/mail/miles 2>/dev/null || true`" != "$before"; do
  n=`expr $n + 1`
  test $n -lt 20 || { echo "the morning report did not reach root's mail"; exit 1; }
  sleep 1
done
grep "org.openpress.account.Housekeeping" /etc/openpress/web >/dev/null || { echo "the wiring has nothing that removes what is not kept for ever"; exit 1; }
grep "com.iterator.queue.DoneJobs" /etc/openpress/web >/dev/null || { echo "the wiring has nothing that removes done jobs"; exit 1; }
for swept in "sessions sweep" "doneJobs sweep" "housekeeping sweep" "/usr/local/lib/openpress/old-logs /var/log/openpress 60"; do
  grep "tomcat .*$swept" /etc/cron.d/openpress >/dev/null || { echo "cron is not told: $swept"; exit 1; }
done
for swept in doneJobs housekeeping; do
  said=`su tomcat -s /bin/sh -c "/usr/local/jdk1.2.2/bin/java -classpath /usr/local/openpress/webapp/WEB-INF/classes:/usr/local/lib/postgresql.jar com.iterator.container.Command /etc/openpress/web $swept sweep" 2>&1`
  test -z "$said" || { echo "$swept sweep: $said"; exit 1; }
done
su tomcat -s /bin/sh -c "/usr/local/lib/openpress/old-logs /var/log/openpress 60" || { echo "the logs of days long past could not be removed"; exit 1; }
grep "/usr/local/lib/openpress/backup /etc/openpress/backup" /etc/cron.d/openpress >/dev/null || { echo "cron is not told to make the night's copy"; exit 1; }
/usr/local/lib/openpress/backup /etc/openpress/backup || { echo "the night's copy of the database and the file store failed"; exit 1; }
test -s /var/backups/openpress/dumps/openpress.`date +%Y-%m-%d`.sql.gz || { echo "the night's copy kept no dump of today"; exit 1; }
events=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress -c "select count(*) from schema_change" 2>&1`
standby=`PGUSER=openpress PGHOST=127.0.0.1 psql -t -q -d openpress_standby -c "select count(*) from schema_change" 2>&1`
case "$standby" in
  *ERROR*|*failed*|"") echo "there is no standby database: $standby"; exit 1;;
esac
test "$events" = "$standby" || { echo "the standby does not hold what the database holds: $events, $standby"; exit 1; }
grep "org.openpress.search.Finder" /etc/openpress/web >/dev/null || { echo "the wiring has no search"; exit 1; }
grep "/etc/openpress/search/match.txt" /etc/htdig/htdig.conf >/dev/null 2>&1 || { echo "the configuration of ht://Dig is not that of Open Press"; exit 1; }
test -f /etc/openpress/search/wrapper.txt || { echo "no templates for htsearch"; exit 1; }
test -f /var/www/robots.txt || { echo "no /robots.txt"; exit 1; }
grep "/cgi-bin/htsearch" /etc/apache/openpress.conf >/dev/null || { echo "Apache does not refuse htsearch as a CGI"; exit 1; }
grep "org.openpress.web.HouseNotice" /etc/openpress/web >/dev/null || { echo "the wiring sets no notice in the house style"; exit 1; }
for status in 403 404 500; do
  grep "^ErrorDocument $status /errors/$status.html" /etc/apache/openpress.conf >/dev/null || { echo "Apache has no page of the press for $status"; exit 1; }
  test -s /var/www/errors/$status.html || { echo "there is no /var/www/errors/$status.html"; exit 1; }
done
/usr/bin/rundig -a > /tmp/dig.$$ 2>&1 || { echo "the dig failed:"; tail -5 /tmp/dig.$$; rm -f /tmp/dig.$$; exit 1; }
rm -f /tmp/dig.$$
python -c '
import httplib, string, sys

def asked(path):
    h = httplib.HTTP("127.0.0.1", 80)
    h.putrequest("GET", path)
    h.putheader("Host", "127.0.0.1")
    h.endheaders()
    status, message, headers = h.getreply()
    return status, h.getfile().read()

def fail(why):
    sys.stderr.write(why + "\n")
    sys.exit(1)

status, page = asked("/search?words=scholarly")
if status != 200:
    fail("the search answered %s" % status)
if string.find(page, "<li><a href=\"/\">Open Press</a><br>") < 0:
    fail("the search did not give the home page for a word of it")
if string.find(page, "<strong>scholarly</strong>") < 0:
    fail("the word found is not marked in the excerpt")
status, page = asked("/search?words=xylophone")
if status != 200 or string.find(page, "No page has all of these words.") < 0:
    fail("a word that is nowhere was not answered with nothing: %s" % status)
status, page = asked("/cgi-bin/htsearch?words=scholarly")
if status != 403:
    fail("htsearch as a CGI was not refused: %s" % status)
banner = "<p class=\"name\"><a href=\"/\">Open Press</a></p>"
if string.find(page, banner) < 0 or string.find(page, "Not Open to Readers") < 0:
    fail("what Apache refuses is not refused on a page of the press")
status, page = asked("/icons/no-such-picture.gif")
if status != 404 or string.find(page, banner) < 0:
    fail("what Apache does not find is not answered on a page of the press: %s" % status)
status, page = asked("/no/such/page")
if status != 404 or string.find(page, banner) < 0 or string.find(page, "<h1>Not Found</h1>") < 0:
    fail("what Open Press does not find is not answered on a page of the press: %s" % status)
sys.exit(0)' || exit 1
