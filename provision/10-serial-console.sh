describe="Send kernel and boot messages to the serial line, so the host can watch the machine start and stop"

verify() { guest 'grep -q "console=ttyS0" /proc/cmdline'; }

apply() {
  # The last console named becomes /dev/console, so the boot scripts'
  # messages follow the kernel's to the serial line.
  guest_root '
    set -e
    if ! grep -q "^append=.*console=ttyS0" /etc/lilo.conf; then
      cp -p /etc/lilo.conf /etc/lilo.conf.orig
      sed "s|^# append=\"\"|append=\"console=tty0 console=ttyS0,9600\"|" /etc/lilo.conf.orig > /etc/lilo.conf
      grep -q "^append=.*console=ttyS0" /etc/lilo.conf
    fi
    lilo
    nohup sh -c "sleep 3; shutdown -r now" >/dev/null 2>&1 &'
  sleep 15
  wait_for_guest
}
