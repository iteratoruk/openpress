describe="Install Postfix from potato so that it can send nothing to another machine: mail for an outside address is kept in /var/mail/kept, and root's mail goes to miles"

# The safety rule of this project is that no mail ever leaves the guest.
# Three things enforce it, and the check proves each:
#
#   1. master.cf offers no SMTP client. Without that service Postfix has
#      no program that opens a connection to another machine, whatever
#      main.cf comes to say.
#   2. default_transport is "kept", a pipe to /usr/local/sbin/keep-mail,
#      which appends the message to /var/mail/kept (mode 600, user mail).
#      So what Open Press sends can be read, addresses as written.
#   3. The SMTP server listens on 127.0.0.1 only.
#
# The package's own postinst writes a main.cf whose default transport is
# SMTP and starts Postfix with it. To leave no moment in which that
# configuration runs, the package is unpacked, both configuration files
# are written, and only then is it configured; dpkg is told to keep our
# master.cf (--force-confold), and the postinst leaves alone a main.cf
# that names daemon_directory. Its two questions (a world-writable mail
# drop: no; start now: no) are answered on its standard input.
#
# The host name is openpress.example.org: example.org is reserved by
# RFC 2606 (June 1999) and belongs to nobody.

verify() {
  guest_root --via telnet --timeout 120 "$(cat provision/checks/postfix.sh)"
}

apply() {
  guest_root --timeout 900 '
    set -e
    PATH=/usr/sbin:/sbin:$PATH
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND

    if ! dpkg -s postfix 2>/dev/null | grep "^Status: install ok installed" >/dev/null; then
      apt-get -y -d install postfix >/dev/null
      dpkg --unpack /var/cache/apt/archives/postfix_*.deb >/dev/null
    fi

    mkdir -p /etc/postfix
    echo openpress.example.org > /etc/mailname

    cat > /etc/postfix/main.cf <<"EOF"
# Postfix on the Open Press machine.  Written by provisioning step
# 86-postfix; see the notes there.  NOTHING LEAVES THIS MACHINE: the
# default transport keeps mail for outside addresses in /var/mail/kept,
# and master.cf offers no SMTP client.

queue_directory = /var/spool/postfix
command_directory = /usr/sbin
daemon_directory = /usr/lib/postfix
mail_owner = postfix

myhostname = openpress.example.org
myorigin = $myhostname
mydestination = $myhostname, localhost.$mydomain, localhost, openpress

inet_interfaces = localhost

alias_maps = hash:/etc/aliases
alias_database = hash:/etc/aliases

default_transport = kept
relayhost =
disable_dns_lookups = yes

local_destination_concurrency_limit = 2
default_destination_concurrency_limit = 10
EOF

    cat > /etc/postfix/master.cf <<"EOF"
# Postfix master process configuration on the Open Press machine.
# Written by provisioning step 86-postfix.  The line of the SMTP client
# ("smtp unix ... smtp") is left out on purpose and MUST NOT be put back:
# it is the only program that sends mail to another machine.  The
# package own file is master.cf.dpkg-dist.
#
# ==========================================================================
# service type	private	unpriv	chroot	wakeup	maxproc	command + args
# 		(yes)	(yes)	(yes)	(never)	(50)
# ==========================================================================
smtp	  inet	n	-	-	-	-	smtpd
pickup	  fifo	n	n	-	60	1	pickup
cleanup	  unix	-	-	-	-	0	cleanup
qmgr	  fifo	n	-	-	300	1	qmgr
rewrite	  unix	-	-	-	-	-	trivial-rewrite
bounce	  unix	-	-	-	-	0	bounce
defer	  unix	-	-	-	-	0	bounce
showq     unix	n	-	-	-	-	showq
error     unix	-	-	-	-	-	error
local	  unix	-	n	n	-	-	local
# Mail for every address that is not on this machine: one at a time, so
# that the messages do not run into each other in the file.
kept	  unix	-	n	n	-	1	pipe
    flags=F> user=mail argv=/usr/local/sbin/keep-mail
EOF

    cat > /usr/local/sbin/keep-mail <<"EOF"
#!/bin/sh
# The end of the road for mail addressed outside this machine: Postfix
# (transport "kept" in /etc/postfix/master.cf) gives the message on
# standard input and it is appended to one file, in mailbox format.
umask 077
exec cat >> /var/mail/kept
EOF
    chmod 755 /usr/local/sbin/keep-mail

    # The postinst runs newaliases, and makes /etc/aliases only when it
    # writes main.cf itself.
    if ! test -f /etc/aliases; then
      printf "# See man 5 aliases for format\npostmaster:\troot\n" > /etc/aliases
    fi

    if ! dpkg -s postfix | grep "^Status: install ok installed" >/dev/null; then
      printf "no\nn\n\n" | dpkg --force-confold --configure postfix
    fi

    if ! grep "^root:" /etc/aliases >/dev/null; then
      printf "root:\t\tmiles\n" >> /etc/aliases
    fi
    newaliases

    postfix check
    if ps ax | grep "[/]usr/lib/postfix/master" >/dev/null; then
      /etc/init.d/postfix reload
    else
      /etc/init.d/postfix start
    fi
    sleep 3'
}
