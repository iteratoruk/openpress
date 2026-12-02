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

  GUEST_VIA=telnet scripts/guest-put "dist/jdk/$JDK_FILE" "/tmp/$JDK_FILE"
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
