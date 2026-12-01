# Shared settings. Sourced by the other scripts.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DIST="$ROOT/dist/current"          # mirror of .../potato/main/disks-i386/current
IMAGES="$ROOT/images"
DISK="${DISK:-$IMAGES/potato.qcow2}"
ISO="$IMAGES/install-media.iso"
FLAVOUR="compact"
BASE_URL="https://archive.debian.org/debian-archive/debian/dists/potato/main/disks-i386/current"

QEMU="${QEMU:-qemu-system-i386}"
MEM="${MEM:-512}"
# The NIC the guest sees. Alternatives a 2.2 kernel can drive: pcnet, rtl8139.
NIC="${NIC:-ne2k_pci}"

md5_of() {
  if command -v md5sum >/dev/null 2>&1; then md5sum "$1" | awk '{print $1}'
  else md5 -q "$1"; fi
}
