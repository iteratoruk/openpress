# Install notes

What actually happened when the environment was first built, on
1 December 2026. Add to this whenever a rebuild behaves differently.

## Fetching

- `images-2.88/compact/rescue.bin` on archive.debian.org has md5
  `911ba5fc77d11609e1fd4d3d49148cf9`. Debian's own `md5sum.txt` lists
  `018e54190e9f35831c9d5825de14c37a`. The file is not used.
- Every other file in `fetch.sh` verified.

## Booting the installer

- Booted from `images-1.44/compact/rescue.bin`.
- Pressing Enter at `VFS: Insert root floppy disk to be loaded into RAM disk`
  before swapping the floppy ends in
  `Kernel panic: VFS: Unable to mount root fs on 02:00`. Swap first with
  `change floppy0 .../root.bin` in the QEMU monitor, then press Enter.
- The compact kernel has the NE2000 PCI driver built in. The card appears as
  `eth0: RealTek RTL-8029 found at 0xc000, IRQ 11`.

## Installer answers

- Installation medium for the kernel and modules: `cdrom`. The other choices
  offered were `/dev/fd0`, `/dev/fd1`, `mounted` and `network`.
- Configure Device Driver Modules: exited without loading anything.
- Hostname: `openpress`.
- Partitioning, swap size and the password options: _to be filled in._

## First boot

- PPP: no.
- APT configuration reported "Bad CD" (expected; the CD has no packages).
- The `http` method failed with 404 on
  `http://archive.debian.org/debian/dists/stable/main/binary-i386/Packages`.
  The archive has no `stable` name for potato.
- Fixed by hand: `/etc/apt/sources.list` contains one active line,
  `deb http://archive.debian.org/debian potato main contrib non-free`.
- `apt-get update` then fetched 923 kB of package lists for main, contrib and
  non-free.
