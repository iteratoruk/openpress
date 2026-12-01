describe="Bring the base system up to the last potato point release (2.2r7)"

verify() { guest_root --timeout 120 'apt-get -s upgrade | grep -q "^0 packages upgraded"'; }

apply() {
  guest_root --timeout 1800 '
    DEBIAN_FRONTEND=noninteractive; export DEBIAN_FRONTEND
    apt-get update && apt-get -y upgrade'
}
