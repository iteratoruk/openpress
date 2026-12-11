#!/bin/sh
# Stands in for htsearch in the tests of SEARCH-1: given a query as its
# one argument it answers as htsearch 3.1.5 does with Open Press's
# templates (provision/checks/htdig.sh shows the real one doing so).
echo "Content-type: text/html"
echo
case "$1" in
"words=railway&page=1"|"words=railway%20caf%E9&page=1")
    echo "matches 12"
    echo "page 1"
    echo "pages 2"
    echo "match http%3A%2F%2Flocalhost%2Fworks%2F1999.1%2F0001 The%20Speculative%20Public%3A%20Who%20Bought%20%26lt%3BRailway%26gt%3B%20Shares%20%26amp%3B%20Why%3F%20-%20Open%20Press %20%20The%20%7B%7B%7Brailway%7D%7D%7D%20mania%20of%201845%20%26amp%3Bamp%3B%20after%2C%20in%20%26amp%3Blt%3BLondon%26amp%3Bgt%3B%20and%20%26quot%3Bcaf%E9%26quot%3B%20society%2C%20by%20%7B%7B%7BRailway%7D%7D%7D%20men.%20"
    echo
    echo "match http%3A%2F%2Flocalhost%2F Open%20Press %20%20Open%20Press%20publishes%20scholarly%20journals%20on%20the%20web."
    echo
    echo "end"
    ;;
"words=railway&page=2")
    echo "matches 12"
    echo "page 2"
    echo "pages 2"
    echo "match http%3A%2F%2Flocalhost%2Fjournals%2Fstubbs The%20Stubbs%20Review%20-%20Open%20Press %20%20Papers%20on%20the%20%7B%7B%7Brailway%7D%7D%7D%20age."
    echo
    echo "end"
    ;;
"words=schematic&page=1")
    echo "matches 1"
    echo "page 1"
    echo "pages 1"
    echo "match http%3A%2F%2Flocalhost%2Fworks%2F1999.1%2F0001 A%20Paper ...%3Bquot%3B%20calls%20it%20%7B%7B%7Bschematic%7D%7D%7D.%20Signed%20by%20Hannah%2C%20%26amp%3Bquo..."
    echo "end"
    ;;
words=turnips*)
    echo "matches 0"
    echo "end"
    ;;
words=arguments*)
    echo "matches 1"
    echo "page 1"
    echo "pages 1"
    echo "match http%3A%2F%2Flocalhost%2F $# none"
    echo "end"
    ;;
words=slow*)
    exec sleep 30
    ;;
*)
    echo "<html><body>Unable to read word database file</body></html>"
    ;;
esac
