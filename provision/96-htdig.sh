describe="Install ht://Dig, the search engine, from potato, with its endings database made and its sample search page taken off the site"

# Open Press's search is ht://Dig (docs/OPEN-PRESS.md, section 8): htdig
# digs the public pages each night and htsearch answers from the index.
# Potato's package is 3.1.5, the security release of 25 February 2000; in
# January the same site would have had 3.1.4. Its documentation is the
# package htdig-doc, read under /usr/share/doc/htdig-doc/html.
#
# The package's maintainer script asks on standard input whether to make
# the endings database, and being run with sh -e it stops at the end of
# file it is given instead of an answer. apt-get hands the script no
# standard input whatever its own is (tried 11 December 2026: "echo n |
# apt-get install" fails the same way), so the installation ends with the
# package unpacked and not configured; dpkg does hand its standard input
# on, and "echo n | dpkg --configure htdig" finishes it.
# /usr/sbin/htdigconfig, which the question offers as the other way, then
# makes the database. The script also copies a sample search form to
# /var/www/search.html, which Apache would serve to anybody; it is
# removed. What is dug, and how the answers are written, is Open Press's
# own configuration, installed by step 99.

verify() {
  guest --via telnet --timeout 300 "$(cat provision/checks/htdig.sh)"
}

apply() {
  guest_root --timeout 1800 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install htdig htdig-doc >/dev/null 2>&1 ||
      echo n | dpkg --configure htdig >/dev/null
    /usr/sbin/htdigconfig >/dev/null
    rm -f /var/www/search.html'
}
