describe="Install the Blackdown Java 2 SDK 1.2.2 RC4 of January 2000 in /usr/local (not a Debian package)"

JDK_FILE=jdk-1.2.2-RC4-linux-i386-glibc-2.1.2.sh
JDK_MD5=88d714fbb4ff60696e029126b54a6db5

# Through telnetd, which logs in afresh each time: /etc/profile is read at
# login, and the serial console stays logged in from before the change.
verify() { guest --via telnet 'java -version 2>&1 | grep -q "build Linux_JDK_1.2.2_RC4"'; }

apply() {
  if [ "${JDK_LICENCE:-}" != accept ]; then
    cat >&2 <<MSG
The JDK's installer shows Sun's binary code licence and asks for agreement
before it unpacks. Read it first:

    sed -n '/^more/,/^EOF/p' dist/jdk/$JDK_FILE | less

and, if you agree to it, run this again as

    JDK_LICENCE=accept scripts/provision.sh
MSG
    return 1
  fi
  scripts/fetch-jdk.sh

  # The guest reaches the host's loopback interface as 10.0.2.2. Serve the
  # file there for as long as the guest needs to fetch it, and no longer.
  python3 -I -m http.server 8099 --bind 127.0.0.1 --directory dist/jdk >/dev/null 2>&1 &
  local server=$!
  trap "kill $server 2>/dev/null" RETURN
  sleep 1

  guest --timeout 900 "
    set -e
    cd /tmp
    python -c 'import urllib; urllib.urlretrieve(\"http://10.0.2.2:8099/$JDK_FILE\", \"$JDK_FILE\")'
    test \"\`md5sum < $JDK_FILE | cut -c1-32\`\" = $JDK_MD5"
  guest_root --timeout 1800 "
    set -e
    cd /usr/local
    echo yes | sh /tmp/$JDK_FILE > /tmp/jdk-install.log 2>&1
    rm -f /tmp/$JDK_FILE
    if ! grep -q jdk1.2.2 /etc/profile; then
      cp -p /etc/profile /etc/profile.orig
      cat >> /etc/profile <<'END'

# Java 2 SDK (Blackdown 1.2.2 RC4)
PATH=\"/usr/local/jdk1.2.2/bin:\$PATH\"
export PATH
END
    fi"
}
