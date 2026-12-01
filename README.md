# openpress-env-emulation

Scripts to build a Debian 2.2 "potato" machine under QEMU, as the single
development host for Open Press 1.0.0.

The approach is to run the real potato installer once, keep the result as a
golden disk image, and script everything around it. The installer formats the
disk with its own period `mke2fs`, writes its own `fstab` and network
configuration, and installs its own boot loader, so nothing has to be guessed
from the host side.

**Status.** The build scripts (`fetch.sh`, `mkiso.sh`, `mkdisk.sh`,
`install.sh`) have each been used once, by hand; `docs/INSTALL-NOTES.md`
records what happened. `run.sh` and the helpers for working in the guest have
been used headless and are covered by the tests in `tests/`. The installer
walkthrough below follows the step order in the potato install manual; its
finer details are from memory. Correct this file when the machine disagrees.

## Prerequisites

- `qemu-system-i386` and `qemu-img`
- `curl`
- `xorriso` (or `genisoimage` / `mkisofs`)

## Build

```
scripts/fetch.sh      # download and verify the installer files into dist/
scripts/mkiso.sh      # pack them into images/install-media.iso
scripts/mkdisk.sh     # create images/potato.qcow2 (6 GB, blank)
scripts/install.sh    # boot the installer
```

If you already have `base2_2.tgz`, put it at `dist/current/base2_2.tgz` before
running `fetch.sh` and it will be verified instead of downloaded.

Before installing, look at `dist/current/compact/kernel-config` and
`dist/current/compact/install.bat`. The first says which drivers are built into
the installer kernel (check `CONFIG_NE2K_PCI`); the second shows the kernel
arguments Debian itself used to start the installer.

`scripts/fetch-jdk.sh` separately downloads and verifies the Blackdown Java 2
SDK 1.2.2 release candidates into `dist/jdk/`; `docs/INSTALL-NOTES.md` says
how the JDK was installed in the guest.

## Installer walkthrough

`install.sh` boots the 1.44 MB rescue floppy and puts the QEMU monitor on the
terminal you launched it from. At the `boot:` prompt in the QEMU window press
Enter. The kernel boots and stops at `VFS: Insert root floppy disk to be loaded
into RAM disk and press ENTER`. Swap the floppy **before** pressing Enter: type
the `change floppy0 ...` command that `install.sh` printed into the terminal,
confirm with `info block` that `floppy0` now names `root.bin`, and only then
press Enter in the QEMU window. Pressing Enter with the rescue floppy still in
the drive ends in `Kernel panic: VFS: Unable to mount root fs`; if that
happens, quit and start again.

The installer kernel has the NE2000 PCI driver built in and finds the card as
`eth0` during boot, so no network module needs loading later.

The single 2.88 MB boot image is not used: the copy on archive.debian.org does
not match the archive's own checksum list.

Then, in the installer's main menu:

1. **Configure the keyboard.**
2. **Partition a hard disk**: `/dev/hda`. Make `hda1` type Linux, bootable,
   everything except the last 256 MB; make `hda2` type Linux swap. Write.
3. **Initialize and activate a swap partition**: `hda2`.
4. **Initialize a Linux partition**: `hda1`, mounted as `/`. It asks about
   "Pre-2.2 Linux Kernel Compatibility"; either answer works here.
5. **Install Operating System Kernel and Modules**: choose `cdrom`,
   `/dev/hdc`. It asks for the Debian archive path and accepts the default, a
   list, or a path typed by hand. The files are under
   `dists/potato/main/disks-i386/current` (also reachable as `dists/stable/...`).
6. **Configure Device Driver Modules**: only needed if the network card is
   not built in. If so: `net`, then `ne2k-pci`.
7. **Configure the network**: pick a hostname. QEMU's built-in network uses
   fixed addresses:

   | Setting | Value |
   |---|---|
   | IP address | 10.0.2.15 |
   | Netmask | 255.255.255.0 |
   | Gateway | 10.0.2.2 |
   | DNS server | 10.0.2.3 |

