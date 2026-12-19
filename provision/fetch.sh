# Shell for the guest, put by a step in front of its own: "fetch URL FILE"
# brings a file from outside into the guest. A far end that refuses or
# does not answer is tried five times, half a minute apart, before the
# fetch fails: on 13 December 2026 the Debian archive refused one
# connection and the rebuild from the golden image failed for that alone
# (tests/provision-fetch.test.sh). The step still checks the file's sum.
fetch() {
  fetch_tries=1
  until python -c 'import urllib, sys; urllib.urlretrieve(sys.argv[1], sys.argv[2])' "$1" "$2"; do
    test $fetch_tries -lt 5 || return 1
    fetch_tries=`expr $fetch_tries + 1`
    sleep 30
  done
}
