describe="Install JUnit 2 of January 1999 in /usr/local/junit2 (not a Debian package)"

JUNIT_SUM=692e821f5646b0b4e8fcb76aa623d26a

# In place when JUnit passes the tests that come with it.
verify() {
  guest --via telnet --timeout 120 '
    cd /usr/local/junit2 2>/dev/null || exit 1
    java -classpath /usr/local/junit2/junit.jar:/usr/local/junit2 junit.textui.TestRunner junit.tests.AllTests 2>&1 | grep "^OK" >/dev/null'
}

apply() {
  scripts/fetch-junit.sh
  GUEST_VIA=telnet scripts/guest-put dist/junit/junit2.zip /tmp/junit2.zip
  # Potato's base system has no unzip; the JDK's jar reads the same format.
  guest_root --timeout 600 "
    set -e
    test \"\`md5sum < /tmp/junit2.zip | cut -c1-32\`\" = $JUNIT_SUM
    cd /usr/local
    rm -rf junit2
    /usr/local/jdk1.2.2/bin/jar xf /tmp/junit2.zip
    test -f junit2/junit.jar
    chown -R root.staff junit2
    chmod -R a+rX junit2
    rm -f /tmp/junit2.zip"
}
