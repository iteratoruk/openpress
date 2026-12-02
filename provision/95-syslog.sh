describe="Have syslogd accept messages by datagram and keep those of facility local0 in /var/log/openpress.log"

# Java can reach syslogd only over UDP: it has no Unix-domain sockets, so
# /dev/log is closed to it. In the story the Java programs send to the log
# host; here the one machine is the log host. UDP port 514 is open inside
# the guest only: QEMU forwards no UDP port to it.

verify() {
  guest_root --via telnet "$(cat provision/checks/syslog.sh)"
}

apply() {
  guest_root '
    set -e
    f=/etc/init.d/sysklogd
    if ! grep "^SYSLOGD=\"-r\"" $f >/dev/null; then
      test -f $f.orig || cp -p $f $f.orig
      sed "s/^SYSLOGD=\"\"/SYSLOGD=\"-r\"/" $f.orig > $f
      grep "^SYSLOGD=\"-r\"" $f >/dev/null
    fi
    f=/etc/syslog.conf
    if ! grep "^local0\." $f >/dev/null; then
      test -f $f.orig || cp -p $f $f.orig
      printf "\n# Open Press and the Iterator libraries: warnings and errors.\nlocal0.*\t\t\t/var/log/openpress.log\n" >> $f
    fi
    /etc/init.d/sysklogd restart
    sleep 3'
}
