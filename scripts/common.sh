# Shared settings. Sourced by the other scripts.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DIST="$ROOT/dist/current"          # mirror of .../potato/main/disks-i386/current
IMAGES="$ROOT/images"
DISK="${DISK:-$IMAGES/potato.qcow2}"
ISO="$IMAGES/install-media.iso"
FORGE="${FORGE:-$ROOT/forge}"          # work/ is the working copy, cvsroot/ the mirror

# Point the host's cvs at the repository on the dev server. The password file
# is kept in forge/ and not in the home directory: it holds only the guest's
# published password, in the scrambled form "cvs login" would have written.
forge_cvs_env() {
  export CVSROOT=":pserver:miles@127.0.0.1:2401/var/lib/cvs"
  export CVS_PASSFILE="$FORGE/.cvspass"
  [ -f "$CVS_PASSFILE" ] || echo "/1 $CVSROOT A:yZZ30 e" > "$CVS_PASSFILE"
}
FLAVOUR="compact"
BASE_URL="https://archive.debian.org/debian-archive/debian/dists/potato/main/disks-i386/current"

QEMU="${QEMU:-qemu-system-i386}"
MEM="${MEM:-512}"
# How the guest's processor is run: kvm runs its instructions on the host's
# processor, tcg translates every one in software. The guest sees the same
# Pentium III either way. kvm is used whenever /dev/kvm can be opened; with
# it a build takes about four minutes instead of over ten, provided the disk
# is driven by DMA (provisioning step 45-disk-dma). ACCEL=tcg forces the other.
if [ -z "${ACCEL:-}" ]; then
  if [ -r /dev/kvm ] && [ -w /dev/kvm ]; then ACCEL=kvm; else ACCEL=tcg; fi
fi
# The NIC the guest sees. Alternatives a 2.2 kernel can drive: pcnet, rtl8139.
NIC="${NIC:-ne2k_pci}"

md5_of() { md5sum "$1" | awk '{print $1}'; }
