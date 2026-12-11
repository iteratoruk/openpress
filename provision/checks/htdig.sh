# ht://Dig as potato packages it, proved on two pages of miles's own that
# Apache serves from his public_html: htdig digs them, htmerge makes the
# index, and htsearch, run as a program and not as a CGI, answers from
# templates of the caller's choosing. Run as miles.
set -e
d=/tmp/htdig-check.$$
w=$HOME/public_html/htdig-check
mkdir -p $d $w
trap "rm -rf $d $w; rmdir $HOME/public_html 2>/dev/null || true" 0
chmod a+rx $HOME/public_html $w

test -x /usr/bin/htdig || { echo "no htdig"; exit 1; }
test -x /usr/bin/htmerge || { echo "no htmerge"; exit 1; }
test -x /usr/lib/cgi-bin/htsearch || { echo "no htsearch"; exit 1; }
# The package asks whether to make these and takes no answer for no.
test -f /usr/lib/htdig/word2root.db || { echo "no endings database: /usr/sbin/htdigconfig makes it"; exit 1; }
# The package's own sample of a search form is not left on the site.
test ! -e /var/www/search.html || { echo "/var/www/search.html is the package's sample form"; exit 1; }

cat > $w/index.html <<'PAGE'
<html><head><title>The first page</title></head>
<body>
<!--htdig_noindex--><p>Turnips in the banner.</p><!--/htdig_noindex-->
<p>The railway mania of 1845, and <a href="second.html">a second page</a>.</p>
</body></html>
PAGE
cat > $w/second.html <<'PAGE'
<html><head><title>Caf&#233; society &amp; its critics</title></head>
<body><p>Coffee houses &amp; the caf&#233; society of &lt;London&gt;, "so called" &#8212; and Tom's.</p></body></html>
PAGE
chmod a+r $w/*.html

cat > $d/conf <<CONF
database_dir:		$d
locale:			en_GB
no_excerpt_show_top:	true
start_url:		http://localhost/~miles/htdig-check/
limit_urls_to:		\${start_url}
synonym_db:		/usr/lib/htdig/synonyms.db
endings_root2word_db:	/usr/lib/htdig/root2word.db
endings_word2root_db:	/usr/lib/htdig/word2root.db
template_map:		Lines lines $d/match.txt
template_name:		lines
search_results_wrapper:	$d/wrapper.txt
nothing_found_file:	$d/nomatch.txt
start_highlight:	{{{
end_highlight:		}}}
CONF
printf 'matches $(MATCHES)\n$(HTSEARCH_RESULTS)\nend\n' > $d/wrapper.txt
printf 'match $%%(URL) $%%(TITLE) $%%(EXCERPT)\n' > $d/match.txt
printf 'matches 0\nend\n' > $d/nomatch.txt

htdig -i -c $d/conf
htmerge -c $d/conf > /dev/null

# A word of the first page finds it, and each part of the answer comes
# written as for an address, so that no title can break a line.
/usr/lib/cgi-bin/htsearch -c $d/conf 'words=railway' > $d/found.txt
grep "^matches 1" $d/found.txt > /dev/null || { echo "railway was not found once:"; cat $d/found.txt; exit 1; }
grep "^match http%3A%2F%2Flocalhost%2F~miles%2Fhtdig-check%2F The%20first%20page .*%7B%7B%7Brailway%7D%7D%7D" $d/found.txt > /dev/null || { echo "the match is not written as expected:"; cat $d/found.txt; exit 1; }
grep "^end" $d/found.txt > /dev/null || { echo "the answer has no end:"; cat $d/found.txt; exit 1; }

# What stands between the marks is not indexed.
/usr/lib/cgi-bin/htsearch -c $d/conf 'words=turnips' > $d/none.txt
grep "^matches 0" $d/none.txt > /dev/null || { echo "a word between the noindex marks was found:"; cat $d/none.txt; exit 1; }

# The second page was reached by its link.  With a locale of Latin-1 a
# letter written as a numeric reference is part of its word and is found
# by its byte (in the locale C the word would end before it).  The title
# comes back with its & < > as the page wrote them, as references; the
# excerpt comes back with those references escaped once more.  Whoever
# reads the answer must undo both.
/usr/lib/cgi-bin/htsearch -c $d/conf 'words=caf%E9' > $d/latin.txt
grep "^match .*second.html Caf%E9%20society%20%26amp%3B%20its%20critics .*%26amp%3Bamp%3B%20the%20%7B%7B%7Bcaf%E9%7D%7D%7D%20society%20of%20%26amp%3Blt%3BLondon%26amp%3Bgt%3B" $d/latin.txt > /dev/null || { echo "the Latin-1 word was not found, or the answer is not written as expected:"; cat $d/latin.txt; exit 1; }

# A word that is only in the title still gives the top of the page as
# its excerpt, not ht://Dig's own sentence in markup.
/usr/lib/cgi-bin/htsearch -c $d/conf 'words=critics' > $d/title.txt
grep "^match .*second.html .* %20%20Coffee%20houses" $d/title.txt > /dev/null || { echo "a word of the title alone gives no excerpt of the page:"; cat $d/title.txt; exit 1; }
echo "ht://Dig digs and searches"
