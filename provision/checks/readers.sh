# The programs with which the pages and the letters of Open Press are read
# and checked as their readers would: Lynx for a page, nsgmls with the
# HTML 4.01 DTDs for whether a page is the HTML it says it is, mutt for the
# mail. Run as miles.
set -e
# Over telnet TERM is "network", which no terminal program knows.
TERM=vt100; export TERM
d=/tmp/readers-check.$$
mkdir $d
trap "rm -rf $d" 0

# nsgmls accepts a page that is HTML 4.01 Strict ...
cat > $d/good.html <<'PAGE'
<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01//EN"
        "http://www.w3.org/TR/html4/strict.dtd">
<html lang="en">
<head><title>A page</title></head>
<body><h1>A page</h1><p>Some words.</p></body>
</html>
PAGE
nsgmls -s $d/good.html

# ... and refuses one that is not: FONT is not in the strict DTD.
sed 's|<p>Some words.</p>|<p><font size="2">Some words.</font></p>|' $d/good.html > $d/bad.html
if nsgmls -s $d/bad.html 2>/dev/null; then
  echo "nsgmls accepted FONT in a strict page" >&2; exit 1
fi

# Lynx reads the same page, from the file: Apache is a later step.
lynx -dump -force_html $d/good.html > $d/page.txt
grep "Some words" $d/page.txt >/dev/null

mutt -v | grep "^Mutt 1\." >/dev/null
