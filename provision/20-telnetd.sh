describe="Install telnetd, for a second way in besides the serial console (host port 2323)"

verify() { guest --via telnet --timeout 30 true; }

apply() {
  guest_root --timeout 900 '
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get update && apt-get -y install telnetd'
}
