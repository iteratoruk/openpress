# Postfix is running, can send nothing to another machine, and keeps what
# is addressed to one in /var/mail/kept. Run as root.
#
# The message is addressed to a name under .invalid (RFC 2606), which no
# name server answers for: if this check is ever run against a Postfix that
# could send, there is still nowhere for the message to go.
set -e
PATH=/usr/sbin:/sbin:$PATH

ps ax | grep "[/]usr/lib/postfix/master" >/dev/null
postfix check

# Configured to deliver on this machine only.
test "`postconf -h default_transport`" = kept
test "`postconf -h inet_interfaces`" = localhost
test -z "`postconf -h relayhost`"

# No SMTP client is offered by the master, whatever main.cf says.
if grep "^[^#]*[ 	]smtp[ 	]*\$" /etc/postfix/master.cf; then
  echo "master.cf offers the SMTP client" >&2; exit 1
fi
if ps ax | grep "[p]ostfix/smtp\$"; then
  echo "an SMTP client is running" >&2; exit 1
fi

# The SMTP server listens to this machine and to nothing else.
netstat -ltn | grep "127\.0\.0\.1:25 " >/dev/null
if netstat -ltn | grep "0\.0\.0\.0:25 "; then
  echo "the SMTP server listens on every address" >&2; exit 1
fi

arrives() {    # MARK FILE: wait for the message to be in the file
  n=0
  until grep "^Subject: $1\$" "$2" >/dev/null 2>&1; do
    n=`expr $n + 1`
    if test $n -gt 30; then echo "no message $1 in $2" >&2; mailq >&2; return 1; fi
    sleep 1
  done
}

# A message to an outside address is kept, with its address as written.
mark=kept-$$-`date +%s`
printf "From: check@openpress.example.org\nTo: nobody@example.invalid\nSubject: $mark\n\nNothing leaves this machine.\n" |
  sendmail -f check@openpress.example.org nobody@example.invalid
arrives $mark /var/mail/kept
grep "^To: nobody@example.invalid\$" /var/mail/kept >/dev/null

# A message to root reaches the person who looks after the machine.
mark=root-$$-`date +%s`
printf "Subject: $mark\n\nFor whoever looks after the machine.\n" | sendmail root
arrives $mark /var/mail/miles

# Nothing is left waiting to be tried again.
mailq | grep "^Mail queue is empty" >/dev/null
