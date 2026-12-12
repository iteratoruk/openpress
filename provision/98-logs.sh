describe="Turn over each week the logs that no package does: PostgreSQL's, Tomcat's, mod_jserv's and the file of kept mail (/etc/cron.weekly/local-logs)"

# Potato's packages turn over their own logs (sysklogd the system log
# and with it /var/log/openpress.log, apache its access and error
# logs). Four files on this machine belong to no such arrangement and
# only grow: /var/log/postgres.log, which the package's start script
# appends to and nothing rotates (28 MB after ten days of builds here);
# /var/log/tomcat/tomcat.log, Tomcat not being a package;
# /var/log/apache/mod_jserv.log, which apache's cron script does not
# know of; and /var/mail/kept, this reconstruction's stand-in for mail that leaves,
# which holds the links of every letter. Open Press's own daily logs
# are its own business (step 99, note HOUSE-1).
#
# The programs hold their logs open, appending, so a log is copied and
# then emptied where it lies; moved, it would go on being written under
# its new name. A line written between the copy and the emptying is
# lost. savelog, which potato uses for this, moves.

verify() {
  guest_root --via telnet "$(cat provision/checks/logs.sh)"
}

apply() {
  guest_root "$(cat <<'SCRIPT'
    set -e
    cat > /etc/cron.weekly/local-logs <<'LOGS'
#!/bin/sh
# The logs that no package turns over (provisioning step 98-logs):
# PostgreSQL's, Tomcat's, mod_jserv's, and the file in which mail for
# outside addresses is kept on this machine.
#
# Their programs hold them open and append, so a log is copied and then
# emptied where it lies, never moved; a line written between the two is
# lost.  Four old ones are kept, all but the newest compressed.  An
# empty log is left alone.  Given names of files, it turns those over
# and not its own four.

turn() {
    f=$1
    [ -s "$f" ] || return 0
    rm -f "$f.3.gz"
    if [ -f "$f.2.gz" ]; then mv "$f.2.gz" "$f.3.gz"; fi
    if [ -f "$f.1.gz" ]; then mv "$f.1.gz" "$f.2.gz"; fi
    if [ -f "$f.0" ]; then gzip -9 "$f.0" && mv "$f.0.gz" "$f.1.gz"; fi
    cp -p "$f" "$f.0" && : > "$f"
}

if [ $# -gt 0 ]; then
    for named in "$@"; do
        turn "$named"
    done
    exit 0
fi

turn /var/log/postgres.log
turn /var/log/tomcat/tomcat.log
turn /var/log/apache/mod_jserv.log
turn /var/mail/kept
LOGS
    chown root.root /etc/cron.weekly/local-logs
    chmod 755 /etc/cron.weekly/local-logs
SCRIPT
)"
}
