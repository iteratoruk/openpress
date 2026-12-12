describe="Install logcheck (and mailx, by which it writes) from potato, so that whatever is unusual in the system log is mailed to root each hour"

# How the machine is watched was decided on 12 December 2026: a morning
# report of Open Press's own (step 99) and logcheck. Potato's logcheck
# 1.1.1 reads /var/log/messages, syslog, auth.log, mail.log and
# daemon.log from where it left off, at two minutes past each hour, and
# mails root every line that /etc/logcheck/logcheck.ignore does not pass
# over. Open Press's warnings and errors are sent to syslog as local0
# (step 95) and so are in /var/log/syslog. It writes with the command
# "mail", which the package does not depend on and the machine did not
# have: mailx comes with it, and liblockfile1 with that. Postfix is the
# mail-transport-agent mailx asks for, so no other mailer is pulled in.
#
# The lines added to its list of what to pass over are in two parts,
# both read off this machine's own logs. What a machine of the press
# would have: the line of a night's copy that was made, which the
# morning report repeats; Postfix's lines about a letter that went as
# it should (the press sends many); the line sudo writes each time a
# paper is typeset. And what only this reconstruction has: the telnet
# and CVS connections from the host, guest-run's logging in and its su,
# the su of the tests and checks to the users the programs run as, and
# the lines of the tests and of provisioning's own checks. On a machine
# of the press a login and an su to root are exactly what logcheck is
# for; here there are hundreds a day.
#
# Postfix, as it comes, tells the biff service of every letter it
# delivers on the machine, there is no such service here, and it logs
# "warning: biff_notify: Connection refused" each time. logcheck's own
# letters are delivered on the machine: each would put a warning into
# the next, for ever. The step sets "biff = no" in main.cf, which
# changes nothing about where mail may go (step 86).

verify() {
  guest_root --via telnet "$(cat provision/checks/logcheck.sh)"
}

apply() {
  guest_root "$(cat <<'SCRIPT'
    set -e
    DEBIAN_FRONTEND=noninteractive apt-get -y install mailx logcheck
    # What is in the logs already is not news.
    for f in /var/log/messages /var/log/syslog /var/log/auth.log /var/log/mail.log /var/log/daemon.log; do
      if [ -f $f ]; then /usr/sbin/logtail $f >/dev/null; fi
    done
    if ! grep "^biff = no" /etc/postfix/main.cf >/dev/null; then
      printf "\n# No biff service runs here; without this every local delivery logs\n# a warning, which logcheck then mails (step 96-logcheck).\nbiff = no\n" >> /etc/postfix/main.cf
      postfix reload
      sleep 2
    fi
    f=/etc/logcheck/logcheck.ignore
    test -f $f.orig || cp -p $f $f.orig
    { cat $f.orig
      cat <<'IGNORE'
openpress-backup: done:
postfix/smtpd\[[0-9]*\]: (connect|disconnect) from 
postfix/smtpd\[[0-9]*\]: [0-9A-F]*: client=
postfix/pickup\[[0-9]*\]: [0-9A-F]*: uid=
postfix/cleanup\[[0-9]*\]: [0-9A-F]*: message-id=
postfix/qmgr\[[0-9]*\]: [0-9A-F]*: from=
postfix/(local|pipe)\[[0-9]*\]: [0-9A-F]*: to=.*status=sent
sudo: +tomcat : .*USER=typeset ; COMMAND=/usr/local/lib/openpress/typeset-as
-- MARK --
in\.telnetd\[[0-9]*\]: connect from 10\.0\.2\.2
cvs\[[0-9]*\]: connect from 10\.0\.2\.2
PAM_unix\[[0-9]*\]: \(login\) session (opened|closed) for user miles
PAM_unix\[[0-9]*\]: \(su\) session (opened|closed) for user (root|tomcat|typeset|postgres) by 
su\[[0-9]*\]: \+ (pts/[0-9]*|ttyS0|\?\?\?) (miles-root|root-tomcat|root-typeset|root-postgres)
openpress-backup-test:
provision: check[0-9]
IGNORE
    } > $f
    chmod 600 $f
SCRIPT
)"
}
