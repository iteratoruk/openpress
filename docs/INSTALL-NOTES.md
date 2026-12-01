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
- Partitioning, as `fdisk -l` shows it afterwards: `hda1`, bootable, type
  Linux, 5855661 blocks, mounted as `/`; `hda2`, an extended partition holding
  `hda5`, Linux swap, 433723 blocks. The swap is a logical partition, not the
  primary `hda2` the README suggests.
- The network is configured by DHCP: `pump -i eth0` is running in the
  installed system. It obtains 10.0.2.15, gateway 10.0.2.2 and name server
  10.0.2.3, the same values the README gives for a static configuration.
- The password options: _to be filled in._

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

## First headless session, 1 December 2026

Host: QEMU 10.2.1, `expect`, `telnet` and Python 3.14 present. Nothing had to
be installed on the host.

### What the machine did

`scripts/run.sh -display none` worked as written. Ports 2300, 2301, 2323,
2401 and 8080 were all listening on 127.0.0.1 as soon as QEMU started. The
serial console gave `Debian GNU/Linux 2.2 openpress ttyS0` and a `login:`
prompt within about ten seconds; nothing is printed there during the boot
itself, because the kernel's console is the screen only.

Logging in as `miles` on port 2300 and `su` to root worked at the first
attempt. The line is 9600 baud, 8 bits, with echo and XON/XOFF flow control
on, and reports a terminal of 0 rows and 0 columns.

`shutdown -h now` from the serial line printed the broadcast message and then
nothing more on port 2300. The screen ended with `Unmounting local
filesystems... done.` and `Power down.`; the README and CLAUDE.md had said
"halted". QEMU kept running, as predicted, and `quit` on port 2301 ended it.

### Where the machine differed from what was written

The final message is `Power down.`, not "halted". Debian's halt script asks
for a power-off, the kernel has no power management, prints the message and
carries on idling.

The console is a 640x480 graphics screen with the penguin logo, not a text
screen. Reading video memory through the monitor (`xp` at 0xb8000) returns
only 0xff. The monitor's `screendump` works with `-display none` and is the
only way to see the screen. The cursor blinks, and the screen blanks itself
after some minutes of idleness, so pictures of an idle screen are not all
alike.

`init` stops restarting a getty that it has had to start more than ten times
in two minutes: `INIT: Id "T0" respawning too fast: disabled for 5 minutes`.
The first version of `guest-run` logged in and out for every command and hit
this on its ninth run. It now leaves `miles` logged in on the serial line.

While the getty was disabled nothing in the guest was reading the serial
line, and QEMU then did not notice that the helper had disconnected: `info
chardev` still showed the old caller, and new connections to port 2300 were
accepted by the host but never served, so they timed out. It cleared itself
when the getty came back.

QEMU's forwarded ports accept connections whether or not the guest answers.
`nc -z 127.0.0.1 2323` succeeded after the guest had powered down.

`/etc/hosts.deny` contains `ALL: PARANOID`. Connections forwarded by QEMU
arrive from 10.0.2.2, which has no name, and are let through.

The archive is potato 2.2r7, dated 12 July 2002 in its `Release` file, a year
later than the "mid-2001" the documents assumed. The base system installed
from `base2_2.tgz` was behind it by nine packages.

### What was installed

`telnetd` 0.16-4potato.3, which added itself to `/etc/inetd.conf`. Then, in
one `apt-get -y install` with `DEBIAN_FRONTEND=noninteractive`: `gcc`
2.95.2-13.1, `make` 3.79.1-1.potato.1, `cvs` 1.10.7-9, `python-base`
1.5.2-10potato11 and `libc6-dev` 2.1.3-20. `libc6-dev` was added to the four
asked for because `gcc` only recommends it and cannot build a program without
it. The dependencies that came along were `cpp`, `binutils`, `zlib1g`,
`perl-5.005` and `debconf`, which replaced `debconf-tiny`; and `libc6` and
`locales` went from 2.1.3-19 to 2.1.3-20, because `libc6-dev` requires the
identical version. 12.2 MB were fetched.

The `cvs` package did not create a repository or a pserver entry in
`inetd.conf`; it left only `/etc/cvs-cron.conf`.

Checked afterwards: a C program compiled with `gcc -Wall` through a Makefile
and ran; `python` reports 1.5.2 built with GCC 2.95.2; `cvs --version`
reports 1.10.7 (client/server); `dpkg --audit` reports nothing.

Seven packages remain behind the archive and were left alone: `gzip`,
`ncurses-base`, `ncurses-bin`, `libncurses5`, `libstdc++2.10`, `telnet` and
`modconf`.

### Looking things up in the archive

`https://archive.debian.org/debian/dists/potato/Contents-i386.gz` lists every
file in every potato package (355478 lines). It is in the top level of the
distribution, not under `main/`. Searching it on the host answers "which
package has this file" without installing anything in the guest.

## Next: the Blackdown JDK

Nothing here has been started. It is the plan for the next session.

The first job is on the host and is about provenance, not software. Establish
from a period source which Blackdown Java 2 release candidates existed on 31
January 2000, and under what file names. Recollection suggests a 1.2.2
release candidate around the turn of the year, but recollection is exactly
what this project does not rely on: the Blackdown announcements, the
java-linux mailing list archive, or the dated directory listings of a mirror
preserved by the Internet Archive are the evidence to look for. Then find a
surviving copy of that exact tarball, record its name, size, source and
checksum in this repository as `fetch.sh` does for the installer, and, if
possible, confirm the checksum against a second independent copy. This is a
point at which to stop and ask, because it brings something into the guest
from outside potato.

What the guest already has for it: glibc 2.1.3, which meets the stated
requirement of 2.1.2 or later, and `libstdc++2.10`. Potato also offers
`libstdc++2.9-glibc2.1` 2.91.66-4 in case the JDK was linked against the
older C++ library, `bzip2` 0.9.5d-2 for unpacking, and `xlib6g`
3.3.6-11potato32 if the JDK's libraries turn out to need X even without a
display. Read the JDK's own README for its stated requirements before
installing any of them.

Getting the tarball in is a small decision of its own. The guest has no
`wget` yet (potato has 1.5.3) but does have `ftp`. The plainest route is to
serve the file from the host on a loopback-only port and fetch it from the
guest at 10.0.2.2. `guest-run` is not a file transfer tool: it carries text.

Then, in order, each step a separate observation: unpack under `/usr/local`
as root; run `java -version`; compile and run a one-class program with
`javac`; repeat with green threads and with native threads; repeat with the
JIT compiler on and off. The guide already expects the JIT to be unreliable.
Emulation adds its own risks: a JVM of that age may make assumptions about
timing, signals or the processor that QEMU's Pentium III does not meet, so a
failure needs to be told apart from a wrong tarball before anything is
concluded. Record which combination is stable in section 6 of the guide and
strike the question from section 16.

Before any of that, take a copy of `images/potato.qcow2` with the guest shut
down, so that a failed experiment can be thrown away.
