describe="Create the CVS repository in /var/lib/cvs (restored from forge/cvsroot if there is a mirror) and serve it by pserver on port 2401"

verify() {
  guest --via telnet 'cvs -d /var/lib/cvs checkout -p CVSROOT/modules >/dev/null 2>&1 &&
                      grep -q "^cvspserver" /etc/inetd.conf'
}

apply() {
  # The repository belongs to miles. The pserver starts as root, checks the
  # password against the system's, and then becomes the user who logged in.
  guest_root '
    set -e
    mkdir -p /var/lib/cvs
    chown miles.src /var/lib/cvs
    chmod 2775 /var/lib/cvs'

  if [ -d "$FORGE/cvsroot/CVSROOT" ]; then
    echo "restoring the repository from $FORGE/cvsroot"
    local tarball
    tarball="$(mktemp --suffix=.tar.gz)"
    tar -C "$FORGE/cvsroot" --owner=0 --group=0 -czf "$tarball" .
    GUEST_VIA=telnet scripts/guest-put "$tarball" /tmp/cvsroot.tar.gz
    rm -f "$tarball"
    guest --via telnet --timeout 600 '
      set -e
      cd /var/lib/cvs
      gzip -dc /tmp/cvsroot.tar.gz | tar xf -
      rm -f /tmp/cvsroot.tar.gz
      # History files are kept read-only; git does not remember that.
      find . -name "*,v" -exec chmod 444 {} \;
      # git keeps no empty directories, and CVS wants this one.
      test -d CVSROOT/Emptydir || mkdir CVSROOT/Emptydir'
  else
    guest --via telnet 'cvs -d /var/lib/cvs init'
  fi

  guest_root '
    set -e
    grep -q "^cvspserver" /etc/inetd.conf ||
      /usr/sbin/update-inetd --add "cvspserver	stream	tcp	nowait	root	/usr/sbin/tcpd	/usr/bin/cvs -f --allow-root=/var/lib/cvs pserver"
    grep -q "^cvspserver" /etc/inetd.conf'
}