8. **Install the Base System**: from the CD again; give the path to
   `base2_2.tgz` if it is not found automatically.
9. **Configure the Base System**: time zone.
10. **Make Linux Bootable Directly From Hard Disk**: install LILO in the
    master boot record of `/dev/hda`.
11. Skip the boot floppy. When it offers to reboot, **quit QEMU instead**,
    because `install.sh` would boot the floppy again.

Then start the installed system:

```
scripts/run.sh
```

## First boot

`base-config` runs automatically and asks, in order: MD5 passwords, shadow
passwords (say yes), the root password, an ordinary user, whether to remove
PCMCIA (yes), PPP (no), and the APT sources.

The APT step does not work as offered. It first reports "Bad CD", which is
correct: the installer CD holds no packages. Its `http` option then asks the
mirror for `dists/stable/...`, which archive.debian.org answers with 404,
because the archive files potato under its codename only. Get out of the APT
step, log in as root, and put this single line in `/etc/apt/sources.list`:

```
deb http://archive.debian.org/debian potato main contrib non-free
```

Skip `tasksel` and `dselect` for now. Then check the network:

```
apt-get update
```

Once that works, enable the serial console (next section) so that every copy
of the image can be reached from the host without the QEMU window. Then shut
down with `shutdown -h now`. The installed kernel has no power management, so
the guest stops at the message `Power down.` and QEMU keeps running; quit QEMU
at that point. Then keep a copy of the disk as the golden image:

```
cp images/potato.qcow2 images/potato-base.qcow2
```

## Getting a console from the host

`run.sh` exposes the guest's first serial port as a telnet server on
`127.0.0.1:2300`. To get a login prompt there, uncomment the serial `getty`
line in the guest's `/etc/inittab` (it mentions `ttyS0`), then run `telinit q`.
From the host:

```
telnet 127.0.0.1 2300
```

This works even when guest networking is broken. Root may be refused on the
serial line; log in as the ordinary user and use `su`.

The QEMU monitor is on `127.0.0.1:2301` in the same way. After the guest has
printed `Power down.`, connect there and type `quit` to stop the virtual
machine.

## Working in the guest from the host

With the guest running headless (`scripts/run.sh -display none`):

```
scripts/guest-run 'uname -a'                    # as miles, on the serial console
scripts/guest-run --via telnet --root 'id'      # as root, through telnetd
scripts/qemu-monitor 'info status'              # a QEMU monitor command
scripts/guest-screen /tmp/screen.png            # a picture of the guest's screen
```

`guest-run` prints the command's output and exits with its status; its own
comment explains how and what the limits are. `--via telnet` needs `telnetd`
in the guest (`apt-get install telnetd`), which QEMU forwards to host port
2323. CLAUDE.md has the procedure for stopping the guest safely and the
things about the serial console that are easy to get wrong.

`tests/guest-run.test.sh`, `tests/guest-run.test.sh telnet` and
`tests/monitor.test.sh` check the helpers against a running guest. They need
Python 3 on the host and nothing else.

## If something does not work

- **The floppy swap is awkward or fails.** `scripts/install.sh --direct` hands
  the kernel and root image straight to QEMU with no floppies. This is
  experimental: the kernel arguments are assumed, so compare them with
  `dist/current/compact/install.bat`.
- **No network card found.** Try another model: `NIC=pcnet scripts/install.sh`
  (module `pcnet32`) or `NIC=rtl8139` (module `rtl8139`).
- **The kernel sees less memory than QEMU provides.** Type `linux mem=512M`
  at the `boot:` prompt.
- **A checksum mismatch in `fetch.sh`.** Compare against
  `dist/current/md5sum.txt`, which is Debian's own list.

## Not in git

`dist/` and `images/` are ignored. Everything in `dist/` is re-downloadable and
checksummed; `images/potato-base.qcow2` is the one artefact worth backing up
somewhere outside the repository.
