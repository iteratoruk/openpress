describe="Install cron from potato, which the base installation left out: Open Press removes ended sessions with it each night, and PostgreSQL's own maintenance waits in /etc/cron.d for it"

verify() {
  guest --via telnet 'test -x /usr/sbin/cron && ps ax | grep "[/]usr/sbin/cron" >/dev/null'
}

apply() {
  guest_root --timeout 600 '
    set -e
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get -y install cron >/dev/null
    ps ax | grep "[/]usr/sbin/cron" >/dev/null || /etc/init.d/cron start >/dev/null'
}
