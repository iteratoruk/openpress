# Install notes

What actually happened when the environment was first built, on
1 December 2026. Add to this whenever a rebuild behaves differently.

These are working notes, kept while the machine and Open Press were built
with Claude Code in December 2026. "The user" is the author of this
repository, who took the decisions; "our recommendation" is what Claude
advised, and "I" is Claude. Where an entry weighs a choice by what a DBA, a
system administrator, a lawyer or an editor of 1999 would have said, those
are positions set out for the argument. No such people were consulted.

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
  `hda5`, Linux swap, 433723 blocks. This layout was improvised and carries no
  authority; the README's two primary partitions are the reference.
- The network is configured by DHCP: `pump -i eth0` is running in the
  installed system. It obtains 10.0.2.15, gateway 10.0.2.2 and name server
  10.0.2.3, the same values the README gives for a static configuration.
- The password options: MD5 passwords no, shadow passwords yes, as the
  README's step 14 has them (seen when the install was repeated, below; what
  was answered the first time was not noted).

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

## Second session, 1 December 2026: serial console, upgrade, JDK

### Kernel messages on the serial line

`/etc/lilo.conf` had a commented `# append=""` line. It now reads
`append="console=tty0 console=ttyS0,9600"`, `lilo -v` reported `Added Linux *`,
and the original is kept as `/etc/lilo.conf.orig`. After a reboot
`/proc/cmdline` carries both arguments and port 2300 shows the whole boot,
from `Linux version 2.2.19-compact` to the login prompt, and the whole
shutdown down to `Power down.`. Because `ttyS0` is named last it is also
`/dev/console`, so the boot scripts' own messages now go to the serial line
and no longer to the screen. `scripts/stop.sh` relies on this.

### Upgrade

`apt-get -y upgrade` brought the seven remaining packages up to the archive:
`gzip` 1.2.4-33.1, `ncurses-base`, `ncurses-bin` and `libncurses5`
5.0-6.0potato2, `libstdc++2.10` 2.95.2-13.1, `telnet` 0.16-4potato.3 and
`modconf` 0.2.26.14.1.

### The Blackdown JDK: provenance

The dates below were established from period sources, not from memory: the
java-linux mailing list archive, Linux Weekly News, and the Internet
Archive's captures of blackdown.org and of the mirror at tux.org.

| Release | Date | Source |
|---|---|---|
| 1.2 pre-release 2 | June 1999 | Blackdown status page of 5 September 1999 |
| 1.2.2 RC1, RC2 | about 26 November 1999 | java-linux list; RC1 was withdrawn at once |
| 1.2.2 RC3 | built 6 December, announced 7 December 1999 | Announcement on the list; LWN, 9 December 1999 |
| 1.2.2 RC4 | built 27 January, on the mirrors 28 January 2000 | Mirror README dated 2000/01/28; LWN, 3 February 2000 |
| 1.2.2 final | 31 July 2000 | Announcement on the list |

RC4 was therefore the current release on 31 January 2000, by three days, and
RC3 had been current for the two months before. Sun's own Java 2 SDK for
Linux was announced on 7 December 1999 as well, but no surviving copy of it
was found, and it was not needed.

The only surviving copies found are the Internet Archive's captures of
`ftp.tux.org/pub/java/JDK-1.2.2/i386/`. Of RC4 only the self-extracting
`jdk-1.2.2-RC4-linux-i386-glibc-2.1.2.sh` was captured, not the `.tar.bz2`;
Blackdown's README says the two have the same content. Its MD5,
`88d714fbb4ff60696e029126b54a6db5`, matches Blackdown's published
`jdk-1.2.2-RC4-glibc-2.1.2.md5`. The RC3 tarball,
`jdk-1.2.2-RC3-linux-i386.tar.bz2`, MD5 `3a95c8b334dd90e742aa8772a56675b6`,
also matches its published sum and is kept in `dist/jdk/` as a fallback; it
has not been put in the guest. `scripts/fetch-jdk.sh` downloads and verifies
both.

### The Blackdown JDK: installation

The installer was served from the host by `python3 -m http.server 8099 --bind
127.0.0.1` in `dist/jdk/` and fetched in the guest from `http://10.0.2.2:8099/`
with Python 1.5.2's `urllib.urlretrieve`; `md5sum` in the guest gave the same
sum. Nothing else had to be installed for the transfer.

The installer is a shell script that shows Sun's licence, asks for agreement,
checks itself with `/usr/bin/sum` and unpacks with an `unzip` it carries
inside itself. It was run as root in `/usr/local` as
`echo yes | sh jdk-1.2.2-RC4-linux-i386-glibc-2.1.2.sh`, which answers the
licence question; that is, Sun's binary licence of the time was accepted. It
created `/usr/local/jdk1.2.2`, 46724 kB, with files dated 27 January 2000.
No package from potato was needed: not `bzip2`, not `unzip`, not the older
`libstdc++`.

`/etc/profile` now ends by putting `/usr/local/jdk1.2.2/bin` at the front of
`PATH`; the original is `/etc/profile.orig`.

### The Blackdown JDK: what it does under emulation

`java -version` answers in all four modes: native or green threads
(`THREADS_FLAG`), JIT on or off (`JAVA_COMPILER=NONE`). The default is
`Classic VM (build Linux_JDK_1.2.2_RC4, native threads, sunwjit)`.

A trial program was compiled by `javac` and run in each mode. It sorts and
counts 50000 integers in the collection classes, runs twenty threads against
one monitor with `wait` and `notifyAll`, sets a bean property through
`java.beans.Introspector`, takes a SHA-1 digest, multiplies `BigDecimal`s,
talks to itself over a loopback socket, writes and reads a file, and does two
million square roots. Every mode gave the right answers, including the
standard SHA-1 of "abc", in seven runs out of seven (one after compiling,
then six in a row). A run takes between 7.6 and 9.0 seconds; the JIT saves
about a second, and green threads are no slower than native. `javac` on the
one file takes about 3 seconds with the JIT and 1.7 without, so the JIT costs
more than it saves on short runs.

Not tried: anything long-running, anything with hundreds of threads, AWT
(which by the README needs `libXp`, and no X libraries are installed), and
the debugger. The trial program was not kept in the guest.

## The install repeated and observed, 1 December 2026

The base install was done a second time on a scratch disk, driven through the
QEMU monitor's `sendkey` and watched in screen dumps, so that the README's
walkthrough could be written from what the installer shows and not from
memory. The scratch system was then put through `scripts/provision.sh` and
came out with the serial console, telnetd, 88 current packages, the tools and
the JDK: the whole path from a blank disk has been walked once end to end.
The scratch disk was deleted afterwards.

What this showed that the earlier README had wrong or lacked:

A blank disk does not work. The installer's `cfdisk` 2.10f stops with `FATAL
ERROR: Bad signature on partition table`. `mkdisk.sh` now writes an empty
partition table with the 55 AA signature, and `cfdisk` then opens normally on
6440 MB of free space. How the first install got past this is not recorded.

The installer does not ask for an archive path. With the CD image built by
`mkiso.sh` it finds the kernel, the modules and `base2_2.tgz` by itself.

The network step offers DHCP and it works; no addresses need typing.

There is no need to quit QEMU at the end of the installer, and quitting there
would leave the new filesystem mounted. `eject floppy0` in the monitor
followed by the installer's own Reboot the System starts the new system from
the hard disk, even though QEMU was started with `-boot a`.

The APT step can be completed inside the installer. Its method list has
`edit sources list by hand`, which opens `/etc/apt/sources.list` in the
editor `ae`: the one line is typed, saved with Ctrl-X Ctrl-W and Enter, and
the editor left with Ctrl-X Ctrl-C (which alone only asks whether to quit
without saving). The installer then fetches the package lists and says "Apt
is now configured". Choosing Cancel in these dialogs goes back one question,
not forward.

Choosing `simple` and finishing the task list with nothing selected still
proposes to install 24 "standard" packages, among them `exim`, `cron`, `at`
and `man-db`, and to upgrade nine. Answering `n` gives the 78-package system
that the golden image has. This matters: `exim` is a mail system, and this
project wants none until one is deliberately configured.

While the installer runs its boot loader screen the display is a text
screen, readable through the monitor at 0xb8000; once the kernel starts it is
a graphics screen and can only be looked at.

The scratch system differed from the golden image in one respect only: its
swap is the primary partition `hda2`, 433744 blocks, as the README describes.
The golden image's logical `hda5` is an accident of the first install.

## JUnit, 2 December 2026

Potato has no JUnit under any name. Two period releases survive in the
Internet Archive's Wayback Machine.

JUnit 3.2 is `junit32.zip`, 375329 bytes, md5
`b067780134954c5b15ffcc1b3c10327f`, from
`xprogramming.com/ftp/TestingFramework/JUnit/`, captured identically on
23 August 2000 and 2 June 2001. Its README is headed "JUnit 3.2 01/25/2000",
162 of its 183 entries are dated 25 January 2000 and none is later. It was
not used: six days before the target date is in period, but a test framework
is chosen early and the project would not have moved to a release that new.
No copy of 3.1 or 2.1 was found in the same place.

JUnit 2 is `junit2.zip`, 232418 bytes, md5
`692e821f5646b0b4e8fcb76aa623d26a`, from `download.sourceforge.net/junit/`,
captured on 28 November 2006. That single late capture is its weak point: no
checksum was ever published and there is no second copy to compare. The
evidence for its age is internal. Its README is headed "JUnit 2 01/08/98
Erich Gamma and Kent Beck", where the year is a slip: 96 of its 137 entries
are dated 8 January 1999, none is later, and the oldest go back to November
1997. Its README says it runs on JDK 1.1 and 1.2, and every class in it is
class-file version 45.3. Its licence is Beck and Gamma's own short one, which
allows copying, derivative works and redistribution. This is the one in use;
`scripts/fetch-junit.sh` fetches it and checks the sum.

Provisioning step `70-junit` unpacks it in `/usr/local/junit2` with the JDK's
`jar`, the base system having no `unzip`. Under the Blackdown JDK its own
suite, `junit.tests.AllTests`, passes 19 tests and `junit.samples.AllTests`
43. It is not put on any class path; whatever builds the tests names
`/usr/local/junit2/junit.jar`.

Two things about this release that later ones changed. `TestCase` has a
method named `assert(boolean)`, legal in Java 1.2, where `assert` is not yet
a reserved word. And `junit.textui.TestRunner` exits with status 0 whether
the tests pass or not: a failing run prints `FAILURES!!!` and a passing one
`OK (n tests)`, and that text is the only signal. (3.2's release notes list
"exits with -1 when the test run fails" as new.)

## PostgreSQL and its JDBC driver, 2 December 2026

Provisioning step `80-postgresql` installs potato's `postgresql` 6.5.3-27,
which brings `postgresql-client` and `libpgsql2`. The package's install
script asks two questions on its standard input, the default character
encoding and the date style, and does not use debconf. `apt-get` does not
pass its own input on, so under `apt-get -y` the script gets no answer to
its first question and the configuration fails; the step lets that failure through and
then runs `dpkg --configure postgresql` with the two answers piped in. The
answers are `SQL_ASCII` and `ISO`. The prompt offers `SQL_ASCII` as the
default encoding, but the script's code makes an empty answer mean `UNICODE`,
so the answer is given in full. ISO dates were chosen over the script's
guess, `EURO`, to agree with the fixed notation of `iterator-commons`.

The JDBC driver reaches the server over TCP only, so the step adds
`PGALLOWTCPIP=yes` to `/etc/postgresql/postmaster.init` (the original is kept
beside it as `.orig`). The postmaster then listens on every address of the
guest; 6.5 has no way to bind it to one. `pg_hba.conf` is left as shipped,
trusting the local socket and 127.0.0.1 and nothing else, and port 5432 is
not forwarded to the host.

The user `openpress` was created with `CREATE USER openpress WITH PASSWORD
"password" CREATEDB NOCREATEUSER`. The double quotes are needed: the grammar
takes a name there, and `password` is a reserved word. With trust
authentication the password is not asked for; it is set so that the JDBC URL,
user and password are the same if authentication is tightened later.

Step `90-pgjdbc` builds the driver. Potato's own `libpgjava` 6.5.3-2 (built
30 December 1999, md5 `8ef16c9d4693a68d29f1e0a1b626b85f`) was unpacked and
looked at without being installed: its jar holds `postgresql.jdbc1` only. The
step fetches `postgresql_6.5.3.orig.tar.gz` from potato's source directory in
the guest (6833791 bytes, md5 `098d1ee4316500a2d033ced3ebd5b831`, as in the
archive's `Sources` index), unpacks `src/interfaces/jdbc` and runs `make` as
`miles`. The Makefile compiles a small program to ask the JDK its version and
chooses the JDBC 2 classes by itself. Under the Blackdown JDK it built at the
first attempt in 35 seconds, with two deprecation notes and no errors. The
result, 152321 bytes, is installed as `/usr/local/lib/postgresql.jar`, the
place the Makefile's own closing message suggests. Debian's patch to the
source package was not applied; the driver in it is the upstream one.

Two things seen while writing the check. The driver reports itself as "JDBC
6.5" and hands out `postgresql.jdbc2.Connection`. And `executeBatch` commits:
rows inserted by a batch on a connection with auto-commit off were still
there after `rollback`, while rows from an ordinary `executeUpdate` were
gone. The first version of the check relied on a rollback to clear up after
a batch and left its table behind.

A later probe, before the pool was written, showed when a transaction begins.
With auto-commit off the driver opens the next transaction as part of
`commit` and `rollback`. `select 'now'::datetime` gave 13:50:15, the
connection was committed and left for four seconds, and the same query again
gave 13:50:15; after a rollback it gave 13:50:19, the time of the rollback.
A connection put back in auto-commit for four seconds and then taken out of
it gave the current time. Closing a connection makes `isClosed` true, and a
statement on it afterwards throws `NullPointerException`. `Object.wait(300)`
returned after 304 ms.

## syslog over UDP, 2 December 2026

Step `95-syslog` exists because Java has no Unix-domain sockets and so cannot
write to `/dev/log`; the only way a Java program reaches `syslogd` is a
datagram to port 514. The step sets `SYSLOGD="-r"` in `/etc/init.d/sysklogd`
and adds `local0.*` to `/etc/syslog.conf` with `/var/log/openpress.log` as
its file (originals kept as `.orig`). The port is bound on every address
inside the guest; QEMU forwards no UDP port, so nothing outside the guest can
reach it. The step is numbered 95 and not 100 because the steps are taken in
the order the shell sorts their names. Its check, `provision/checks/syslog.sh`,
sends one datagram with Python and looks for it in the file. `sysklogd`'s
daily cron script rotates every file named in `syslog.conf`, so the new file
is rotated without further work. A message sent without a time or host name
is given both by `syslogd`: `Dec  2 16:18:07 openpress trial-worker: WARNING
...`.

Two things learned on the host side the same day. A test source file had
raw non-ASCII characters where `\uXXXX` escapes were meant, and the guest's
`javac`, which reads source as Latin-1, made two or three characters of
each; sources in `forge/work` must be plain ASCII. And `guest-run` cannot be
used to write a Java file containing such escapes for the same reason: the
escape is decoded before it reaches the guest.


## A boot spoiled by the helper, 2 December 2026

The root filesystem is checked in full at boot every twentieth mount
(`Maximum mount count: 20`), which takes about a minute under emulation
and writes a progress bar to the serial line. This evening's boot was the
twentieth. `guest-run`, waiting for a login prompt on the serial console and
seeing neither that nor a shell prompt, sent Ctrl-C and Ctrl-D as it is
written to; these interrupted `fsck` and the boot scripts after it. The
machine came up to a login prompt with the root filesystem still mounted
read-only, `/proc` not mounted and no daemons, and `guest-run` then failed
with "Read-only file system" because it stores the command in `/tmp`.

Nothing was lost, since nothing had been mounted for writing: `e2fsck -n`
from the half-booted system found the filesystem clean. The repair was
`reboot -f` as root from a hand-driven serial session, and then listening on
port 2300 without sending anything until `openpress login:` appeared. The
check ran to its end and the mount count went back to 1.

The helper was then changed. It had been typing its interrupt five seconds
into every boot, not only this one; the ordinary boot merely survived it.
`reach_shell_on_serial` now types nothing but newlines at a line that has
said anything in the last 30 seconds, and waits up to half an hour for a
line that keeps talking. `tests/guest-run-boot.test.py` plays the guest's
side of the line from a script (boot messages, eight seconds of silence, a
login prompt) and fails against the old helper with "an interrupt or end of
input was typed 5.0 s into the boot". The real thing was tried twice by
`touch /forcefsck` before a stop: the next boot checked the disk, `guest-run
'echo up'` waited, and the guest came up whole. The cost is that a guest
that is not there takes about two minutes to be given up, where it took 45
seconds.

One thing found on the way and left alone. A first version of the change
read the line for 0.3 s after seeing a prompt, and with it the 20 KB script
of `tests/guest-run.test.sh` arrived short by about a hundred bytes in half
the runs through the serial console. The unchanged helper does the same when
a plain `time.sleep(0.3)` is put before the upload (4 runs in 8), and never
without it (27 in 27), so the weakness is in the upload and was there before.
The terminal's settings are the same in both cases (`ixon ixoff icanon`).
The likely cause is that the whole script is inside QEMU before the guest's
XOFF can stop anything, but that is a guess. The helper detects the loss
(status 125, "the command was damaged on the way"); the extra read was
removed and the acceptance tests pass as before. Telnet is not affected.

## Long commands through the serial console, 2 December 2026

The weakness left alone above was then dealt with. `tests/guest-run-upload.test.py`
loads the helper as a module, puts the 0.3 s pause that provokes the loss
after `reach_shell_on_serial`, and sends long commands to the real guest.
Against the old upload four of ten 20 KB commands arrived short, and so did
one of three commands of a single 4 KB line: 4019 bytes sent, 3683 stored.
That last result rules out the terminal's 4096-byte queue as the place of
the loss, since the whole command fits in it. Bytes are lost earlier, where
the guest takes them from the UART; the 2.2 kernel's receive buffer of 512
bytes, emptied once a clock tick, fits what was seen, but the kernel was not
traced and that remains an inference. Whatever the place, no pacing at the
host's end can bound how many bytes QEMU hands the guest in one tick.

The upload is now stop-and-wait. The typed line is `stty -opost echo; echo
READY; cat > FILE; stty opost -echo; ...`; the command is sent a hundred
bytes at a time, and each piece must come back from the terminal exactly as
sent before the next goes. The terminal echoes a character when it accepts
it into its queue, so the echo acknowledges that the piece is past every
place it could be lost, and a hundred bytes is below the 128 bytes of free
queue at which the terminal sends XOFF. A piece that does not come back
ends the run with status 125 and the bytes concerned. With the change the
test passes: ten 20 KB commands, one of 130 KB and three with lines of 3995
bytes, all with the pause in place. A 20 KB command now takes about three
seconds to send where it took under one. The same upload is used through
telnetd.

Running the suites one after another for this showed a limit of the
guest's own. `inetd` allows a service 40 connections a minute and then
turns it off for ten ("telnet/tcp server failing (looping), service
terminated"). The telnet acceptance suite followed at once by the forge
tests reaches it for telnet; and `tests/forge.test.sh` by itself now
reaches it for `cvspserver`, because `forge-attach` makes one connection
for each of nine modules and the test attaches several times. `kill -HUP`
of inetd restores the service. The limit is the `max` of `nowait.max` in
`inetd.conf`, by potato's own manual page. Nothing was changed.

`forge-attach` was changed the same evening to check out every module in one
`cvs checkout`, and `tests/forge.test.sh` then passed twice running with no
new complaint from inetd. The limit itself is as it was.

## Apache, mod_jserv and Tomcat, 2 December 2026

Apache is potato's 1.3.9-14.1 (step `96-apache`), with `mime-support`. It
would not start as installed: "cannot determine local host name", because
the machine is called `openpress` and has no domain. `ServerName openpress`
is appended to `/etc/apache/httpd.conf`.

The `jserv` package in contrib holds `mod_jserv.so` built for that Apache,
but apt will not install it: it depends on `java-virtual-machine`, a
virtual package that the Blackdown JDK does not provide, and on `logrotate`;
and it would set up Apache JServ's own Servlet 2.0 engine, which is not
wanted. The step downloads the `.deb` in the guest, checks it against the
MD5 in potato's Packages index (2b0af5c59835b45910e465cf4a685976), and takes
the one file out with `dpkg --fsys-tarfile` into `/usr/local/lib/apache`.
dpkg does not know the file.

Tomcat 3.0 comes from the Apache Software Foundation's archive,
`archive.apache.org/dist/tomcat/tomcat-3/archive/v3.0/bin/tomcat.tar.gz`
(MD5 44fde5f06fa9bd9087b197b2cd9551f1; `scripts/fetch-tomcat.sh`). The
archive's listing dates the file 20 April 2000, which is the date of a move.
Inside, all 304 regular files are dated 15 December 1999 23:09, the README
is `$Id: readme,v 1.7 1999/12/15`, and every class in `webserver.jar`,
`servlet.jar` and `jasper.jar` carries 15 December 1999; `xml.jar` is of
21 May 1999. The 53 directory entries are dated 16 March 2000, so the
tarball was made again then from the same files. On that evidence it was
taken as the release of December 1999. The source bundle beside it has the
same pattern.

Tried by hand first as `miles` from `/tmp`: `tomcat.sh start` with
`JAVA_HOME` set printed "Tomcat Web Server Version 3.0", opened 8080 and
8007 within about half a minute, and served
`/examples/servlet/HelloWorldExample`; `tomcat.sh stop` took it down
cleanly. With `LoadModule jserv_module`, `ApJServManual on`,
`ApJServDefaultProtocol ajpv12`, port 8007 and `ApJServMount /examples
/root`, the same servlet answered through Apache at the first attempt, with
`Server: Apache/1.3.9 (Unix) Debian/GNU ApacheJServ/1.1`, and from the host
on port 8080.

Step `97-tomcat` then installs it properly: `/usr/local/tomcat` owned by
root, a system user `tomcat` (its shell is `/bin/false`, so the init script
uses `su tomcat -s /bin/sh`) owning only `work` and `/var/log/tomcat`,
`/etc/init.d/tomcat` at sequence 90 (Apache is 91), and
`/etc/apache/tomcat.conf` included from `httpd.conf`. After a clean stop
and a boot the check passed without anything being started by hand.
`inet="127.0.0.1"` in `server.xml` did not confine Tomcat's ports to the
loopback address and was taken out again. The JVM runs with native threads
and the JIT, the JDK's default; about 36 MB of memory was in use with
Apache, Tomcat and PostgreSQL all up.

## 3 December 2026: the first page through Tomcat

Nothing was installed. `iterator-web` and the first Open Press page were
tried in a private Tomcat: as `miles`, in a directory holding a copy of
`/usr/local/tomcat/etc`, a `server.xml` with one context (`path="/"`, an
absolute `docBase`, the HTTP connector on port 8081 and no AJP connector)
and a wiring file, `tomcat.sh start` with `TOMCAT_HOME` set reads the
`server.xml` of the current directory. The system's Tomcat was running on
8080 and 8007 throughout and was not touched. The directory was removed
afterwards.

Three things went wrong in turn. With `<url-pattern>/*</url-pattern>` every
request died in Tomcat with a `NullPointerException` in
`RequestMapper.getMapPath`; `javap -c` on the class from `webserver.jar`
showed `getPrefixMatch` storing null for an empty servlet path and
`getMapPath` calling `equals` on it. `/works/*` avoids that branch. Then the
wiring could not find `postgresql.Driver` although the jar was in
`WEB-INF/lib`: `ServletClassLoader.initURLs` appends the bare jar name to the
application's base directory. Tomcat's own `NetworkClassLoader` loaded the
same jar when given its real address in a three-line program, which ruled
out the jar. Starting Tomcat with `CLASSPATH=/usr/local/lib/postgresql.jar`
was the cure. Last, Tomcat's shutdown output names only `default: destroy`;
a component in the wiring whose stop method creates a file showed that our
servlet's `destroy` is called all the same.

The scratch database `openpress_test` was given the schema and one work by
`psql` for the trial and emptied again.

## 3 December 2026: Tomcat's RequestMapper mended (step 98)

The source bundle of Tomcat 3.0 (`jakarta-tomcat.tar.gz` beside the binary
on Apache's archive, MD5 `7f469f0f753771d125188e8cdcf2eca6`) has 1216 files
dated 15 December 1999 and 240 directory entries of 16 March 2000, the
same pattern as the binary. `scripts/fetch-tomcat.sh` now fetches both.

`RequestMapper.getPrefixMatch` reaches the pattern `/*` with `s` equal to
`/`, takes the servlet path to be what precedes that stroke, stores the
empty string as null, and sets the path info to the last character matched.
The patch keeps the empty string, takes the path info from the whole path,
and guards the `equals` in `getMapPath`. For a pattern with a first part
the values are unchanged. The check was seen to fail on the released jar
(no answer for two minutes) and to pass on the mended one; the examples
still answer through Apache.

The step installs potato's `patch` 2.5-2.2, extracts the one file from the
source bundle, patches it, compiles it with the guest's `javac` against
the released jar, and adds the class to a copy of the jar with `jar uf`.
The message to `tomcat-dev` in `provision/patches/` is part of the fiction
and was not sent to anyone.

Noticed on the way and not changed: the files of `/usr/local/tomcat` kept
the mode they have in the tarball, `-rw-rw-rw-`, because step 97's
`chmod -R a+rX` adds permissions and removes none. Any user of the guest
can therefore rewrite Tomcat's jars.

## 3 December 2026: Open Press installed (step 99)

Tried first in a private Apache run as `miles` on port 8090 with its own
configuration: `RewriteCond %{DOCUMENT_ROOT}%{REQUEST_URI} !-f` and
`RewriteRule ^/(.*)$ /examples/$1 [PT]` beside `ApJServMount /examples
/root`. With `mod_rewrite` loaded after `mod_jserv`, `/index.html` (no such
file under that document root) came back as Tomcat's own welcome page from
its root context, which showed that `mod_jserv` forwards the address the
browser sent. With the modules in the other order Apache logged "File does
not exist" for the rewritten path and answered 404 itself.

The step then edits three things as root. `/etc/init.d/tomcat` gets
`CLASSPATH=/usr/local/lib/postgresql.jar`. Tomcat's `server.xml` (original
kept) gets `/usr/local/openpress/webapp` as the root context in place of
`webpages`; the `/examples` context stays, because the checks of steps 97
and 98 use it. In `/etc/apache/httpd.conf` the line that includes
`tomcat.conf` moves from the end to just before `LoadModule
rewrite_module`, and `/etc/apache/openpress.conf` is included at the end.
It then runs `scripts/forge-install`.

Seen from the host on port 8080 afterwards: `/works/1999.1/0001`,
`/journals` and `/` are 404 pages from Open Press with an `X-Request`
header and a line each in `/var/log/openpress`; `/index.html`, `/icons/`
and `/examples/servlet/HelloWorldExample` are answered as before. The
table `schema_change` in the database `openpress` holds `openpress, 1,
works`. There is no work in that database and no way yet to submit one
through the web, so no page of a work can be shown from the installed
system; the page itself was shown in the private Tomcat earlier today.

PostgreSQL printed "pq_recvbuf: unexpected EOF on client connection" on the
console when the migration command ended: the command exits without closing
the connection pool it made.

## 3 December 2026: sessions and forms tried in the engine; AJP loses every header

A trial page (a form with a name and an age, a notice kept in the session
for the page after, a way to end the session) was compiled by hand into a
copy of the built Open Press web application and run as `miles` in a
private Tomcat (HTTP on 8081, AJP 1.2 on 8017) behind a private Apache on
8090 carrying the same rewrite rule as the system's. Nothing in the system
was changed and the trial's directories were removed afterwards.

Asked directly on 8081 everything in note WEB-2 held: the first page set
`session=<32 hex digits>;Path=/`; a POST without the cookie was refused
and shown again with what was typed; a bad age gave "This should be a whole
number." beside the field with the name kept and escaped; the good POST
gave 302 with `Location: http://127.0.0.1:8081/visitors`; the same POST
again was refused; the notice appeared once; ending the session sent
`session=;Expires=<now>;Path=/` and removed the row.

Asked through Apache on 8090 the action received no cookie and no posted
field. Tomcat's own `CookieExample` and `SnoopServlet`, asked through the
system's Apache, showed the same: no request headers at all. A listener put
in Tomcat's place showed what `mod_jserv` 1.1 sends. After the
server-software string come three absent strings (bytes 255 255 each: the
JServ route, `SSL_CLIENT_DN`, `SSL_CLIENT_IDN`), then the headers, each
behind a byte 3, then a byte 4 and the body. Tomcat 3.0's
`Ajp12ConnectionHandler` reads only the first of the three; the two lines
that would read the others are commented out in its source with the remark
that they "don't want to depend on unreleased versions of the jserv
module". It therefore reads a 255 where it expects a marker, treats it as
end of request and returns, which also skips the code after the loop that
strips the query from the request URI and notes the content length and
type.

The mend that was tried, compiled against the system's `webserver.jar` and
put into a private copy of it:

```diff
--- Ajp12ConnectionHandler.java.orig	2026-12-03 17:40:28.621996990 +0000
+++ Ajp12ConnectionHandler.java	2026-12-03 17:40:28.700216443 +0000
@@ -181,7 +181,7 @@
 	int signal;
 
 	try {
-            while (true) {
+            reading: while (true) {
 	    marker = ajpin.read();
 	    switch (marker) {
 	    case 0:       //NOP marker useful for testing if stream is OK
@@ -220,8 +220,8 @@
                  * want to depend on unreleased versions of the jserv module. 
                  *                                            - costin
                  */
-                //		dummy = ajpin.readString("");                     //SSL_CLIENT_DN
-                //		dummy = ajpin.readString("");                     //SSL_CLIENT_IDN
+		dummy = ajpin.readString("");                     //SSL_CLIENT_DN
+		dummy = ajpin.readString("");                     //SSL_CLIENT_IDN
 		// XXX all dummy fields will be used after core is changed to make use
 		// of them!
 		
@@ -257,7 +257,7 @@
 
 	    case 4:
 	    case 255:
-		return;
+		break reading;
 
 	    case -1:
 		throw new java.io.IOException("Stream closed prematurely");
```

With it the trial gave the same results on 8090 as on 8081, the redirect
naming `127.0.0.1:8090`. The system's Tomcat does not have it.

Two smaller things. A template refuses a name it was given no value for, so
a page that shows a notice only sometimes must always put the name in. And
each showing of a form to a client that sends no cookie leaves a session
row holding only a token, until the sweep removes it after the idle limit.

The 6.5 JDBC driver answered 1 for a `DELETE` that removed three rows and 3
for an `UPDATE` of three; `DatabaseSessions.sweep()` therefore returns
nothing.

## 3 December 2026: Tomcat mended for AJP (step 98 now applies two patches)

The check was written first (`provision/checks/tomcat-ajp.sh`): through the
system's Apache it sends Tomcat's `SnoopServlet` a header and a cookie and
`RequestParamExample` a form by POST. On the engine as it stood it failed
on all four counts: no header, no cookie, the query still on the request
URI, no posted field.

Step `98-tomcat-mapping` became `98-tomcat-mended`. Because the mended jar
is always made from `webserver.jar.orig`, two steps would each have undone
the other; one step now extracts both source files from the 3.0 bundle,
applies `tomcat-3.0-requestmapper.diff` and `tomcat-3.0-ajp12.diff`,
compiles the two files together and adds every resulting class to a copy
of the released jar (the AJP file compiles to four classes).
`/usr/local/src/tomcat-3.0-iterator/README` describes both. Applied to the
working image, the step's two checks and the Open Press check passed.

## 3 December 2026: accounts and registration installed; cron (step 85)

The guest had no cron: `dpkg -l cron` showed it not installed, though
`/etc/cron.d/postgresql` was already there waiting for one. Step `85-cron`
installs potato's `cron` 3.0pl1-57.3. It only recommends a mail system and
none was brought in, so cron cannot mail the output of a job; Open Press's
job writes to `/var/log/openpress/cron.log`. PostgreSQL's nightly
maintenance at 04:00 now runs as its package intended.

Step 99's check was extended first and failed: it now also asks for
`/register` through Apache, expects a session cookie and a token, sends the
form back nearly empty and expects it refused field by field with what was
typed kept. The step now removes `/etc/openpress/web` before installing,
since the old wiring named a method that no longer exists
(`Works.changes`). The install script ran three migrations; the table
`schema_change` afterwards held `openpress 1 works`, `openpress 2 accounts`,
`queue 1 jobs` and `web 1 sessions`.

A whole registration was then made from the host with `curl` on port 8080:
the form, a refused form (200), the good form (302 to
`http://127.0.0.1:8080/register/sent`), the token read from the newest row
of `job`, `/confirm/TOKEN` (200) and the same again (404). The database
then held person 1, "Ada Lovelace", with an active account under
`Ada.Lovelace@example.ac.uk` whose password began `sha1$1000$`, and one
event, `opened`. The password appeared in no log. The token does appear in
the web log, in the address of the request that used it up. The cron
command, run by hand as `tomcat`, exited 0.

While building: PostgreSQL 6.5 cut the name of the sequence it made for
`op_registration.registration_no serial` to `op_registrati_registration__seq`,
so the table has a named sequence instead. A thousand rounds of SHA-1 took
about a second until the code stopped asking `MessageDigest.getInstance`
for a new digest each round; with one digest object it takes 12 to 14 ms.

## 3 December 2026: one failed replay of the provisioning test, unexplained

After the accounts work `tests/provision.test.sh` was run twice from the
base image with the same files. The first run reported 17 passed and 6
failed. Of the failures only two are known by name, the Open Press check
and "a second run finds nothing left to do"; the other four were among the
first eighteen lines of output, which were not kept. The disk it left
showed no error in Tomcat's log, Open Press's log or `daemon.log` (inetd
had not turned telnet off), and a further `scripts/provision.sh` on that
disk found every step in place. That fits a first provisioning pass that
failed at or before step 99 and a second pass, made by the test itself,
that completed it; it does not say why the first failed. The second run of
the whole test passed, 23 of 23. Suspect, without evidence: a timeout.
Step 99 now builds every module with its tests and then starts a JVM three
times to migrate, each constructing the whole wiring and seeding the random
generator, inside limits of 1800 and 600 seconds. If it happens again, keep
the whole output.


## 4 December 2026: Postfix, sending nowhere (step 86)

Potato's Postfix is the snapshot 0.0.19991231pl11-2. Its `postinst` writes a
`main.cf` whose default transport is SMTP and offers to start the daemons at
once, and it reads its answers with `read` under `sh -e`, so with standard
input at `/dev/null` it would stop half-way. The step therefore downloads
the package, runs `dpkg --unpack`, writes `main.cf` and `master.cf` itself,
and only then runs `dpkg --force-confold --configure` with the two answers
(no world-writable mail drop; do not start) on standard input. The postinst
leaves alone a `main.cf` that names `daemon_directory`. At no moment did a
Postfix with an SMTP client run on this disk.

What keeps mail in: `master.cf` has no `smtp unix ... smtp` line (the
package's file is `master.cf.dpkg-dist`); `default_transport = kept`, a
`pipe` service limited to one process that runs `/usr/local/sbin/keep-mail`
as the user `mail`, appending to `/var/mail/kept` (600); `inet_interfaces =
localhost`; `disable_dns_lookups = yes`. `/etc/aliases` sends root's mail to
`miles`, so cron now has somewhere to report. `provision/checks/postfix.sh`
sends to `nobody@example.invalid`, a name that resolves nowhere even if the
check is one day run against a Postfix that could send, and finds the
message in the file; the mail log showed `relay=kept, status=sent`.

Found on the way: the user `tomcat` has `/bin/false` for a shell, so `su
tomcat -c` silently runs nothing (the init script uses `su tomcat -s
/bin/sh`). `postdrop` is set-group-id `postdrop`, so any user may hand a
message to `/usr/sbin/sendmail`. The JDK's `rt.jar` has
`sun.net.smtp.SmtpClient`. This Postfix has `regexp` and `pcre` tables. Not
done: no packet filter rule against outgoing port 25 (`ipchains` is there);
the absence of the client was judged enough.

The first replay from the base image failed at this step (11 passed, 13
failed, the rest following from it): a fresh potato has no `/etc/aliases`,
and the postinst, which makes one only when it writes `main.cf` itself, ran
`newaliases` and stopped. The working disk had the file already, which is
why the step passed there first. The step now makes `/etc/aliases` before
configuring; the second replay passed, 24 of 24. One thing that run showed
in passing: when provisioning fails and leaves the guest up, the test's
Java checks fail too, because `miles` is still logged in on the serial line
from before `/etc/profile` gained the JDK.

## 4 December 2026: letters sent (iterator-mail, the mail worker)

`iterator-mail` was tried against the guest's Postfix before anything used
it: two messages by SMTP to 127.0.0.1, one with a Latin-1 name and one
with a name and body needing UTF-8, both found in `/var/mail/kept` written
as MAIL-1 says. The first attempt at that trial showed a trap in the
helper, not the library: a `\u00e9` typed in a script passed to
`guest-run` reaches the guest as the character itself in UTF-8, which the
guest's `javac` then reads as two Latin-1 characters. Build such
characters with `(char) 233` in anything sent through `guest-run`.

The worker was installed by re-applying step 99. On starting it sent the
letter that had waited in the `job` table since the registration trial of
3 December (to `Ada.Lovelace@example.ac.uk`, kept, not sent). Then, from
the host: a registration for Grace Hopper at `example.invalid` through
port 8080 was redirected to `/register/sent`; the letter was in
`/var/mail/kept` within seconds, plain ASCII, `7bit`, its link on a line
of its own; the link answered 200 and, followed again, 404. The init
script stopped the worker by its stop file ("mail stopped" in the log, no
process left) and started it again. Neither the worker's log nor its
output holds a token.

Boot order: `S20postgresql`, `S20postfix`, `S90tomcat`, `S91openpress-mail`;
at shutdown `K09openpress-mail` comes before the database. Tomcat is still
`K90`, after PostgreSQL has gone, which nobody has complained of.

## 4 December 2026: the failed replay seen again, and still not explained

The replay of the whole provisioning failed again as it had on 3 December,
this time with its output kept: 18 passed, 6 failed, step `99-openpress` cut
off with status 124, a time limit, after printing nothing; the test's own
second pass then completed the step. I took the build to have overrun its
1800 seconds and raised the limits in `scripts/forge-install` (build 3600,
install 1200). The next replay passed, 24 of 24, and reported "built in 331
seconds, installed in 51": so the build does not normally come near its
limit, and the explanation was wrong. Something before the end of the build
hung for long enough to meet a limit: the step's first two scripts go
through the serial console (600 and 300 seconds), then `forge-push`, then
the build with every test. Which, is not known. `forge-install` now says
when each part begins and how long it took, and `tests/provision.test.sh`
prints those lines and the last 25 lines of a failed provisioning.

## 4 December 2026: the hang found: the JDK seeding its random numbers

While building for sign-in the build stopped in `iterator-web`'s
`DatabaseSessionsTest`: the JVM had been idle for over eight minutes with two
seconds of CPU used, load average 0.00, no socket and no device open, and
five of its threads defunct. The only thing that class does before it
connects to the database is `Secret.ready()`, which then meant `new
SecureRandom()` seeding itself. Sun's seed generator in JDK 1.2 starts
threads and times them; the reading is that with Blackdown's native threads
a wake-up is sometimes lost and the caller waits for ever. A `kill -QUIT`
(for a thread dump, which was lost in a pipe) appears to have woken it: the
test then finished and passed. No dump was obtained, so this is inference
from what the process was and was not doing.

It accounts for both replays cut off at step 99: the build runs that test,
and the install then starts three JVMs that each seed a generator.

`Secret` now reads 40 bytes from `/dev/urandom` and gives them to `new
SecureRandom(seed)`, which then never runs the seed generator. A first
secret in a fresh JVM: 97, 87 and 82 ms, against about twelve seconds. The
install of Open Press fell from 51 seconds to 12.

Sign-in was then tried from the host on port 8080 with the trial account
of this morning: a stranger asking for `/account` is sent to `/sign-in`; a
wrong password and an unknown address both get the one answer; the right
password is redirected to `/account` with a new session cookie; the page
shows the name and address; `/sign-out` without the form's token signs
nobody out, and with it does. `op_sign_in_attempt` held the three attempts,
two failed and one accepted. No log holds either password.

## 4 December 2026: readers' programs, the house style, and reading the mail

Step `88-readers` installs `lynx` 2.8.3-1, `sp` 1.3.4 (James Clark's
`nsgmls`), `sgml-data` 1.2.1 (whose catalogue maps the HTML 4.01 public
identifiers to DTDs on the disk, so nothing is fetched) and `mutt` 1.2.5-5,
all from potato. Potato's archive has `pine-docs` and `pgp4pine` but no Pine.
`tidy` 20000113 and `weblint` 1.93 are also in potato and were not taken:
the validating parser says more than either. Over telnet `TERM` is
`network`, which neither Lynx nor mutt knows; the check sets `vt100`.

The ten pages were rewritten to the note STYLE-1 against a test written
first, which failed on eight of its ten counts before and passed after in
one build. Installed, the live pages at `/`, `/register`, `/sign-in`,
`/register/sent` and a refused `/confirm/...` were fetched with `lynx
-source` and passed `nsgmls -s`; the home page was read with `lynx -dump`.

The provisioning check then caught Apache serving the style sheet as
`text/plain`: potato's `/etc/mime.types` has no entry for `css`, and
`DefaultType` is plain text. `AddType text/css .css` went into
`/etc/apache/openpress.conf`.

`scripts/guest-mail` reads `/var/mail/kept` on the host. The forward of host
port 8080 to the guest's Apache was already what a browser on the host
needs; nothing about the guest's reachability was changed.

## 4 December 2026: a forgotten password, tried from the host

With the reset pages installed, the whole path was walked from the host on
port 8080 with the trial account of this morning. A second browser signed in
first. Asking at `/forgotten` for an unknown address and for the account's
both redirected to `/forgotten/sent`; `scripts/guest-mail last` showed one
letter, to the account, with its link on a line of its own. The second
browser was still signed in after the asking. The link showed the form; a
password of five characters was refused and the link stayed good; a proper
one was set and the link then answered 404. The second browser was sent to
`/sign-in`; the old password no longer opened the account and the new one
did. `op_password_reset` held one used row and the account's history
`password-changed`. The new password is in no log; the link is in Apache's
access log, as the note says.

The first run of that trial failed in the trial itself: it sent one form
token twice, which the application rightly refuses.

## 5 December 2026: KVM, and the disk in DMA mode

Builds of `openpress` had grown to over ten minutes under QEMU's software
translation (the house-style test alone took 190 seconds). The guest uses
about 47 MB of its 512 and nothing swaps; it is a uniprocessor kernel, and
it already believes it is a 3.6 GHz Pentium III. More imagined hardware
would have changed nothing.

The host has `/dev/kvm` and this user can open it. Under KVM the first build
was far slower, not faster: the guest sat 85 per cent idle and the build was
cut off after forty minutes. The kernel was driving the disk in programmed
I/O (`BIOS settings: hda:pio`), and under KVM every word of it stops the
virtual machine. With `hdparm -d1 /dev/hda` (potato's `hdparm` 3.6, which
reads 237 MB/s afterwards) the same build took 248 and 254 seconds, all
green, and the house-style test about 30. What remains is mostly the
`openpress` database tests, about two seconds a test to drop and remake the
scratch tables.

Step `45-disk-dma` installs `hdparm` and `/etc/init.d/disk-dma` (rcS, S40),
and `scripts/common.sh` chooses KVM whenever `/dev/kvm` can be opened.

A trial of `PGFSYNC=no` in `/etc/postgresql/postmaster.init` was abandoned:
the restart of PostgreSQL through the init script, run from `guest-run`,
never returned and left no postmaster. The original file was put back and
the postmaster started detached; the data was intact. Whether fsync is the
cost of the database tests is not known.

The palette of the house style was brought to the 216 browser-safe colours
and the type set in Georgia and Verdana at the reader's own size (STYLE-1,
7.2 and 7.5), against tests that failed first on two of their three counts;
the third, that no size is in pixels, was already true of the old sheet.

The step was first numbered 35, before the basic tools, and three replays
then failed identically in step 40: `dpkg` died of a segmentation fault
unpacking `python-base`, just after removing `debconf-tiny`. It happened
under KVM twice and under software translation once, at the same package
each time, so it is not the emulated processor; twelve installs and purges
of `python-base` by hand under KVM with DMA never failed, and no installed
file other than configuration files differed from its package's checksums.
What step 35 added before step 40 was one more `apt-get` transaction (the
install of `hdparm`). Renumbered `45-disk-dma`, after step 40, the replay
passed: 26 checks, sixteen minutes from the golden image under KVM, the
build of Open Press inside it 69 seconds. The fault in potato's `dpkg` was
not looked into further.

The working image's build takes about four minutes against the replay's 69
seconds. A likely cause, not yet tested: PostgreSQL 6.5 never vacuums by
itself, the tests make and drop tables thousands of times, and potato's
nightly maintenance in `/etc/cron.d` never runs because the guest is shut
down at night.

## 5 December 2026: the test database vacuumed

The guess above was right. `openpress_test` held 280 MB for 47 relations,
`pg_attribute` alone 75 MB. A `vacuum` as `postgres` took 18 seconds and
halved it, but left the system indexes at their size (6.5's vacuum does not
shrink an index, and 6.5 has no `REINDEX`); the build fell from about 250
seconds to 82. The database held no tables of its own, so it was dropped and
created again as `openpress` from `template1` (153 MB to under 1 MB,
encoding SQL_ASCII like the others); the build then took 67 seconds.

Step `87-vacuum` writes `/etc/cron.d/openpress-vacuum` (an hourly vacuum of
the test database as `postgres`) and `/etc/init.d/openpress-vacuum` (one
vacuum after boot, S92, waiting in the background for the postmaster). The
vacuum prints a `DEBUG` line for every table even with `-q`; the cron line
drops them, so that only failures are mailed. That the vacuum at boot runs
has not been observed.

Two things that do not work in this PostgreSQL: `dropdb` and `createdb` are
not on root's `PATH`, and `psql` has no `-U` option (the user comes from
`PGUSER`).

## 5 December 2026: files sent with forms, tried through Apache

`iterator-web` reads `multipart/form-data` itself (note WEB-3): Tomcat 3.0
reads a body only when its type is exactly
`application/x-www-form-urlencoded` (`RequestUtil.readFormData` in the 3.0
source), and the Servlet 2.2 interfaces offer nothing for files.

The trial was run as `miles` in `~/upload-trial`, removed afterwards. It used
a private Tomcat (HTTP 8081, AJP 1.2 on 8017, its own `server.xml` and a
copy of `etc/`, the build's class directories on `CLASSPATH`) behind a
private Apache on 8090 (`ResourceConfig` and `AccessConfig` set to
`/dev/null`, otherwise Debian's `srm.conf` is read; `mod_mime` loaded before
`TypesConfig`; `ApJServMount /send /root`). A wiring with an `Uploads`
component of 5,000,000 bytes and a trial action answered with the MD5 of
each upload. A Python 1.5.2 client in the guest sent each body.

Bodies of 1,000, 3,000,000 and 4,900,000 bytes, every byte value with
near-boundaries mixed in, arrived whole through Apache and directly. The
largest took about 0.1 s. A UTF-8 title arrived as sent, and
`C:\My Papers\manias.tex` came out as `manias.tex`. No temporary file was
left behind.

A 6,000,000-byte body, refused by the program unread, reached the browser
as Apache's 500. `mod_jserv` logged "cannot scan servlet headers", and
Apache logged "Premature end of script headers". `mod_jserv` writes the
whole body before reading the answer, and Tomcat closed the connection with
data unread, which resets it. Apache's `LimitRequestBody 5000000` was tried
and refuses such a body with Apache's own 413 page. Tomcat then logs a
"HANDLER THREAD PROBLEM ... Stream closed prematurely" for each refusal.
It was not adopted: the limit would be written twice, the page is not ours,
and it does nothing for a body that goes wrong halfway.

Instead the program reads and drops what remains of every body, up to four
times the limit (WEB-3, 5.3). Tried again: 6,000,000 bytes were answered by
our 413 page through Apache. 25,000,000 bytes, past the bound and not read,
still gave Apache's 500, as the note says they will.

## 5 December 2026: journals, and the first paper submitted

Step 99 was applied again to install submission (note SUBMIT-1). The
install script now makes `/var/lib/openpress/uploads` (mode 700, owned by
`tomcat`). The step's check was extended. Through the system's Apache it
showed that `/submit` sends a stranger to sign in, and that a form with a
file is read on the way. An 11,000,000-byte body was answered with Open
Press's own 413 (it carries `X-Request`). No upload was left behind.

The trial was then run from the host on port 8080 with `curl`. Miles
McCarthy registered and confirmed from the letter in `/var/mail/kept`.
The Stubbs Review was founded and Miles appointed its editor with
`Command`, run as `tomcat`. Miles signed in: asking for `/submit` as a
stranger sent him to `/sign-in`, and signing in sent him back to
`/submit`. He then sent his paper, three files and the texts, in 0.6
seconds; the answer was 302 to `/works/1999.1/0001`.

The page showed the work to Miles and gave a stranger 404. The SHA-1
digests in `op_file` match the files on the host. The history records
`submitted` by person 3. Two letters were kept, "Your paper for The Stubbs
Review" and "A paper for The Stubbs Review", both to Miles as submitter and
editor.

`psql -c` with two statements prints only the result of the last.

## 5 December 2026: TeX, and Miles's paper typeset

Step `89-tex` installs potato's teTeX 1.0, GNU Ghostscript 5.10 with
`gsfonts`, and `sudo`. It took 50 seconds, most of it `fmtutil` making the
formats.

Trials before the design:

- dvips with its default configuration uses bitmap fonts. With `-Ppdf` it
  embeds the Blue Sky Type 1 outlines. Ghostscript 5.10's `ps2pdf` then
  writes every font as Type 3, so this route cannot meet the guide's rule.
- pdfTeX embeds the outlines as installed. It refuses
  `\includegraphics{x.eps}` ("Unknown graphics extension"). A rule that
  maps `.eps` to `.pdf` with the read file `.pdf` measured the PDF but
  inserted the `.eps`, giving a blank figure. pdfTeX 0.14 judges an image
  by its ending ("unknown type of image") and has no `-jobname`. The rule
  that works defines a graphics type `epspdf`, measured and inserted from
  `\Gin@base.pdf`, guarded by `\@ifundefined` for papers without graphics.
- Ghostscript without `gsfonts` fails on any figure with words
  (`/invalidfont`), and `epstopdf` still exits 0.
- teTeX's defaults: `shell_escape = f` and `openout_any = p`, but
  `openin_any = a`. `\input{/etc/hostname}` worked; with `openin_any=p` in
  the environment it is refused, and Miles's paper still typesets.
- A figure using `(/etc/hostname) (r) file` drew the machine's name into its
  PDF. Ghostscript 5.10's `-dSAFER` does not stop reading.
- `logo10`, `wasy10`, `manfnt`, `rsfs10`, `cmfib8`, `lasy10`, `eurm10` and
  `cmdunh10` all have outlines. `\usepackage[T1]{fontenc}` (`ecrm1000`) is
  made by METAFONT and becomes Type 3.
- The store was 755 with files 644, readable by every local user, before
  this step's install made it 700.

Step 99 was applied again. Its first check hung: `sudo` waited for a
password on the terminal that `guest-run` gives it, not on standard input,
so the check now uses `sudo -S`. After that the check passed. It shows the
worker is running, `tomcat` can run pdfTeX as `typeset`, nothing else runs
as `typeset`, and `typeset` can read neither the store nor the wirings.

Miles's paper, submitted before typesetting existed, was queued with
`Command ... typesettings queue 1999.1/0001 1`. The worker made typesetting
1 in under a second: `manias.pdf`, 3 pages, 66,447 bytes, six Computer
Modern fonts embedded as Type 1 subsets, and the figure's Times-Roman as an
unembedded standard font. It was fetched from the host through Apache,
signed in as Miles. A stranger gets 404. Tomcat sends the PDF as
`application/pdf; charset=iso-8859-1`, adding a character set the servlet
did not send.

Once, a full build failed with an error (not a failure) in
`AccountsTest.testARegistrationIsGoodForThreeDays`. The class then passed
twice on its own, and the full build after it passed. The cause was not
found.

## 6 December 2026: the editors' list of submissions

Each journal now has a list of everything submitted to it, at
`/journals/CODE/submissions`, for its editors only (note
`openpress/doc/editors.txt`, EDITOR-1). Anyone else, signed in or not, gets
the same 404 as an address with nothing at it, as with the page of an
unpublished work. Each line gives the title (linked to the work), the
handle, the submitter, the date and the state of the proof of the latest
revision, the latest first. The account page lists the journals one edits.
The user chose where the list lives and what each line carries.

The list is a list in the page, not a table. A line reads as a sentence in
Lynx, and an author's own list of submissions has the same form. PostgreSQL
6.5 has no outer join and no subselect in a select list, so the action asks
for the latest typesetting of each line in a query of its own.

Each new test was first seen failing an assertion against a stub that
returned nothing.

`ShowAccount` takes the journals as a new argument, so the installed wiring
stopped Tomcat's context from starting (`no public constructor ... takes
these 3 arguments`). `install` leaves an existing wiring alone, so
`scripts/provision.sh` was run. It reapplied steps 97, 98 and 99, whose
checks had failed because the context was down. Step 99 removes the wiring
before installing.

Tried through Apache from the host: Miles's account lists The Stubbs
Review under "Journals you edit". Its list has his paper, "proof typeset,
3 pages". Grace Hopper, who edits nothing, gets 404 for it, as does a code
no journal has.

The new address has no check in step 99. To a stranger, a refusal and a
missing route give the same 404, so the check could prove nothing.

## 6 December 2026, later: editors ask for reviews

An editor can now ask somebody to review a paper, and that person can
answer (note `openpress/doc/review.txt`, REVIEW-1). The user decided four
things: anyone may be asked, by name and mail address; the person must
agree before they see the paper; an editor who submitted the paper is only
its author; and review is single-blind.

Choices taken on our own recommendation:

- **One table, answered in place.** `op_review_request` holds the request
  and, once given, its answer, as `op_password_reset` holds its use. The
  alternative was a second table of answers that is never updated;
  PostgreSQL 6.5 has no outer join, so every list would then have needed
  two queries.
- **The name of whoever answered is kept with the answer** (`answered_as`).
  It records who the editor was told had agreed, and saves the same outer
  join.
- **Thirty days to answer**, set in the wiring.
- **Two radio buttons and a button to send**, not two buttons. An answer
  cannot be changed, so it takes two deliberate acts. STYLE-1 5.1 was
  amended: the label of a radio button or check box comes after it (WCAG
  1.0, 10.2).
- **The abstract goes in the letter, folded to 72 columns**, by a new
  `StringUtil.fold` in `iterator-commons`. The letters had no folding
  before; a long title is still not folded.
- **Nothing is recorded in the work's history and its state does not
  change.** The history is shown to the author, who must not learn that
  anybody was asked. Telling the author that the paper is with reviewers
  is left for later.
- **The classes are in `org.openpress.journal`**, beside `Submissions`,
  which now asks `Reviews` whether a reader is a reviewer. A package of
  their own would have depended on `journal` and been depended on by it.
- **The letter of receipt to an author** now says that those the editors
  ask to review the paper can see it. Before, it said nobody but the author
  and the editors could.

Found on the way: PostgreSQL 6.5 rejects a row when a CHECK constraint
comes to null, where the standard lets it pass. Every request was refused
until the constraint said `answer is null or ...`.

Every new test was seen failing first: the domain and page tests against
classes that did nothing, the letter tests for want of their forms, the
house style test on the radio buttons' labels.

Step 99's check gained a probe: a review link that is none must get the
"This link cannot be used" page. It failed against the old install, so
`scripts/provision.sh` reapplied the step, which replaced the wiring.

The trial, through Apache from the host, with two invented historians:

- Hannah Whitcombe registered and was appointed second editor of The
  Stubbs Review from the shell. `Command` run as `tomcat` needs `java` by
  its full path.
- Her page of Miles's paper has the link to its reviewers. Asking Miles's
  own address was refused. She asked Dr Robert Kellaway at
  `R.J.Kellaway@example.org`.
- The letter arrived in `/var/mail/kept` with the title, author, abstract
  and link, every line within 72 columns.
- Miles's page of his paper says nothing of reviewers, and the reviewers'
  page gives him 404.
- Kellaway had no account. The link sent him to sign in; he registered at
  another address, confirmed, signed in and was sent back to the link. A
  form sent without an answer was refused. He answered yes and was sent to
  the paper, which he can read, with its proof (66,447 bytes). His account
  page lists it. The link then gave "This link cannot be used".
- Hannah was written to, and her list shows "agreed ..., signed in as
  Robert Kellaway".

Not tried: declining and a lapsed request through Apache (both are in the
tests), and the pages in a real browser. The full replay from the golden
image has still not been run.

## 6 December 2026, afternoon: reviewers return reviews

Whoever agreed to review a paper can now write the review, see it as it
will read, and sign it (note `openpress/doc/review-2.txt`, REVIEW-2). The
user decided four things: a review is a recommendation, a report for the
author and an optional note for the editors alone; the report is typed as
plain text; a review is final once signed, after a preview; and the author
will be shown the report without the reviewer's name, which settles open
question 1 of the guide.

### Two faults found on the way: text was not UTF-8 all the way

A report pasted from a word processor has dashes and curly quotation marks.
The first test that sent one through the database got question marks back.
The 6.5 JDBC driver calls `getBytes()` with the JVM's own encoding, which is
ISO 8859-1 here, and has no setting for it (seen by disassembling it in the
guest). Every character outside Latin-1 had been stored as `?` since the
first table; nothing in the installed database had one, so nothing was lost
(a dump was searched for bytes above 127 and had none).

`Mapper` now writes each value in UTF-8 and hands the driver a String in
which each character is one of those bytes; reading does the reverse (note
`iterator-sql/doc/sql-7.txt`, SQL-7). No byte of a multi-byte UTF-8
character is an ASCII character, so the driver's quoting is undisturbed.
The alternative was a database in another encoding with a driver that
converts, which the 6.5 driver cannot do. The database stays `SQL_ASCII`;
its `length()` counts bytes, which the tests of assertions had to allow for.

The same fault had a twin in front. Servlet 2.2 has no way to tell the
engine what character set a form was sent in, so Tomcat makes of each byte
a character. Forms that send files were already read as UTF-8 by our own
parser (WEB-3, 3.4); ordinary forms were not, so a name registered with a
Polish letter would have reached the action as two wrong characters.
`DispatchServlet` now reads each parameter's bytes as UTF-8 (WEB-1, 3.3,
amended). Both were tried through Apache: a report with curly quotes, an
em dash, a pound sign and an L with stroke came back whole in the page and
is UTF-8 in the table (`305 201` for the L, by `od`).

### Choices taken on our own recommendation

A review is stored as the guide's first **assertion**: `op_assertion` is a
statement by a person about a revision of a work, and `op_review` holds
what only a review has. The package `org.openpress.assertion` knows nothing
of reviews, so that the other kinds can follow without touching it.

PostgreSQL 6.5 holds no row larger than about 8,000 bytes and no statement
longer than 16,382 (both tried: `Tuple is too big: size 8240`, and `psql`
fell over with a segmentation fault on the longer statement). A report of
forty thousand characters therefore cannot be one value. The text of an
assertion is kept in parts of 2,000 characters in `op_assertion_text`,
which leaves room for three bytes a character. The alternatives were a
file in the file store, which cannot be searched with the database's tools
and which the user's choice of typed text was meant to avoid, and 6.5's
large objects, which as far as I recall `pg_dump` does not dump (not
checked in the guest, since the parts made it unnecessary).

What is signed is exactly what was shown. The preview page carries the
SHA-1 of what it showed in a hidden field; a form sent to be signed that
holds anything else is shown again and not signed. The first design let
the reviewer edit after the preview and sign what the form then held; the
second considered was to carry the text itself in hidden fields, but HTML
4.01 lets a browser drop line feeds from attribute values, and a report is
made of them.

Line ends become single line feeds, and empty lines before a report and
blank space after it are dropped, so that what a browser does to a text
area on the way back is not taken for a change.

The letter to the editor says only that a review has been returned and
where. It does not say what the review recommends: a letter is read
wherever its reader happens to be.

The page of a review sends a reader who is not signed in to sign in and
back, whatever the address, because the editor arrives from that letter.
This was found in the trial: the letter promised it and the page gave 404.
Every other private page still gives a stranger 404.

A report and a note are rendered by `iterator-text`, which `openpress` now
depends on. Recommendations are stored as `accept`, `revise` and `reject`.

### Red before green

Every new test was seen failing first: `MapperTest` (two, then a third for
the encoding check), `DispatchServletTest` (one; a second test that guards
an engine which decodes properly passed from the start, as it should),
`AssertionsTest` (six against a class that did nothing),
`ReturnedReviewsTest` (fourteen of seventeen; the three that passed assert
that nothing is signed), `LettersTest` (one), `ReturnReviewPagesTest`
(fifteen of seventeen, then the one for readers not signed in) and
`HouseStyleTest` (six). `HouseStyleTest` now renders forty pages.

### The trial, through Apache from the host

Robert Kellaway's page of Miles's paper offered "Write your review of this
paper"; Hannah Whitcombe's and Miles's did not, and the page for writing
one gave each of them, and a stranger, 404. An empty form was refused field
by field. A report of 35,000 characters, four in seven of them outside
ASCII, was shown whole (a page of 283,069 bytes), so a long form survives
`mod_jserv` and Tomcat. Kellaway's report on the paper was shown as it will
read; sent to be signed with the recommendation changed, it was shown again
with words saying so; sent as shown, it was signed as review 1. The page
for writing then sent him on to it, and his page of the paper links it.
Hannah reads it at `/works/1999.1/0001/reviews/1`, her list of reviewers
links it with "recommending: revise", and she was sent the letter. Miles
gets 404 for it, and neither his page of the paper nor his account page
has any address of a review.

Not tried through Apache: the limit of 40,000 characters (my trial text was
35,000 by a mistake of arithmetic, and Kellaway's form was gone once he had
signed), a second reviewer, and the pages in a real browser. The full
replay from the golden image has still not been run.

### The test database again

The build ran over ten minutes: `openpress_test` was 513 MB a day after it
was last recreated, though the hourly vacuum had run. Recreated, the next
builds were quick, and four builds later it was 183 MB and slow again:
about 45 MB a build, most of it `pg_attribute` and its indexes, which 6.5's
vacuum does not shrink. An hourly vacuum cannot keep up with a session of
many builds. Recreating the database before each build would; that is not
done yet.

An abstract is still one value in `op_revision`, so one over about 8,000
bytes fails; with UTF-8 a character outside ASCII now counts two or three.

## 6 December 2026, later: editors decide on a paper

One of the editors of a work can now decide on it (note
`openpress/doc/decision.txt`, DECISION-1). The user decided four things: any
editor of the work decides, signed with their name; a decision may be made at
any time, and those still awaited are told no review is needed; a decision
is never changed and there is one to a revision; and a reviewer who returned
a review is told the decision by letter and nothing more. Three things were
taken as following from what was already decided and said so: the author is
shown every returned report without names, a decision carries the editor's
own words to the author, and the author's revised paper is the next slice.

### Choices taken on our own recommendation

A decision is the second kind of assertion, with `op_decision` beside it
holding what only a decision has (change `010-decisions.sql`). The work and
revision are repeated there so that a unique index refuses a second decision
of one revision; of two editors signing at once the second waits on the
work's row (`Works.lock`) and then finds the work no longer open.

Which requests a decision closes is settled by number, not by time. The
first implementation compared the request's `asked_at` with the decision's
`asserted_at`, and one test failed: a request made after a decision was
closed by it. PostgreSQL 6.5's `'now'` is the second in which the
transaction began (three sessions in a row gave whole seconds), so a request
that follows a decision within the second cannot be told from one that came
before. The decision now keeps `last_request_no`, the highest request number
there was when it was made, and whoever asks for a review holds the work's
row as whoever decides does, so a request is wholly before a decision or
wholly after it.

The reports that go with a decision are the reviews of the work whose
assertion numbers lie between the decision before and this one. Assertions
are numbered from one sequence in the order they are signed, which gives
the order in time without the clock.

The state of a work is still written in one place: `Works.record` is a
public door to `Works.happened`, which the editorial work uses. Storing a
further revision leaves the state as it was (WORK-1, 7.4), so a revised
paper would be open for a decision while still called `awaiting revision`;
that is for the slice in which authors revise.

The list of requests is one template, `work/requests.html`, shared by the
reviewers' page and the page for deciding. `DecideWork` counts what will
follow a decision by the same rule as `Decisions.decide` but in its own
loop; the two could drift, and a test of the page pins the counts.

### Red before green

The eighteen tests of the domain ran against a do-nothing `Decisions` and
sixteen failed. Which two passed was not noted; they can only have been
tests of what must not happen, which a class that does nothing satisfies.
With the domain written one still failed, which was the fault of the clock above.
The seventeen page tests, three letter tests and the seven new pages of the
house style test were seen failing against do-nothing actions before the
pages were written. Three letter tests then failed on mistakes of mine in
the tests and a phrase broken across two lines of a template.

### The trial, through Apache from the host

The full build passed with 66 test classes, after `openpress_test` was
recreated: at 194 MB the build before it had overrun ten minutes. The
install check was given a probe for the table `op_decision` and for
`DecideWork` in the wiring, failed against the old install as intended, and
`scripts/provision.sh` reinstalled step 99.

Hannah Whitcombe decided on `1999.1/0001`. The page of deciding showed Dr
Kellaway's review and its recommendation; the decision was shown as it would
read (a curly apostrophe in her words came back whole) with what would
follow, one report and one reviewer told; sent to be signed with the
decision changed to "reject" it was shown again and not signed; signed as
shown, it became assertion 2, decision "revise", at
`/works/1999.1/0001/decisions/2`. The work's history has the event
`revision asked` by her and its state is `awaiting revision`. Miles McCarthy
was written to ("The editors' decision on your paper", the outcome and the
link, not her words) and reads the decision with "Report 1"; the page has
neither Kellaway's name nor his recommendation nor a link to his review.
Kellaway was written to at the address he was asked at
(`R.J.Kellaway@example.org`), gets 404 for the decision and is shown none on
the work's page. Hannah is now sent from the page of deciding to the
decision, and the reviewers' page offers her no form. A stranger asking for
the decision is sent to sign in. Miles and Kellaway get 404 for the page of
deciding.

Not tried through Apache: accept and reject, a decision with nobody asked,
the letter `review-not-needed` (no request was open), and two editors
signing at once. The tests cover the first three; the last rests on the
lock and the unique index and has no test.

## 6 December 2026, evening: authors send a revised paper

The author of a submitted paper can now send it again (note
`openpress/doc/revision.txt`, REVISE-1). The user decided four things: a
revised paper is taken when the editors have asked for one and also while
the latest version has failed to typeset, and at no other time; a paper that
answers a decision comes with a required reply, kept as an assertion; the
whole paper is sent again, not only what changed; and of those who agreed to
review, only those who returned a review keep sight of the paper after a
decision. Taken as following from those and said so: a paper that mends a
proof has no reply, and who beyond the editors and the author reads a reply
is left to the second round.

### Choices taken on our own recommendation

The form sends files, and a browser cannot be made to choose a file again,
so a reply cannot be previewed on the same submission as the files without
losing them. The reply is therefore shown first and the files chosen after:
the button that shows looks at no file and keeps none, the button that sends
appears only beside a reply that has been shown, and the paper is taken only
if the reply is the one shown (the same hidden SHA-1 as a review and a
decision). The alternative was to keep the uploaded files between the two
requests, which means files on disk that belong to nothing yet and something
to clear them away. A paper that mends a proof has one button.

A reply is the third kind of assertion, about the new revision, with
`op_reply` beside it naming the decision it answers (change
`011-replies.sql`); a unique index on the decision makes one reply to a
decision. Of two revised papers sent at once the second waits on the work's
row and finds that none would be taken.

On which occasion a revised paper would be taken is one function,
`Revisions.occasion`, asked by the page, by the pages that link to it and
again inside the transaction that stores the revision. "Failed to typeset"
means the latest typesetting of the latest revision failed, so a revision
typeset again from the shell with success is no longer mended, and a
revision that has not been typeset yet takes no replacement.

`Works.revise` gained a form that runs in the caller's transaction and
takes the state and the person, as `submit` already had. A revision that
answers a decision sets the state `revised`; one that mends a proof leaves
it. That settles what the last entry left open: the work no longer says
`awaiting revision` once the revised paper is in.

The narrower sight is two statements changed (`request.reviewer`,
`request.ofReviewer`): agreed, and either not closed by a decision or
answered by a review. `request.standing` leaves closed requests out, so
somebody asked in one round may be asked in the next. A reviewer who reviews
twice is listed once on their account page. That much of a second round
works because the revised paper makes it reachable; the round as such (what
the new reviewers are shown of the old reports and the reply) is not built.

The fields and file checks of submission moved from `Submit` into
`PaperForm`, shared with `ReviseWork`, and the file fields into the template
`work/files.html`. The work page lists decisions and replies together in the
order they were signed.

### Red before green

The sixteen tests of the domain all failed against a do-nothing `Revisions`
and all passed with the first implementation. Of the seventeen page tests
fifteen failed against do-nothing pages (the two that passed assert a 404
and the narrower sight, which the domain already gave), with three letter
tests and six of the house style test's; all passed with the first
implementation after two compile errors (a local list named `revisions`
shadowing the new field in two pages). The build that should have shown the
domain green was cut off at ten minutes by the bloated test database; the
class was run alone to see it pass, and the database is now recreated
before every full build of a session.

### The trial, through Apache from the host

The install check was given a probe for the table `op_reply` and for
`ReviseWork` in the wiring, and `scripts/provision.sh` reinstalled step 99.

Miles McCarthy answered the decision on `1999.1/0001`. The work page and the
decision's page offered him the way; the form came filled in with the title,
abstract and byline of revision 1; his reply, with an em dash in it, was
shown as it would read; sent with the reply changed, nothing was taken; sent
as shown but without the source, nothing was taken; sent as shown with
`manias.tex` (one comment line longer), `manias.bib` and `mania.eps`, it
became revision 2. The history has `revised` by him, the state is `revised`,
the reply is assertion 3 answering decision 2 at
`/works/1999.1/0001/replies/3`, and the typesetting worker made typesetting
2, three pages. He was written to ("We have your revised paper") and Hannah
Whitcombe was ("A revised paper for The Stubbs Review", with the address of
the reply and nothing of it). She reads the reply; Robert Kellaway, who
reviewed revision 1, gets 404 for it and still sees the paper; a stranger is
sent to sign in. The paper is open for a decision again, the page of
deciding leads to the reply, and the reviewers' page has its form back.
Hannah and Kellaway get 404 for the page of revising, and so does Miles once
the paper is sent.

The trial showed two faults in the letters that no test had: the author's
letter ran two paragraphs together, and both letters broke their lines
badly once the handle was filled in. The templates were reflowed and the
test given an assertion for the paragraph.

Not tried through Apache: mending a proof (the installed paper typesets),
asking a reviewer a second time, and two revised papers sent at once. The
tests cover the first two; the third rests on the lock and the unique index
and has no test.

## 6 December 2026, late evening: the second round

A revised paper can now be reviewed with what went before in view (note
`openpress/doc/round.txt`, ROUND-1). The user decided four things: whoever
agrees to review the revised paper, new or returning, reads the earlier
reports and the author's reply; the editors ask an earlier reviewer again
with one button, and that person still answers yes or no; the proof of every
version is linked from the paper's page for all who see the paper; and each
decision's page keeps only the reports of its own round. Taken as following
from the first and said so in the note: the editor's words to the author are
not shown to reviewers, and authors and reviewers are told on their forms
who will read what they write.

### Choices taken on our own recommendation

The reviewers get a page of their own, `/works/PREFIX/NUMBER/rounds`, rather
than admission to the pages of the decision and the reply. Those pages name
the editor who decided, carry the editor's words and link to each other; the
new page has the reports under "Report 1, Report 2" as the author saw them,
and the reply, and nothing else. `Rounds.read(reader, work)` builds it from
what is already kept (the decisions, `Decisions.numbered` for each one's
reports, the replies), so the slice has no table and no schema change.

Which rounds a reviewer reads is settled by numbers, as closing requests was:
a reviewer reads the round of every decision whose `last_request_no` is below
the latest request by which they see the paper (the sight rule of REVISE-1,
8, in a statement of its own, `request.sighted`). A reviewer of the first
round reads nothing, a reviewer of the second reads the first, and someone
released without a review reads nothing by that request. The editors of the
work read every decided round, so that they see what their reviewers see;
the author gets 404, having the decision's page already.

Asking again is `Reviews.ask` at the name and address of the earlier
request, found through `Reviews.askable(work)`: for each address, the last
request that a decision closed and a review answered, unless somebody at
that address is asked now. There is no flag on the request. The letter
learns what to say from the database: `revised` is whether the work has had
a decision (a proof mended before any decision is not a revised paper), and
`returning` is whether a review has ever answered a request to that address,
so an editor who types the address instead of pressing the button sends the
same letter. A job queued before this slice has neither field and reads as
the first-round letter.

The paper's page gives each listed revision the proof of its latest
typesetting when that succeeded; the log stays with the latest revision.
`ShowTypeset` already sent any typesetting of the work to whoever may see
it, so nothing changed there.

### Red before green

The nine tests of the domain all failed against a do-nothing `Rounds` and
do-nothing `askable` and `askAgain`, and passed with the first
implementation; the build meant to show that was cut off at ten minutes
after 64 classes, and the class was run alone to see it pass. All nine page
tests failed against a do-nothing `ShowRounds` and unchanged templates, with
five of the house style test's thirteen and two of the three new letter
tests; the third asserts that a first request says nothing of revision,
which was already true. Everything passed with the first implementation: 70
test classes on a fresh test database.

### The trial, through Apache from the host

The install check was given a probe for `ShowRounds` in the wiring, and
`scripts/provision.sh` reinstalled step 99 (the build took 492 seconds).

Hannah Whitcombe's reviewers' page for `1999.1/0001` offered "Ask Dr Robert
Kellaway again" at `R.J.Kellaway@example.org`, "who reviewed revision 1";
pressed, it made request 2 and the button went. The letter says "whether you
would review a paper again. You reviewed an earlier version of it", gives
the revision and what he will be shown, and reads properly. Before
answering, Kellaway got 404 for the earlier rounds and was sent to his first
review from the page of writing. He agreed by the link; his page of the
paper then led to the earlier rounds and gave "Revision 1 as PDF" and
"Revision 2 as PDF", both of which came as PDF. The page of the earlier
rounds showed Report 1 (his own, unnamed) and Miles McCarthy's reply, with
no link to a review, decision or reply and no recommendation. The page of
writing led there too and said the report goes to later reviewers. He
returned a second review (accept), which is assertion 4, about revision 2,
at `/works/1999.1/0001/reviews/4`; the editor's list links reviews 1 and 4
and has no button now. Miles gets 404 for the earlier rounds and his page
has both proofs; a stranger gets 404. The paper is open for a second
decision.

The reply begins "Dear Dr Whitcombe", so a reviewer learns from it which
editor decided. That is the author's own wording, the reviewer was asked by
an editor by name, and the form now tells authors who reads the reply; it is
recorded here because no rule of ours produces or prevents it.

Not tried through Apache: a reviewer new to the paper reading the first
round, an earlier reviewer declining, the new sentence on the form of
revision (the installed paper is not awaiting revision) and a third round.
The tests cover all four.

## 6 December 2026, night: publication

What acceptance sets going is built in two parts with a note each:
`openpress/doc/press.txt` (PRESS-1), the final copy and passing for press,
and `openpress/doc/publication.txt` (PUBLISH-1), issues, publishing and
what the public reads. The user decided four things. After acceptance the
author may send the whole paper again as its final copy, and nothing is
published until the author has passed its proof for press. An article is
published the moment an editor publishes it, into the journal's open issue,
which the editors close and follow with the next when they choose. Each
article is paged from 1 and cited by its number, `The Stubbs Review 1
(2000), no. 3`, with its handle, and the proof the author passed is the PDF
published, byte for byte. The author keeps copyright; on passing for press
they give the press leave to publish and preserve the article for good, not
exclusively, and every reader leave to copy it whole and attributed.

### Choices taken on our own recommendation, part one

The terms of publication are one text, `terms.txt` beside the classes, in
the mail conventions that `iterator-text` renders. Passing for press is the
fourth kind of assertion, and its text is the terms as they stood when the
author ticked the box, so that a later change of the terms leaves every
earlier agreement readable as it was made. The row of `op_passing` names
the typesetting that was on the page.

Only the proof that was shown can be passed. The form carries the SHA-1 of
the proof's number and the terms in the hidden field `shown`, as the forms
of review and decision carry the digest of what was previewed; if the paper
has been typeset again meanwhile, or the terms have changed, the page is
shown again as it now is and nothing is passed.

A work is passed once (a unique index on the work), the passing is never
withdrawn, and after it no final copy is taken. Before it the author may
send a final copy as often as they like; its event is `revised` and the
state stays `accepted`. A final copy never reopens the paper for a
decision: `Decisions.finished(state)` is true of accepted, rejected, passed
and published works, and both `Decisions.isOpen` and `Revisions.occasion`
ask it. Two older tests of `RevisionsTest` asserted that nothing is taken
from the author of an accepted paper; they were changed with REVISE-1 3.4.

Until the article is published the passing is read by its signer and the
editors of the work, not by reviewers, and the page of the paper links it
for them only. A stranger who follows the address is sent to sign in,
because an editor arrives there from a letter.

The label of the box is short, "I pass this proof for press on these
terms", and the paragraph above it says what ticking means. The first
wording put the whole statement in the label, and the house style's Lynx
test refused it: a label must be found on one line of a text browser.

### Choices taken on our own recommendation, part two

Articles are numbered through the volume, not the issue, because the
citation the user chose has no issue in it: `The Stubbs Review 1 (2000),
no. 3`. The number is the count of the volume's articles plus one, taken
while the journal's row is held `for update` (statement `issue.hold`), so
that two editors publishing at once get two numbers. The journal and the
volume are written again in `op_article` so that a unique index can refuse a
number used twice; 6.5 has no index across tables.

There is no column that says an issue is open. Issues are rows that are
never changed, and the open issue of a journal is its latest; opening the
next one is what closes it. The editor chooses only between the next issue
of the same volume and the first of the next volume, so no number can be
skipped, and types the year the issue bears, which the clock would get wrong
for an issue published in January for the year before.

The article has no address of its own: it is the page of the work, at the
address the work has had since it was submitted, which the author has been
sent in every letter and which carries the handle. The same template shows
the article to anybody and, beneath it, the record to those who could see
it before; a reader who is not one of them is given none of the values the
record needs, so nothing of it can be rendered for them by mistake. The PDF
is the passed proof at the address it had as a proof; `ShowTypeset` sends
that one file of that one typesetting to anybody and everything else as
before. The passing becomes public with the article, since its text is the
terms a reader is given.

`ShowHome` replaces the `ShowPage` that rendered the home page, which now
lists the journals. The page of a journal is public and gives its editors
the ways to the submissions and the issues, which until now were reached
only from the account page.

Publishing has no preview and no words: it is one button on a page that
says what will be published, where, and that it cannot be undone. Anybody
signed in who comes to that address after publication is sent to the
article.

### The heap of a test class

With the pages of publication in place an older class, `DecisionPagesTest`,
failed in its seventeenth test with `OutOfMemoryError` in `setUp`. JUnit 2
makes one object for every test of a class and keeps them all until the
class has been run, so whatever each `setUp` built (a database with its
mapper and statement files, the pages, their templates) stays reachable:
`-verbosegc` showed about 2 MB more in use after each test and the heap at
53 MB when it gave out. Nothing leaks in the application, which makes these
things once. `iterator-build` now runs each test class with `-Xmx128m`
(BUILD 3.3), with a test of its own that keeps 80 megabytes, seen to fail
first. The alternative, setting every field to null in every `tearDown`,
is forty classes of chore and fails silently for the class that forgets.
What the 2 MB of a fixture consists of was not measured.

### Red before green

Part one: the eleven tests of `PassingsTest` all failed against a
do-nothing `Passings` (five failures, six errors) and passed with the first
implementation; the eleven of `PressPagesTest`, three new letter tests and
six of the house style test's thirteen failed against a do-nothing page.
With the pages in, two things were still wrong and were found by the tests:
a letter broke "pass it for press" across two lines, and the label of the
box was too long for Lynx. The assertions on `getProof` and `getPages` in
`PassingsTest` were added with their code and never seen to fail.

Part two: the twelve tests of `IssuesTest` all failed against do-nothing
`Issues` and `Publications` (nine failures, three errors) and passed with
the first implementation, 73 classes. The sixteen of `PublicationPagesTest`
all failed against do-nothing pages, with the two new letter assertions and
six of the house style test's thirteen; all passed with the first
implementation of the pages, and the build then stopped at
`DecisionPagesTest` for want of heap (above). 74 test classes on a fresh
test database. The house style test renders 80 pages.

### The trial, through Apache from the host

`scripts/provision.sh` reinstalled step 99, whose check now looks for the
tables `op_passing` and `op_article` and for `PassForPress` and
`PublishWork` in the wiring (the build took 641 seconds).

Hannah Whitcombe got 404 at `/works/1999.1/0001/publication` while the
paper was only revised, accepted it (decision 5, shown and signed), and
got 404 there still. Miles McCarthy's page of the paper then offered both
ways: send a final copy, or read the proof and pass it for press; the page
of passing showed the proof of revision 2, the five terms and the box. He
sent a final copy, the three files with an acknowledgement added to the
source: revision 3, state still `accepted`, typeset within half a minute
as typesetting 3. The two letters say "the final copy" in their text; their
subjects are those of any revised paper. The page of passing now showed
the proof of revision 3. Sent without the box ticked it answered "Nothing
is passed for press until this box is ticked" and passed nothing; ticked,
it sent him to the paper, now `passed for press`, and the same address
showed what he had signed with the terms in full. The form of the final
copy was then 404 for him. Before publication a stranger at the passing was
sent to sign in, Robert Kellaway got 404 there, and a stranger got 404 for
the paper. Hannah's letter gave the address of publication.

There the page said The Stubbs Review had no issue open and had no button.
Miles, as an editor of the journal, could see the page of issues, and got
404 for the publication of his own paper. Hannah's year "MM" was refused;
"2000" opened volume 1, issue 1. The page of publication then named the
proof, the terms and the issue, and its one button published the paper:
article no. 1 of volume 1. The address of publication now sends everybody
to the article, and Miles was written to with the citation.

A stranger then read, without signing in: the home page, which lists The
Stubbs Review; the journal, with its one issue marked as the open one; the
issue, with the article; the article at `/works/1999.1/0001`, with "The
Stubbs Review 1 (2000), no. 1", the handle, the three days, the abstract
and the copyright paragraph; the passing with the terms; and the PDF,
67,671 bytes beginning `%PDF-1.2`, from `/works/1999.1/0001/typeset/3/manias.pdf`.
The same stranger got 404 for the log of that typesetting, for the proofs
of revisions 1 and 2, for the rounds, the reviewers and the forms, and was
sent to sign in at a decision, a reply and a review, as before. Miles sees
the article with the record of the paper beneath it; so does Kellaway, with
his review. `lynx -dump` in the guest reads the article and the issue
properly.

Two wordings seen in the trial were mended afterwards, each with an
assertion seen to fail first: the form of the final copy was headed
"Revise ..." and spoke of "the revised paper" (it is now "The final copy
of ..."), and the page of issues said "0 of its articles so far".

Left as they are and worth knowing. The article says "volume 1 (2000)" and
"Copyright 2000" beside "Received 5 December 2026", because the editor
typed the year of the story and the guest's clock runs on real time, the
known departure. The subjects of the letters about a final copy do not say
it is one. A stranger asking for a decision, reply or review of any paper
is sent to sign in, as since REVIEW-2, and a published paper has not
changed that.

Not tried through Apache: a second issue, the next volume, a second article
and its number, two editors publishing at once, a typesetting made between
the showing of the proof and the passing. The tests cover all but the two
editors at once, which rests on the row held `for update`.

## 10 December 2026: corrections

Corrections and withdrawal were asked for together, and the user decided
four things before anything was built. A mistake in a published article is
put right by a notice beside it; the article and its PDF never change, and
the guide's third principle was reworded to say so. The author writes a
correction and an editor of the paper publishes or declines it; an editor
may also write one for a fault of the press, and the author is told. An
author withdraws a paper alone, by one signed act, at any time before
passing its proof for press; after that the author can only ask, and an
editor may release the paper instead of publishing it. Editors retract an
article with a signed notice and the article stays readable, marked; and
the press itself, from the shell, can withhold the text for legal cause,
for which term 5 of the terms of publication gains "unless the law
requires". The work is taken as three stories with a note each. This entry
is the first, `openpress/doc/correction.txt` (CORRECT-1).

### Choices taken on our own recommendation

A correction is the fifth kind of assertion, about the revision that was
published, and its text is the correction. What became of it is a row of a
second table, `op_correction_outcome`, written once: `published` with the
next number of the article, or `declined` with the editor's words. Nothing
is updated, so both tables carry the rules that refuse `UPDATE` and
`DELETE`, and a correction's standing (proposed, published, declined) is
read from whether it has an outcome and which.

One proposal of the author's waits at a time. A second sent while the
first is unanswered would give the editors two texts to reconcile, and the
author can say everything in one; an editor's own correction does not wait
on it. Published corrections are numbered per article from 1, in the order
of publication, which is not always the order of signing. The number is the
count of the article's published corrections plus one, taken while the work
is held (`Works.lock`), and a unique index on work and number backs it.

An editor cannot alter a correction, only publish it as signed or decline
it with words (required, at most 2,000 characters). The letter that tells
the author of a decline carries the address and not the words, as the
letter of a decision does. A published correction is an event of the work,
`corrected`, by the editor who published it; the state stays `published`. A
proposal and a decline are no events: the history of a work is what
happened to the article, and neither changed it.

The author of a correction is the person who submitted the paper, as
everywhere else. The editors of the work are the journal's editors except
its submitter, so an editor who is the author proposes like any author and
cannot publish their own.

The article's page says at its head that it has been corrected, how often
and when last, and that the PDF does not have the corrections in it; the
corrections follow the article in full, each with the day and who signed
it, and each has an address of its own. The anchor is `<a name>`, not an
`id`, because Netscape 4 follows only the former. The issue's page marks a
corrected article. Reviewers are shown nothing of a correction that is not
published, though they still see the record of the paper.

Alternatives passed over: a new revision typeset and published in place of
the old (the user's first decision rules it out); a correction listed among
the contents of the open issue as a printed erratum is (left for later,
CORRECT-1 section 7); letting an editor edit the author's words (it would
no longer be the author's signed statement).

### Two things PostgreSQL 6.5 taught

One `CHECK` constraint that said the whole rule of an outcome (published
with a number and no words, or declined with words and no number) was
refused when the table was made: "Tuple is too big: size 11064". 6.5 keeps
each constraint, parsed, in one row of its catalogue, and a row holds about
8,000 bytes. The rule is three small constraints instead. A trial in the
scratch database before that showed that a unique index on `(work_no,
number)` admits any number of rows whose number is null and refuses a
number used twice, which is what lets one table hold both outcomes.

The test database was dropped a few seconds after the guest booted, while
the boot's own vacuum (`/etc/rc2.d/S92openpress-vacuum`, which keeps trying
for five minutes) was running on it. A backend died ("BufferAlloc: cannot
write block ... pg_attribute_relid_attnam_index", "mdblindwrt: oid of db
openpress_test is not ..."), the postmaster reinitialised, and afterwards
`pg_database` still listed a database whose directory was gone: it could be
neither created nor connected to. Dropping it once more and creating it
mended that; the database `openpress` was untouched (its event count and
the published article were checked). The rule now is to look for the
vacuum (`ps ax | grep "[o]penpress-vacuum"`) before dropping. Also learnt:
6.5's `psql` runs only the last of several `-c` options; use `-f`.

### Red before green

The domain tests (`CorrectionsTest`, 12) were run against a `Corrections`
whose methods answered no, nothing and nobody. The first run was red for
the wrong reason, the constraint above failing in every `setUp`; with that
mended it was 3 failures and 9 errors, each for the missing behaviour, and
green with the real class. The page tests were run against pages that
answered 404 and without the templates: `CorrectionPagesTest` 10 of 10
failed, the three letter tests had no template, and `HouseStyleTest` failed
6 of 13. With the pages they passed, except one letter test of mine that
asked its fixture for two letters where the helper allows one; it became
two tests. `HouseStyleTest` has 96 pages.

### The hourly vacuum met a build

The first whole build stopped at its 67th test class,
`ReturnReviewPagesTest`: nine `setUp`s in a row failed with "Relation
'op_issue' already exists", beginning as the clock passed 18:37. That is
the minute at which cron vacuums `openpress_test` (step `87-vacuum`). The
scratch database's catalogue was left inconsistent, `pg_class` saying that
`op_issue` had two CHECK constraints and `pg_relcheck` holding neither
("RelCheckFetch: 2 record not found for rel op_issue"), so the table could
be neither read nor dropped, and every later `setUp` failed on it. 6.5's
`VACUUM` and a `CREATE TABLE` in another backend had met in the catalogue.
Only the scratch database was touched; it was dropped and created, and the
build was run again clear of minute 37.

This had not been seen before, in several dozen builds of ten minutes and
more, some of which must have spanned that minute. Why now is not known;
it may only be that the two seldom touch the same catalogue rows at once. Until it is decided what to do about
the hourly vacuum, a whole build is started so as not to span minute 37
of the hour.

### The trial of corrections

Installed by `scripts/provision.sh` (build 855 s) and tried from the host
through Apache on the first article, `1999.1/0001`. A stranger and the
reviewer got 404 for the page of correcting. Miles McCarthy proposed a
correction that was in truth a new finding; it was refused without words,
shown, refused when signed without having been shown, and taken when signed
as shown (assertion 7). A stranger who followed its address was sent to
sign in, the reviewer got 404, and the article said nothing of it; the
page of correcting told Miles that one was waiting. Hannah Whitcombe could
not decline it without a word, and declined it with a few; Miles read them
and the way to propose another. His second (assertion 8), that Francis
wrote within six years of the mania and not five, she published as
correction 1; his own attempt to publish it did nothing. She then signed
one for the editors (assertion 9), which was published as correction 2
when she signed it. A stranger read both on the article's page under the
notice at its head, and correction 1 at its own address; the issue marks
the article; the PDF is the same 67,671 bytes; the author's record lists
all three and the reviewer's none that is unpublished. The four kinds of
letter were read with `scripts/guest-mail`, and the article and the issue
with `lynx -dump` in the guest.

One wording was mended after the trial, test first: the letter about a
correction the editors wrote said "and it bears that name"; it now says
"The editors wrote this one themselves, and it is signed for them." The
installed letter has the old sentence until the next install.

Left as they are: the days on the pages are of 2026 beside a volume of
2000, as everywhere; a declined correction stays on the author's record
for good; an editor is not reminded of a proposal that waits.

## 10 December 2026, evening: withdrawal

The second of the three stories, `openpress/doc/withdrawal.txt`
(WITHDRAW-1). The decision was the user's: the author withdraws a paper
alone, by one signed act, at any time before passing its proof for press;
the editors and reviewers are told and nothing is deleted; after passing,
the author can only ask, and an editor may release the paper instead of
publishing it.

### Choices taken on our own recommendation

A withdrawal is the sixth kind of assertion, about the latest revision,
and its text is what the author wrote to the editors. The words are
optional when the author withdraws alone and required when the author
asks, because then somebody has to judge; either way they are at most
2,000 characters, and a box must be ticked. There is no preview: unlike a
review or a correction, nobody but the editors reads the words.

The row of `op_withdrawal` says whether the withdrawal took effect as it
was signed or was asked, and a unique index makes one a work; so an author
asks once. A release is a row of `op_release`, one a work. As with
corrections nothing is updated: the standing of a withdrawal is `withdrawn`
if it took effect or has a release, otherwise `asked`.

An editor releases only a paper whose author has asked; an editor has no
way to withdraw a paper of their own motion. An editor who publishes
instead has answered by doing so, and there is no separate act of
refusing: the page of publishing says in strong words that the author has
asked, and leads to what was written. A rejected paper is not withdrawn,
there being nothing left to take back.

A withdrawn work is finished in the sense `Decisions.finished` already
had, so no decision, revised paper, final copy, passing or publication
follows; that one method gained the state. Its requests for review are
closed as a decision closes them. The five statements of `reviews.sql`
that ask whether a decision has closed a request now also ask whether the
work's history has the event `withdrawn` (the record, not the convenience
copy of the state). So a reviewer who had only agreed sees the paper no
longer, and one who returned a review still does, exactly as after a
decision.

Letters: `paper-withdrawn` to each editor of the work; `review-withdrawn`
to the address of each request that no decision had closed, thanking those
who had returned a review and telling those who had agreed or not yet
answered that none is needed; `withdrawal-asked` to each editor of the
work; `paper-released` to the author. The author who withdraws alone gets
no letter, as the author who passes a proof gets none: the page says what
was done. Requests are read before the event is recorded, because after it
they are all closed.

Left for later (WITHDRAW-1, 9): the editors' and authors' lists do not
show a paper's state, so a withdrawn paper stands in them as before; a
withdrawal cannot be taken back; a paper submitted again is a new work
with no tie to the old.

### Red before green

`WithdrawalsTest` (12) against a class that answered no and nothing: 5
failures and 7 errors, all for the missing behaviour. With the real class
11 passed; the twelfth was my own miscount (Eileen Power's paper has two
editors, so two letters), corrected in the test. `ReviewsTest`,
`ReturnedReviewsTest` and `RoundsTest`, whose statements were widened,
stayed green. The page tests against a page that answered 404: 7 of 9
failed (the two that passed assert only that something is absent), five
letter tests had no template, `HouseStyleTest` failed 6 of 13; all green
with the page. `HouseStyleTest` has 108 pages.

### The hourly vacuum removed

Decided by the user on 10 December 2026, after the collision recorded
above: cron's hourly `vacuum` of `openpress_test` is gone. The test
database is dropped and created before every whole build, which keeps it
small, so the hourly vacuum did little good and could do harm whenever a
build spanned minute 37. Step `87-vacuum` now removes
`/etc/cron.d/openpress-vacuum` from a machine that has it and installs
only the vacuum at boot; its check requires the cron file to be absent.
The README's table of steps and `tests/provision.test.sh` say the same.
The alternative, leaving the line and starting builds clear of minute 37,
was a rule for people to remember; this one is a property of the machine.

### The trial of withdrawal

Installed by `scripts/provision.sh` (which also took the cron line away;
the install's own build was 1078 s) and tried through Apache from the
host with invented papers by Robert Kellaway, both with the first
paper's files.

`1999.1/0002`, "Second Thoughts on the Railway Subscribers": Hannah
Whitcombe asked Grace Hopper to review it and she agreed. A stranger at
`/withdrawal` was sent to sign in; the editor and the reviewer found
nothing there (404); the author's form was refused without the box
ticked, was not an editor's to send, and was taken with it. The page then
showed the withdrawal to the author and the editor with what he wrote;
the paper's page said "State: withdrawn" and offered the editor no
decision; the reviewer got 404 for the paper and could not use her
request; a second withdrawal was not taken. Letters 98 to 100: both
editors and the reviewer.

`1999.1/0003`, "The Subscribers Counted Again": typeset, accepted by
Whitcombe, passed for press by Kellaway. His form was then for asking,
was refused without a reason, and was taken with one; the paper stayed
"passed for press"; the page of publishing and the paper's page told the
editor that the author had asked; the author's own press of the button
did nothing; Whitcombe released it, the page named her, the paper was
withdrawn and could not be published. Letters 107 to 109: both editors
asked, the author told of the release. A stranger got 404 for both
papers.

One check of the trial script reported wrong and was wrong itself: it
looked for the absence of "withdraw it" on a page whose own sentence says
the author "can no longer withdraw it yourself".

## 10 December 2026, night: retraction

The third story's first half, `openpress/doc/retraction.txt` (RETRACT-1).
The decision was the user's: the editors retract with a signed notice and
the article stays readable, marked as retracted.

### Choices taken on our own recommendation

A retraction is the seventh kind of assertion, about the revision that
was published, plus a row of `op_retraction` (change `016-retractions.sql`,
one a work, never changed). The state of the work stays `published` and
the event `retracted` joins its history, as `corrected` does: a retracted
article is still an article of its issue with its number and citation,
and every place that asks whether a work is published goes on getting the
right answer. Whether an article is retracted is read from the table
(`Article.isRetracted()`), not from the state.

Any one editor of the paper retracts, as any one decides and publishes;
the author and the other editors are written to (`article-retracted`,
with the signer's name and the address of the notice and none of its
words). The author cannot retract and has no page for asking: an author
writes to the editors. The notice is shown before it is signed, like a
correction, because readers read it.

The page's heading and title begin "Retracted: ". The period reason given
in the note is that the title is what an indexing program shows of a page
and what a bookmark keeps. The notice stands in full above the
corrections and has an address of its own, `/works/.../retraction`, which
is the form until the article is retracted and the notice afterwards. The
PDF is not marked, and the page says that it is not.

A retracted article can still be corrected: the notice cannot be changed,
so a correction is the only way to mend one.

Left open at first, and put to the user: the terms of publication said
that a correction is published beside an article and did not mention
retraction. Decided the same night (below): they now do.

### Red before green

Against classes that did nothing: `RetractionsTest` 9 failures of 10 (the
tenth asserts only that nobody else retracts), `RetractionPagesTest` 5 of
6 (the sixth only that a correction can still be made), two letter tests
with no template, `HouseStyleTest` 6 of 13.

The whole build with retraction, on a recreated test database: 80 test
classes green in 1167 s.

### A commit that left its new files out

The first CVS commit of retraction carried only the changed files. The
new ones had been listed with `cvs -n -q update` into a shell variable
and handed to `cvs add` as `$NEW`; the host's shell is zsh, which does
not split a variable into words, so `cvs add` got one argument with line
ends in it, failed, and the `commit` after it went ahead (the two were
joined with `;` after a pipe to `tail`, which hid the status). The
repository then held a state that does not build: `Tables` named a change
that was not there. A second commit a minute later added the eleven files
and says in its message that the two are one change. The history was not
rewritten: that would be a destructive operation on the repository. From
now on new files are named to `cvs add` one by one on the command line,
and `cvs -n -q update` is looked at for `?` lines after every commit.

## 10 December 2026, night: withholding

The third story's second half, `openpress/doc/withholding.txt`
(WITHHOLD-1). The user decided the frame (the press itself, from the
shell, for legal cause; page, citation and a statement remain; the PDF is
not sent; nothing is deleted; the terms gain "unless the law requires")
and, the same evening, the two points left open: the abstract goes with
the PDF, and nothing typeset is sent to anybody through the web, the
author, editors and reviewers included.

### Where the 1999 interest groups stood on the two points

On the abstract, the lawyer's position was that a press which has had
notice and leaves a defamatory sentence up in the abstract has withheld
nothing, and the sysadmin's that one rule (none of the author's prose is
served) is easier to run; the editors and the librarian would have kept
the abstract, since it is what catalogues and citing authors rely on. On
who is refused, the lawyer's position was that publication to one person
is publication, and the sysadmin's that one rule in one class has no "who
is asking" branch to get wrong; the editors would have wanted to read the
passage complained of from their own browsers, and the preprint
tradition never locks an author out of their own paper. The stricter
answer was taken on both, because it is the one that discharges the duty
the feature exists for; either can be relaxed later without touching the
schema.

### Choices taken on our own recommendation

A withholding is not an assertion. Nobody of the system's people signs
it: it is the press's act, done by whoever has the shell, as a journal is
founded. So it is a row of `op_withholding` (change
`017-withholdings.sql`: work, statement, time; one a work, never changed)
and an event `withheld` in the work's history with no person, for which
`Works.record` gained a form without one. The state stays `published`.

The statement is at most 2,000 characters so that it fits one row of
6.5 whatever its characters, and is rendered through the same markup as
every other signed text. `Withholdings.withhold(handle, statement)`
refuses with words for the person at the shell (`IllegalArgumentException`,
which `Command` prints): no such work, not published, withheld already,
no statement, too long.

Every address under `/works/H/typeset/` of a withheld work answers with a
redirect to the article's page, where the statement stands, whoever asks
and whatever is named, the log included: TeX's log quotes the text in its
warnings. A 404 would have told the reader of a citation nothing.

On the article's page the abstract and the way to the PDF give place to
the statement; the sentences about the PDF in the notices of correction
and retraction are dropped; and the invitation to copy the article is
dropped, though the authors' leave to readers stands in the terms as they
were signed: the press does not go on inviting copies of a text it may
not send. The record, for those who see it, says that the proofs are not
sent. The issue says "Its text is withheld." Corrections and a retraction
stay, and either can still be made of a withheld article.

A withholding is not lifted through the program: there is no method for
it and the row cannot be deleted. Whoever keeps the machine would have to
do it by hand, and a later note would have to say how.

The fifth term now reads "is not altered, and is not taken away unless
the law requires it". Passings already signed keep the terms as they were
signed, which is what the assertion's text is for.

The author and the editors of the paper are written to
(`article-withheld`), with the address of the article and none of the
statement, which is public there.

Left for later (WITHHOLD-1, 7): withholding a title, a name or a
correction; a paper not yet published; one revision and not another; who
at the press may decide, and a record of the demand made of it.

### Red before green

Against a class that did nothing: `WithholdingsTest` 8 of 8,
`WithholdingPagesTest` 5 of 5, the terms' test in `PassingsTest`, two
letter tests without a template. `HouseStyleTest` was green before and
after: against the do-nothing class its three new pages were ordinary
pages, so it was never red for this story and proves only that the
withheld pages, once they existed, keep the house style.

The whole build with withholding, on a recreated test database: 82 test
classes green in 1261 s.

### The trial of retraction and withholding

Installed by `scripts/provision.sh` and tried from the host through
Apache, and for withholding through the guest's shell, on a fourth
invented paper so that the first article stays as it was: `1999.1/0004`,
"A Third Count of the Subscribers" by Robert Kellaway, typeset, accepted
by Hannah Whitcombe, passed for press and published as The Stubbs Review
1 (2000), no. 2.

Retraction: a stranger and the author found nothing at `/retraction`
(404); the paper's page offered the way to Whitcombe and not to Kellaway;
Miles McCarthy, the other editor, had the form too. A notice without
words was refused; it was shown as it would read; it was not signed after
being changed, nor by the author with the form's own fields; signed as
shown, it was read by a stranger at its address. The article's page then
had "Retracted: " in its heading, the strong sentence at its head and the
notice under "Retraction"; the PDF was still sent; the issue marked it;
nobody could sign another; a correction could still be made. Letters 119
and 120: the author and the other editor.

Withholding: `Command ... withholdings withhold` refused a work that is
not there and one that is not published (`1999.1/0003`, withdrawn), each
with its words and a status other than 0; withheld the text of
`1999.1/0004` with a statement; and refused a second time ("withheld
already"). The article's page then gave the statement in place of the
abstract and the PDF, without the invitation to copy, and kept its
citation, handle, terms and retraction; the address of the PDF sent a
stranger, the author and both editors to the article's page (302), and
the log's address did the same for an editor; the author's record offered
no proofs; the issue said "Retracted. Its text is withheld."; the first
article was untouched. Letters 121 to 123: the author and both editors.
The article and the issue were read with `lynx -dump` in the guest.

### The terms say that an article may be retracted

Decided by the user on 10 December 2026, after the three stories: the
fifth clause of the terms of publication now ends "A correction, or a
notice that its editors retract it, is published beside it", so that an
author agrees to the terms knowing that an article can be marked as
retracted. Test first: the terms' test in `PassingsTest` was given the
words and failed (1 of 11), then passed with the clause, with
`PressPagesTest` (11). PRESS-1's summary of the terms and RETRACT-1's
first section say the same. Passings already signed keep the terms as
they were signed.

## 11 December 2026: the editors' list divided by who must act

Asked for by the user after the stories of correction, withdrawal,
retraction and withholding: the editors' list of a journal (EDITOR-1)
showed nothing of where a paper stood. Put to the user as three options,
by where the 1999 interest groups would stand: one list with the state on
each line (the technical lead: least code, nothing derived); one list
with state and counts of reviews (the DBA: show the facts, classify
nothing); and the list divided by who must act next, with state and
counts (the managing editor's desk; the designer, for headings in Lynx).
The user took the third, which was our recommendation: later editorial
systems all came to queues by who must act. Note EDITOR-2.

### Choices taken on our own recommendation

A paper of the reader's own goes under a fifth heading, "Your own
papers", with its state and proof and nothing else. The alternative,
placing it like any other, would have told an editor-author that their
paper lies "with its reviewers", which REVIEW-1 6.3 forbids; leaving it
out of the list would have hidden from an editor a paper their journal
holds.

Nothing is stored: `Listings.ofJournal(reader, journalNo)` works each
line out inside one transaction from the state of the work, the latest
typesetting of its latest revision, its open requests, a withdrawal asked
for, and a correction waiting. The alternative, a column kept in step by
every class that changes a paper, was a second truth to go wrong; the
cost of the choice is about six statements a paper each time the page is
asked for, which a journal of a few hundred papers will feel and which
dividing the list into pages will have to answer later.

The rule's order of precedence is the note's section 3.2. Two points in
it were judgement: a failed proof puts a submitted or revised paper with
its author even while reviewers are at work, because nobody can read
what was not typeset; and a published article with a correction proposed
goes back to "Waiting for the editors", since that part is the list of
what the editors owe, not of unpublished papers. Requests declined or
lapsed are not counted, and a paper all of whose reviewers declined is
"nobody is reviewing it", the same as one nobody was asked about.

The part of the editors is always shown, saying "No paper waits for the
editors." when it is empty; the other parts appear only with a paper in
them. A line is now sentences ("State: revised. Ready for a decision;
reviews returned: 2. Proof typeset, 3 pages."), because a directive of
the template is a whole line and clauses joined by semicolons could not
be made optional without a space before the semicolon; the three proof
phrases of EDITOR-1's test changed their capitals for it. The line is one
template, `journal/line.html`, included by each part's loop. Order within
a part stays the latest submitted first; how long a paper has lain where
it lies is not kept or shown yet.

`ShowSubmissions` now takes `(journals, listings, accounts, templates)`;
the wiring has the component `listings`, and step 99's check looks for
it. No table and no statement is new.

### Red before green

Against a `Listings` that gave an empty list and an action that answered
404: `ListingsTest` 9 of 9 (8 errors "is not listed", 1 failure),
`ShowSubmissionsTest` 9 of 10 (the tenth is the account page, which did
not change). The page's test did not compile at first, through three
slips in the test itself (two static helpers calling JUnit's `assert`,
two local names already taken in `HouseStyleTest`). `HouseStyleTest` was
not run red. Green at the first run of the implementation: 9, 10, and
`HouseStyleTest` 13 with 121 pages (two new: the list in its parts for
an editor, and for an editor with papers of their own).

### Built, installed and tried

The whole module built with its tests in the guest, 83 test classes in
1246 s, through `scripts/provision.sh`, whose step 99 found no `Listings`
in the wiring and installed again. That is the way for any change to the
wiring: `scripts/forge-install` leaves `/etc/openpress/web` as it finds
it, and the new `ShowSubmissions` would not have been made from the old
wiring. Committed to CVS in one commit with its five new files, each
named to `cvs add`, and `cvs -n update` showed nothing left afterwards.

Tried through Apache from the host on the installed data. Hannah
Whitcombe is given "No paper waits for the editors." and four papers
under "Finished" (`1999.1/0004` "State: published. Retracted. Its text is
withheld.", two withdrawn, the first article published). Miles McCarthy
is given the same three of Robert Kellaway's and his own article apart
under "Your own papers". Kellaway, an author and no editor, gets 404.
Kellaway then proposed a correction of `1999.1/0004` through the form
(assertion 17; letters 126 and 127 to the two editors), and the paper
moved to "Waiting for the editors" for both of them: "State: published.
Its author proposes a correction. Retracted. Its text is withheld." The
proposal is left unanswered, so that the installed list has something in
its first part. The parts for reviewers and authors were not seen through
Apache: nothing in the installed database is open; they are covered by
`ShowSubmissionsTest` and the two pages of `HouseStyleTest`.

## 11 December 2026: search, ht://Dig installed

The second of the two stories the user asked for. The guide's section 8
already said that ht://Dig digs the public pages each night; when the
arguments were listed the day before, our recommendation had been fielded
search from the database, made without re-reading that sentence, and it
was withdrawn when the decision was put. Three decisions by the user:
ht://Dig as the guide says (the technical lead and the sysadmin: it is in
potato and is a configuration, not a program; the library adviser gets
words anywhere on a page and no fields; the DBA dislikes the second copy);
the public pages only, not the text of the PDFs (potato's extractors are
`xpdf`, which brings X libraries to a server, or unproven); and a text the
press withholds leaves the search's excerpts at the night's dig like
everything else, not at once. On the last our recommendation was the
other way (the press's shell command digging again as it withholds); the
user's choice is recorded as theirs, and SEARCH-1 says in its first
section and its last that the index is a night behind for a withheld text
too.

### Step `96-htdig`

Potato's `htdig` is 3.1.5-2.0potato.1: upstream's security release of
25 February 2000 with the Debian security team's change of October 2001
(no `-c` for the CGI). A site in January 2000 would have run 3.1.4;
potato's package is the baseline. `htdig-doc` is installed with it and is
where every attribute below was read (`/usr/share/doc/htdig-doc/html`,
with Lynx).

The check was written first and failed with "no htdig". It is functional,
as `miles`: two pages in his `public_html` (Apache's `UserDir` is on in
potato), a private configuration and database under `/tmp`, `htdig -i`,
`htmerge`, and `htsearch -c CONF 'words=...'` run as a program.

What the package does that the step has to answer. Its maintainer script
ends by asking on standard input whether to make the endings database,
under `sh -e`, so end-of-file stops it with status 1. `apt-get` gives the
script no standard input whatever its own is: `echo n | apt-get -y
install htdig` failed exactly as `apt-get` alone did, leaving the package
unpacked and unconfigured (`iF`). `dpkg` does hand it on: `echo n | dpkg
--configure htdig` finished it. The step runs `apt-get` and, when it
fails, that; then `/usr/sbin/htdigconfig` for the database. The script
also copies a sample form to `/var/www/search.html`, which the step
removes.

What the check found out about 3.1.5, which the Java depends on and the
check now pins:

- `htsearch` takes one argument as its query when `REQUEST_METHOD` is not
  set, and prints `Content-type: text/html` and an empty line first all
  the same.
- `$%(VAR)` in a template writes a value as for an address: a space is
  `%20`, and `~` stays itself (the check's first guess, `%7E`, was
  wrong).
- With the default locale `C` a letter of Latin-1 ends its word: `café`
  was indexed as `caf`. With `locale: en_GB` it is found by its byte.
- A numeric reference up to 255 is decoded when the page is dug. One
  above 255 loses its high byte: an em dash (8212) came back as the
  control character 20, and a letter such as U+0141 would come back as
  `A`. Names outside Latin-1 are damaged in what the search shows, not
  on the pages; this is the guide's known failing of 1.0.0, now with a
  concrete face.
- `&amp;`, `&lt;` and `&gt;` are kept as written. The title is printed
  as kept; the excerpt is escaped once more by `htsearch` (`&amp;amp;`,
  `&amp;lt;`), and a typed `"` becomes `&quot;`.
- A word found only in the title gave, as its excerpt, ht://Dig's own
  sentence in `<em>` markup; `no_excerpt_show_top: true` gives the top
  of the page.
- What stands between `<!--htdig_noindex-->` and `<!--/htdig_noindex-->`
  is not indexed (the defaults of `noindex_start` and `noindex_end`).

## 11 December 2026: search, the page and the configuration

Note SEARCH-1 in the module. The reader's side of what step `96-htdig`
installed.

### Choices taken on our own recommendation

The page of the search is a page of Open Press that runs `htsearch` as a
program, not `htsearch` answering browsers as a CGI from templates in the
house style. The second is what the technical lead would have done in an
afternoon, and it is less code: four template files and a form. It was
passed over because it makes a second copy of the banner and the head to
keep in step by hand, puts a page outside `HouseStyleTest`, leaves the
escaping of titles and excerpts to `htsearch` (which prints a title as
ht://Dig kept it), and needs the site's outside address written into
ht://Dig's configuration, since the dig reads `http://localhost/` and the
reader comes by another name. Run as a program, `htsearch` prints lines
(`matches N`, `page N`, `pages N`, `match ADDRESS TITLE EXCERPT`, `end`),
each value written with `$%(...)` so that it is one word of its line;
`Finder` reads them, takes the machine's name off the address, undoes
the references and escapes everything again itself. The cost is a
process started from the web application for every search, and about two
hundred lines of Java with their tests.

The query reaches `htsearch` as one argument, never through a shell, with
everything but ASCII letters and digits written as `%XX` in ISO 8859-1;
what is beyond ISO 8859-1 becomes a space. `Finder` is given a time (20
seconds in the wiring) and a watching thread destroys the process when it
is up; `Process.destroy()` was not known to work on this JDK until the
test showed it does.

The configuration is the package's own file, `/etc/htdig/htdig.conf`,
replaced by the module's `etc/htdig.conf` at each install (the package's
kept once as `.orig`), so that the package's nightly `rundig -a` from
`cron.daily` is the dig and nothing of ours runs it. A configuration of
our own elsewhere would have left the package's job digging `localhost`
by its defaults every night into an index that `/cgi-bin/htsearch` would
then serve.

An article is one match: the pages of a single correction, of the
retraction and of the passing ask `noindex` in a `meta` element, the
period's own way and one that outside robots obey too. The first design
excluded addresses by a pattern in ht://Dig's configuration, which
matches anywhere in an address and would have hidden a journal whose
code began with the same letters.

The banner has a link, "Search", and the home page no form of its own.

When `htsearch` cannot be run, runs out of time or prints what cannot be
read, the page says "The search cannot be used at the moment." with
status 503 and the fault goes to the log as a warning; an index that has
never been dug is such a fault, so a fresh machine says this until its
first dig.

### Known and left

The machine of this reconstruction is shut down between sessions, so the
package's job at 06:25 never runs here: after publishing something in a
trial, run `/usr/bin/rundig -a` as root (step 99's check also digs).
Characters beyond ISO 8859-1 are damaged in the search's titles and
excerpts (the note's 3.6). Nothing takes a withheld text out of the index
before the night, by decision.

### Red before green

`FinderTest` 7 of 8 against a `Finder` that found nothing (the eighth,
"nothing found is an answer", passed for the wrong reason);
`SearchPagesTest` 7 of 7 against an action that answered 404, `robots.txt`
not yet written. Not seen red: the assertion that the fault is logged,
added to the page's test with the constructor's third argument just
before the implementation, and the two new tests of `HouseStyleTest`
(the marks round banner and foot, and the three pages that ask not to be
indexed). Green at the first run: `FinderTest` 8, `SearchPagesTest` 7,
`HouseStyleTest` 15 with 126 pages. Step 99's check, given the search,
failed with "the wiring has no search" before the install.

### Built, installed and tried

The whole module built with its tests through `scripts/provision.sh`, 85
test classes in 1316 s, and step 99 installed it and passed its check:
the dig of the site as it stood, the home page found for "scholarly" with
the word marked, nothing for a word that is nowhere, and 403 for
`/cgi-bin/htsearch`.

Tried from the host through Apache on the articles of the earlier trials.
"railway shares" gives the first article and the issue; "Kellaway" gives
his article, under its title "Retracted: A Third Count of the
Subscribers", and the issue, and neither of his withdrawn papers, which
no stranger is given; "retract" finds "Retracted" and "retracted" by the
endings; "withheld" gives the article with the press's sentence as its
excerpt. The abstract of the withheld article was never in this index,
because the first dig came after the withholding: the case the user
decided on, an index that still holds an abstract for the rest of a day,
has not been seen here. `/robots.txt` is served, and `/search.html`, the
package's sample, is gone.

The trial showed two things no test had. With a named anchor before a
word found, `htsearch` makes the word a link to the anchor inside the
excerpt (`<a href="http://localhost/works/1999.1/0004#retraction">`):
`Finder` escaped it, so the page showed the markup as text, with the
machine's own name in it. `add_anchors_to_excerpt: no` in the
configuration stops it. And `htsearch` cuts an excerpt from its page by
characters, so one began `...;quot; calls it schematic`: the tail of a
reference. `Finder` now drops the piece of a reference left at the
beginning or the end of an excerpt (SEARCH-1, 6.3); its test was seen to
fail first (1 of 9) and then pass, with the page's tests (7).

### Finished later the same day

The whole build with that last change was stopped in the small hours of
11 December 2026 so that the guest could be shut down, and nothing of the
search went into CVS then. Later that morning the module was
built whole again with its tests, 85 classes in 1261 s, and installed;
after `rundig -a` the search for "Whitcombe" through Apache gave both
articles with "Signed by Hannah Whitcombe" in plain words, the name
strong, no `localhost`, no escaped markup, and the second excerpt
beginning "... calls it schematic". "railway shares", "withheld" and a
word that is nowhere answered as before, and `/cgi-bin/htsearch` 403.
An excerpt cut just before a full stop begins with four dots, ht://Dig's
three and the text's own; left. Then one CVS commit of the fifteen new
files, each named to `cvs add`, and the eight changed ones; no `?` left
afterwards; the mirror has 527 history files.

## 11 December 2026: the provisioning test after ht://Dig, and the postmaster's log

`tests/provision.test.sh` had not been run since step `96-htdig` was
written, so the step's one line for a fresh machine (apt-get failing in
the maintainer script, `dpkg --configure` finishing it) was unproven. It
took three runs.

### First run: spoiled by editing the working copy

22 passed, 6 failed. Step 99 builds Open Press from `forge/work`, and the
tests of the next piece of work (citations) were being written into
`forge/work` while the test ran, at one moment in a form that did not
compile: "BUILD FAILED: openpress: did not compile". **The provisioning
test must be run on a working copy that builds, and the working copy left
alone until it reports.** The run still showed step `96-htdig` applied to
a fresh machine and its check passing.

The other five failures all follow from a first provisioning pass that
stops at step 99: provisioning leaves the guest running when it fails
("the guest is stopped again afterwards"); the serial console's login
then dates from before the JDK was put on the `PATH`, so `java` is not
found there ("the Java 2 SDK answers as 1.2.2", "JUnit passes the tests
that come with it"); Open Press is not installed; and the second pass has
step 99 still to do. The unexplained replay of 3 December 2026 also had
six failures with those last two among them, and the notes of that day
guessed at a first pass that failed at or before step 99. The pattern
fits; it is still a guess, since four of that day's six were not kept.

### Second run: PostgreSQL's messages on the serial line

With the citations work put aside in a git stash: 27 passed, 1 failed, 35
minutes, the build 1242 s. The failure:

    FAIL  PostgreSQL answers the user openpress over TCP in both databases
          guest-run: the command was damaged on the way: bytes 100 to 142
          were sent as b'6*7" | grep 42 ...' and came back as
          b'DEBUG:  Index pg_class_relname_index: Pages 697; Tuples 47: De'

Potato's `postgresql-startup` starts the postmaster with its output where
the boot script's is, which is `/dev/console`, unless `PGDEBUG` or
`PGECHO` is set in `/etc/postgresql/postmaster.init`; only then does it
redirect to `/var/log/postgres.log`. The console of this machine is the
serial line. The check ran there a few seconds after the boot, while the
boot's vacuum (step `87-vacuum`) was at work on a catalogue bloated by a
whole build, and a backend's lines about it fell into the command that
`guest-run` was typing. `guest-run` noticed, which is what its echo check
is for. Every serial command in the first minutes after a boot was
exposed to this, and the `DEBUG` and `NOTICE` lines seen in provisioning
output since the beginning came the same way.

Decided by the user, of three choices (the log to a file; leave the guest
and move the check to telnet; both): step `80-postgresql` now sets
`PGDEBUG=0`, the package's own way to a log, and restarts the postmaster
and, where they exist, Tomcat and the two workers, whose pooled
connections do not survive it. `provision/checks/postgres-log.sh` makes a
statement fail by a name of its own and looks for the name in the log;
it failed before the change ("postmaster.init sets no PGDEBUG") and
passes after. The postmaster now runs with `-d 0`, which 6.5 takes
without complaint and without more messages than before. Nothing rotates
`/var/log/postgres.log` on a machine that is off at 04:00, and every
build adds the notices of its tests' tables: look at its size now and
then.

### Third run: all of it

From the golden image with the log change in step 80, on the committed
working copy: 29 passed, 0 failed, in 36 minutes; the build of every
module 1274 s. The scratch disk was removed by the test.

## 11 December 2026: citations, the entry of an article for BibTeX

Note CITE-1 in the module (`doc/citation.txt`), the first of three.

### Where the interest groups stood, and what the user chose

Four questions were put. What to keep of a paper's references: the
founder and the librarian wanted every cited thing to be a work, for one
graph and for authority control; the technical lead wanted only links
between works held here; chosen, the recommendation between them:
references kept as the author's BibTeX entries, a citation where a
reference names a work held here. How a reference is known to mean a work
here: the librarian would have editors match them, the founder and the
architect would have the program propose and an editor confirm; chosen:
the author says so, by a field `handle` in the entry. What kinds of
citation: the founder wanted the author to state a kind (extends,
disputes), which is the distinctive thing in the pitch to funders;
chosen: one kind, cites. What a reader is given: all three of the entry
of each article, the reference list on its page, and "cited by". The
hindsight offered with the recommendations: the split of reference from
link is what every later system settled on, the handle in the entry is
what the DOI became, and typed citations were specified later and almost
never filled in by authors.

### Choices taken on our own recommendation

The key of the entry is the handle. A key made of surname and year, the
custom of the time, needs a surname, and the byline is lines of text as
the paper gives them, one of which in the installed database is "Robert
Kellaway, Oxford". For the same reason a name with a comma or an "and" in
it is put in braces of its own and BibTeX takes it whole, sorting it
under its first word; that waits for identity.

`number` is the article's number in its volume, not the issue's, so that
the standard style prints "The Stubbs Review, 1(2), 2000", which is the
citation the page gives in words. The title is in a second pair of
braces: the standard styles would print "Who bought railway shares", and
the press cannot tell which capitals are proper names. Many would call
double braces bad practice in a bibliography kept by hand; for an entry
made by a program from a title it does not understand it is the honest
form.

The entry has a `note` with the handle, because no standard style prints
a field `handle`, and no address: the wiring of the web application does
not know the site's outside name, and the handle is the identifier. A
retracted article's note begins "Retracted.".

The address ends `.bib` (`/works/PREFIX/NUMBER/article.bib`) and the
entry is sent as `text/plain`, so that Lynx and every browser show it
and ht://Dig, which already passes over that ending, does not make a
second match of each article.

The BibTeX code is a package of Open Press (`org.openpress.citation`),
not an Iterator library: nothing but a publishing system wants it.

Braces: BibTeX counts every brace of a field whether or not a backslash
stands before it, so `\{` cannot be written in an entry; the guest's
LaTeX (teTeX 1.0) has `\textbraceleft`, `\textbraceright`,
`\textbackslash`, `\textless`, `\textgreater` and `\textbar` in
`latex.ltx`, looked for before relying on them.

### Red before green, and a test class that ran out of heap

`TexTest` 6 of 7 against a class that returned its text (the seventh is
that ordinary text is left alone); `ArticleEntryTest` 7 of 7 against one
that returned nothing, after a first attempt that did not compile (a
static helper calling JUnit 2's `assert`, the same mistake as in the
tests of the editors' list). The two page tests were first added to
`PublicationPagesTest`, which with eighteen tests ended in
`OutOfMemoryError` in an old test under `-Xmx128m`: JUnit 2 keeps every
test object, and that class's fixture is the largest in the module. They
went into a class of their own, `ShowBibtexTest`, with a fixture of the
domain objects alone: red 1 of 3 (the two tests that expect 404 are
answered rightly by a class that always says 404), and the link on the
article's page red in `PublicationPagesTest` (1 of 16). Green at the
first run: 7, 7, 3 and 16. One of the seven hands an entry with braces,
an ampersand, a pound sign and an accented letter to the guest's own
`bibtex` with the style `plain` and reads the `.bbl`: BibTeX had no
warning and printed what was expected.

### Built, installed and tried

The whole module built with its tests through `scripts/provision.sh`, 88
test classes in 1234 s; step 99's check had failed before it with "the
wiring has no page of an article's entry for BibTeX" and passed after.
The messages "pq_recvbuf: unexpected EOF" that every install printed are
gone from the console: they are in `/var/log/postgres.log` now.

From the host through Apache: `/works/1999.1/0001/article.bib` gives the
first article's entry as `text/plain`; `/works/1999.1/0004/article.bib`
gives `author = {{Robert Kellaway, Oxford}}` and `note = {Retracted.
Handle 1999.1/0004}` for the retracted article whose text is withheld;
the withdrawn `1999.1/0002` and a number that is no work give 404; the
article's page links the entry after its citation.

In the guest, as `miles`, a LaTeX document citing both entries as fetched
and a third written by hand with every command `Tex` uses (the braces,
the backslash, less and greater, the bar, the accents, the pound and
section signs) went through `latex`, `bibtex` and `latex` twice more
without an error or an undefined command; BibTeX printed "The Stubbs
Review, 1(2), 2000. Retracted. Handle 1999.1/0004." The style `plain`
sorts "Robert Kellaway, Oxford" under R, as the note's last section says
it will. Not looked at: the typeset page itself, only the logs.

One CVS commit of seven new files, each named to `cvs add`, and six
changed; no `?` left; the mirror has 534 history files.

## 11 December 2026: citations, reading BibTeX (the first half of CITE-2)

Note CITE-2 in the module (`doc/citation-2.txt`), "The References of a
Paper". This entry covers its sections 3 and 4; 5 and 6 follow.

### Choices taken on our own recommendation, for the whole note

The references of a paper are the entries it cites, not every entry of
the file it came with: an author's BibTeX file is often the whole of
their reading. What is cited is known only to LaTeX, so it is taken from
the `.aux` file at typesetting (`\citation`, `\bibdata`), in the order of
first citation. The alternative, reading `\cite` out of the source
ourselves, breaks on the first macro or `\input`.

They are to be kept as a file, `typeset/N/references.bib` in the store
beside the proof and the log, and nothing in the database: the file is
what a reader is given, PostgreSQL 6.5 holds no row over 8,000 bytes
(an entry with an abstract can be longer), and a typesetting's files are
never changed already. The articles typeset before have none and are not
gone back to.

The list on the page is in a plain form of the press's own, made in Java
from the fields, and not the paper's bibliography as its style set it:
that would mean turning arbitrary LaTeX from any style file into HTML.

A withheld article's references are treated as part of its text
(WITHHOLD-1 says "everything typeset"), so they are not shown and the
file is not sent. **This one is the user's to reverse**: the list is
unlikely ever to be what a court objects to.

### The reader

`BibtexFile.read(text)` follows Patashnik's "BibTeXing": entries in
braces or parentheses, `@string` and the months, `#`, `@comment`,
`@preamble`, the first of two keys or fields kept. It is more forgiving
than BibTeX in two ways, on purpose: an `@` that is not followed by a
kind and a brace is passed over without complaint (BibTeX objects to a
mail address in the prose between entries), and after a fault it goes on
at the next line that begins with `@`. It never throws. `crossref` is not
followed.

`Tex.plain(tex)` is `Tex.of` the other way and more: every bracing of an
accent, the Scandinavian and Polish letters, ties, dashes, quotation
marks; other commands lose their names and keep what they were given
(`\emph{De Jure}`). Single quotation marks are left as typed, so that an
apostrophe stays an apostrophe.

### Red before green

`TexTest`: the five new tests failed against a `plain` that returned its
text. `BibtexFileTest`: 12 of 13 against a reader that read nothing (the
thirteenth is that reading never fails), after a first attempt that did
not compile: JUnit 2 has no `assertNull`. Green at the first run, 12 and
13. Then, green, `ArticleEntry` was rewritten to make a `BibtexEntry` and
write that; its seven tests and the page's three passed unchanged. The
whole module built with its tests, 89 classes; one CVS commit of four new
files and three changed, no `?` left; 538 history files in the mirror.

## 11 December 2026: citations, the references of a paper (the second half of CITE-2)

Sections 5 and 6 of the note. The choices for the whole note are in the
entry before this one and were kept to.

### What was built

`References` (in `org.openpress.citation`, no state): `bibdata(aux)` and
`cited(aux, texts)` read the `.aux` file, `faults(names, texts)` names each
fault by file and line, `read(text)` gives `Reference`s whose `getHtml()`
is the reference in words, escaped by `Html.escape`. The typesetter, after
a proof is made and before the log is stored, writes `references.bib` and
appends the faults to the transcript under a heading of its own; any
`IOException` there is said in the log and the typesetting stands.
`Typesettings.referencesFile(n)` and `references(n)` read it back through
`Works.getStore()`, which is new: the alternative, a new component given
the store, would have added a constructor argument to `ShowWork` in
fourteen test classes for no gain, since `Typesettings` is already there.
`ShowReferences` sends the file; `ShowWork` puts `references` into the
page, null when the text is withheld.

The files are read and written as ISO 8859-1, a byte a character, so
whatever bytes an author's file holds come back unchanged in
`references.bib`; on the page, a byte above 127 that was really UTF-8
shows as two Latin-1 letters. TeX of the period wants accents as commands
and `Tex.plain` reads those.

### What BibTeX's own errors mean for the reader

The typesetter already fails a typesetting when BibTeX exits with 2 or
more, so a file with a broken entry never gets as far as our reader. What
reaches it is what BibTeX only warns of; the test uses an abbreviation
that was never defined (`journal = nosuch`), which BibTeX sets as nothing
and our reader notes as `cites.bib, line 2: ...`.

### Red before green, and one test written late

`ReferencesTest`: 11 of 12 against methods that returned nothing (5
failures, 6 errors; the twelfth, that a paper citing nothing has no
references, rightly passes). `TypesetterTest`: 1 of 13, "no references".
Then green, but for one assertion of mine that was wrong (it expected no
references from an `.aux` without `\bibdata` while handing over the
files; the files are whatever the caller read, so the test now hands over
none). `ReferencePagesTest`, a class of its own with a small fixture: 3 of
6 against a page that always answered 404 (the three that passed are the
404s). Green at the first run, with `HouseStyleTest` (15 tests, 127
pages) and `WithholdingPagesTest` unchanged.

**The test of 5.4 in the typesetter was written after the code**, which is
the wrong order: I noticed after the whole build had started that nothing
exercised the writing of faults to the log. To show that it can fail I
took the writing out (one condition made false): 1 failure of 14; put
back: 14 of 14. That one test method is the only thing in the CVS commit
that the whole build did not run; its class was run by itself afterwards.

### Build, install, trial

The test database was recreated first. `scripts/provision.sh`: step 99's
check failed on the wiring as intended, "built in 1347 seconds", installed.

Trial through Apache from the host, with the trial account of Grace
Hopper: a two-page note, "Counting the Subscribers: A Note on the Railway
Share Lists of 1845", `1999.1/0005`, whose BibTeX file holds four entries
of its own that it cites, one it does not (`jackman1916`), an `@string`,
and the entry of `1999.1/0001` exactly as `/works/1999.1/0001/article.bib`
gave it. Typesetting 7 kept `references.bib` with five entries in the
order of first citation: the article by its handle first, the uncited
entry left out, the abbreviation written out. Hannah Whitcombe accepted it
(assertion 18), the author passed the proof, Whitcombe published it: The
Stubbs Review 1 (2000), no. 3. Before publication
`/works/1999.1/0005/references.bib` gave 404; after, 200 and byte for byte
the file kept. The page lists the five in words ("&#201;lie Hal&#233;vy,
Histoire du peuple anglais au XIXe si&#232;cle, vol. 3, Hachette, Paris,
1923."). `1999.1/0001`, typeset before, has no list and 404;
`1999.1/0004`, withheld, redirects to its page; `1999.1/0002`,
unpublished, 404. After `rundig -a` the search finds the new article.
Tomcat 3.0 adds `charset=iso-8859-1` to the file's type (WEB-4), which
here happens to be true.

One CVS commit, five new files and nine changed, no `?` left; 543 history
files in the mirror.

## 11 December 2026: citations between works held here (CITE-3)

Note `doc/citation-3.txt` in the module. The user's decisions of the
morning settled what a citation is (a reference with the field `handle`
naming a work held here; one kind) and that the cited article says who
cites it. What follows was ours to choose.

### Choices taken on our own recommendation

**What is recorded, and when.** Three ways were open. A table of
citations written at publication would have put the reading of a BibTeX
file inside `Publications.publish` and needed mending whenever the cited
work was published after the citing one. Reading every article's
`references.bib` on each view of a page costs a file a published article.
Chosen: the typesetting records the handles its references name, as a
plain record of what the file says, and a citation is a question asked of
that record, the articles and the works. It needs no knowledge of which
came first, and "only the proof that was passed counts" falls out of the
join with `op_article.typesetting_no`.

**In the typesetting's own transaction.** `Typesettings.record` calls
`Citations.record(session, n, references)` after its insert, so a
typesetting is never there without its handles. The typesetter stores the
file before it records the typesetting, which is what makes this possible.

**A withheld citing article is not listed** (CITE-3, 5.2): its references
are part of its text. **A withheld cited article keeps its list** (5.3).
**A retracted citing article is listed and marked.** These three are the
user's to reverse.

**The link in the reference list** is given only for a published article,
so that a reference tells a reader nothing of a paper that is held and not
yet published.

**No going back over old typesettings.** `1999.1/0005`, published in the
trial of CITE-2 a few hours earlier, names `1999.1/0001` in its
`references.bib` but was typeset before the table existed: it is not under
"Cited by" on that article, though its own reference list does link the
article (that needs only the file). A command to record the handles of an
old typesetting would be a dozen lines; it was left out as nothing but
this trial needs it. Said to the user.

**Not built, and worth having**: telling the author at the proof that a
handle of the press's own prefix names no work. A mistyped handle loses the
citation silently.

### Red before green

`ReferencesTest`: 1 of 12 (the handle out of TeX and trimmed).
`CitationPagesTest`, ten tests with two papers and two editors who decide
each other's: at first nine *errors*, not failures, because the scratch
database did not drop the new table between tests ("Relation
'op_cited_handle' already exists"); with that mended, 7 failures of 10
against classes that recorded and found nothing. The three that passed
assert that nothing is shown where nothing should be, and that the table
refuses update and delete, which the rules of change 18 already did. Green
at the first run: 12, 10, and `ReferencePagesTest` 6. `HouseStyleTest` has
two more pages (129) and a sixteenth test that the two are the pages
meant; its test of ht://Dig's marks now expects a third pair on a page
with "Cited by".

`ShowWork` takes `citations` after `withholdings`: fifteen test classes
changed by script.

### Build, install, trial

The test database was recreated. `scripts/provision.sh`: step 99's check
failed on the missing table as intended; "built in 1386 seconds";
installed, change 18 applied by the migrator, both wirings replaced.

Trial through Apache: Robert Kellaway submitted "Scrip and Signature: A
Reply on the Share Lists of 1845", `1999.1/0006`, whose BibTeX file holds
the entries of `1999.1/0005` and `1999.1/0001` as the press gives them and
one book. Typesetting 8 recorded two rows of `op_cited_handle` (place 1,
`1999.1/0005`; place 2, `1999.1/0001`; the book has no handle). Before
publication neither article showed "Cited by". Hannah Whitcombe accepted
it (assertion 20), he passed the proof, she published it: The Stubbs
Review 1 (2000), no. 4. Then both `1999.1/0001` and `1999.1/0005` list it
under "Cited by", and its own reference list links both. After `rundig -a`
a search for "scrip signature" finds `1999.1/0006` and the issue, and
neither of the articles it cites.

One CVS commit, seven new files and twenty-four changed, no `?` left; 550
history files in the mirror.

## 11 December 2026: person identity, the decisions before any note

Nothing was built. The user set the direction and took three decisions.

**The direction.** Identity is "a kind of handle system for authors",
meant to make citation graphs and network analysis possible: pages for
people, with or without an account, listing their works; later, who works
with whom and who cites whom. Claims may be lodged at submission, but the
system is concerned above all with published works. That turns the model
round: a person is a record the press keeps, as in an authority file, and
not something a registration brings into being. Three things are
distinguished: the attribution (a name as written at a place in a byline),
the person, and the identification of the one with the other, of which a
claim is the kind a person makes of themselves. Because it concerns
published bylines, an identification gives sight of nothing private; it is
checked for the sake of the record.

**Decision 1: where persons are identified.** Only in the bylines of
articles held here, for 1.0.0. The alternative, identifying the authors of
references too, is what "who cites whom" will eventually need, since
almost nothing a history paper cites is held here; it is the same pattern
as the field `handle` of a reference and can follow.

**Decision 2: who makes a person who has no account.** The editor, when
publishing or afterwards, on what the submitter proposed. As put to the
user: the press from the shell (the technical lead and the DBA for it:
least code, one deliberate act a human; against it that the administrator
uses no shell and the graph fills as fast as one person types); the editor
at publication (the managing editor and the library adviser for it: a
production editor settles authors' names at that moment anyway, and a
heading is established by someone with the piece in hand); the submitter
for co-authors (the founder and the preprint-minded for it; against it
that nobody checks and a page about a third party is made on one person's
word); a person for every byline name, made by the program (the founder
for it; nearly everyone else against: two spellings become two people and
sameness becomes the daily work). Our recommendation, taken: the editor
establishes, the submitter proposes, an unidentified name blocks nothing.
It also answers part of the administrator question: the editor is the
checker. Not verified: that the Data Protection Act 1998 came into force
in March 2000, which bears on a public page about a living person.

**Decision 3: the identifier.** A handle under a second prefix, for people
only. As put to the user: a handle under the press's own prefix with a
distinct local name (our recommendation: it costs a string format and a
route); a plain number and an address (the technical lead and the
sysadmin: nothing to register or resolve); a second prefix (the architect:
people are a different kind of thing and deserve a naming authority of
their own, perhaps shared between presses one day). **The user chose the
architect's**, against our recommendation; hindsight is on her side about
governance, since person identifiers did end up run separately from work
identifiers. Whatever grows from it later, 1.0.0 builds the prefix and
nothing of a scheme between presses.

Still open: what is done when two records turn out to be one person. With
tables that are never changed it is a further statement and not a merge;
it can follow the first note without changing its tables.

## 11 December 2026: persons and the authors of published articles (IDENT-1)

The user agreed the model and three points before the note was written: an
identification is not an assertion; only a person identified in a
published article has a public page; an account-holder is told by letter
in this note, and the objection belongs to the next.

### Choices taken on our own recommendation

A handle is kept in a table of its own, `op_person_handle`, and given at
the first identification, not when a person is made: every account has a
person, and numbering them all would hand a public name to reviewers and
editors who have published nothing. The alternative, a column on
`op_person`, would have changed a table that is otherwise only added to.

An identification is a plain table, `op_identification`, with who made it
and when, and the latest for a place stands. "Nobody" is a row with no
person, which is how one is taken back without changing anything. Refused:
the same person twice in one byline; saying again what already stands; a
handle the press never gave; a name over 200 characters.

The package is `org.openpress.identity`, beside `citation`, and not
`journal`: a person and their handle do not belong to a journal. That cost
three methods their privacy (`Reviews.mayAsk`, `Publications.ofWork` and
`Submissions.ofWork`, the forms that take a session), which are now
public.

The page of identifying has one form an author, each with its own radio
buttons and fields, because a form of the whole byline would have to be
refused whole for one wrong handle. What was typed goes back only into the
form it came from.

The person's page is not kept out of the search's index: a reader who
searches a name finds the person as well as the articles. Nobody was asked
about this; it is the user's to reverse.

### Red before green

`IdentitiesTest`: Run 9, Failures 6, Errors 2 against classes that did
nothing; the ninth, that nobody but an editor of the work identifies,
rightly passed. Green at the first run. `IdentityPagesTest`: Run 8,
Failures 3, Errors 5 against pages that answered 404 to everything; green
at the first run. The letter: one error of 46 in `LettersTest` with its
template moved aside, then 46. `HouseStyleTest` has five more pages (134)
and a seventeenth test; its Lynx check failed once, properly: a label
held the submitter's name, which the test's fixture writes with `<` and
`&`, and the check looks for a label's words as they are in the source.
The name now follows the label.

### The first whole build failed, and why

`DecisionPagesTest`, which has nothing to do with identity, ran out of
memory under `-Xmx128m`. The cause was in the tests and old:
`Scratch.database()` made a new `Database`, and so read every statement
file again, each time it was called, and a page test calls it once for
each thing its `setUp` makes, about fifteen times. JUnit 2 keeps every
test object until its class is done. Two more statement files and two more
callers were enough for a class of seventeen. `Scratch` now makes the
database once a test. Measured afterwards: `DecisionPagesTest` (17 tests)
and `ReturnReviewPagesTest` (18) both pass under `-Xmx32m`.

This is very probably the true reason for two things recorded earlier as
limits: the 128 MB heap of BUILD 3.3 (6 December) and "`PublicationPagesTest`
is full at 16 tests" (11 December). Neither was measured again, and both
notes stand until they are.

### Build, install, trial

Test database recreated before each run. Second `scripts/provision.sh`:
"built in 1607 seconds" (94 test classes), installed, change 19 applied,
the wirings replaced.

Trial through Apache as Hannah Whitcombe. A stranger gets 404 at the
authors' page, and `/people/1999.2/0001` was 404 before anything was said.
She identified the one author of `1999.1/0001` as its submitter (Miles
McCarthy, `1999.2/0001`), of `1999.1/0005` (Grace Hopper, `1999.2/0002`)
and of `1999.1/0006` (Robert Kellaway, `1999.2/0003`). For the retracted
and withheld `1999.1/0004` the handle `1999.2/0009` was refused ("No
person here has that handle.") and `1999.2/0003` taken; saying again who
wrote `0006` was refused ("This author is identified with that person
already."). Kellaway's page lists both his articles, the retracted one
marked; `/people/1999.2/0004` is 404. Each byline links its person. Four
letters were sent, one an identification, so Kellaway got two (read in
`/var/mail/kept`; lines within 72, each link on a line of its own). After `rundig -a` a search for
"Kellaway" finds his page beside his articles.

One CVS commit, fourteen new files in three new directories, no `?` left;
564 history files in the mirror.

## 11 December 2026: identity, the decisions for the second note (IDENT-2)

Four questions were put to the user by interest group and our
recommendation was taken in each.

**Where the submitter proposes.** On the submission form (the founder and
the preprint-minded: the graph fills from the first day; against it the
DBA, since a proposal is about a place in one revision's byline and
bylines change, the charity's secretary, since statements about third
parties would be held for papers never published, and the technical lead,
since it touches the most fragile form there is); on the page of passing
for press (the managing editor: names are settled at proof; against it
that the page is a signing and a proposal is not part of what is signed);
**a page of its own from acceptance and after publication** (taken).
Hindsight: what a submitter says of themselves proved reliable and what
they type of their co-authors did not.

**What an account-holder may claim.** Any name of any published article;
**only a name that stands with nobody** (taken: one path a case, and a
standing identification is contested by objection); by invitation only,
through a link sent to an address (the sysadmin, the architect and the
secretary: the only real evidence; a slice of its own, left for later).

**A record an editor made.** Left to the third note, with the old handle
leading nowhere meanwhile; or **a statement of sameness brought forward
for this one case**, an account-holder's person and one record without an
account (taken, for the architect's and the library adviser's reason: a
handle that stops leading anywhere is the one thing a handle must not do).

**What an objection does.** Takes effect at once and finally (the
secretary: the person is the authority on who they are not; against it the
managing editor: an author could drop a retracted article from their
page); nothing until an editor answers (the editor, the DBA and the
technical lead; against it that a false statement stays public meanwhile);
**suspended at once, the editor's answer final** (taken).

Consequences drawn in the note without asking, each the user's to
reverse: one claim waits on a name at a time, and a declined claimant does
not claim that name again; a proposal is of a revision and is not carried
to a final copy sent after it; an editor declines a claim by choosing
"nobody" or by identifying somebody else; an objection may carry words but
need not; whoever answers a claim of a record is an editor of any work the
record stands identified in.

## 11 December 2026: proposals and claims (IDENT-2, sections 3 and 4)

The note is built in three stages, each a change of its own: this one
(change 20), objections, and the claim of a record.

`Identities` stays the one component the pages are given, so that no
constructor in the wiring changed; the work is in `Proposals` and
`Claims`, classes of the package with static methods that take the
caller's transaction. The fixture of `IdentitiesTest` became
`IdentityCase`, which the new test classes extend.

Red before green: `ProposalsTest` 7 of 7 and `ClaimsTest` 7 of 7 against
methods that did nothing; `IdentityPagesTest` 8 of 14 (six new, and two
old ones changed because the submitter now has a page at the address that
used to refuse them); `LettersTest` three errors with the two new
templates moved aside. Not seen red: the line added to the letter of
publication, and the house style test's four new pages (138). Green:
7, 7, 14, 49, 17. Two faults met on the way: `Works.lock` gives a work
without its revisions, so the latest revision's number is now read with
the submission (`submission.ofWork` selects it); nothing else.

`scripts/provision.sh`: "built in 1873 seconds", installed, change 20
applied; then the step's check failed with "guest-run: su did not give a
root shell", the helper and not the installation: run again by itself the
check passed. Not looked into further.

Trial through Apache. Robert Kellaway proposed himself for `1999.1/0006`,
and the editors' form came up set to it. Hannah Whitcombe set the author
of `1999.1/0005` aside; the article then led to the claim; Grace Hopper
claimed the name (a stranger is sent to sign in; Kellaway was told that
somebody had claimed it); both other editors got the letter; Whitcombe
confirmed by choosing the claimant, the byline links Hopper again and she
got the answer with the address of her page.

## 11 December 2026: objections (IDENT-2, section 5)

The second stage, change 21. An objection is a row against the
identification it objects to, and its answer a row against the objection;
"not shown" is worked out when read (an objection without an answer), in
`identification.articles` for the person's page and in
`Attribution.isShown()` for the byline. To set aside is to make the next
identification, which an editor does on the form they already have; to
uphold is `Identities.uphold`, a choice the form offers only while an
objection waits. PostgreSQL 6.5 took a `not exists` inside a `not exists`
under `select distinct` without complaint.

One change to the note while building: the person is led to the objection
from the letter and from the page where names are claimed, not from the
person's own page, which does not know who reads it.

Red before green: `ObjectionsTest` 7 of 8 against methods that did nothing
(the eighth asserts that the tables refuse update and delete, which the
rules of the change already did); `IdentityPagesTest` 3 of 17;
`LettersTest` 4 of 52 (two new letters, and the letter of identification
without its new address). Not seen red: the house style test's five new
pages (143). Green at the first run in each.

`scripts/provision.sh`: "built in 2124 seconds", installed, change 21
applied, the check passed. The test database had been recreated; the
build is slower than the morning's 1607 seconds with fourteen more tests
of pages and three more test classes.

Trial through Apache. Robert Kellaway objected to being the author of the
retracted `1999.1/0004`, with words; at once its byline was no link and
his page listed one article, not two. Hannah Whitcombe was refused an
upholding without a reason, then upheld it with one; the link and the
listing came back, his letter carried her reason folded to 72, and the
address of objection now shows him that. Miles McCarthy objected to
`1999.1/0001` without words; his page was 404 meanwhile; Whitcombe set it
aside; he claimed the name and she confirmed it, so the trial leaves him
identified as before.

## 11 December 2026: the claim of a record (IDENT-2, section 6)

The third stage, change 22, which finishes the second note. A record the
editors made of a person without an account is claimed by an
account-holder at `/people/PREFIX/NUMBER/claim`; an editor of any work in
which the record stands identified answers at the same address. To
confirm is to write one row of `op_same_person`, record and person, and
nothing else: no identification is rewritten and no handle withdrawn.
What makes the two one is that every look-up of a person now goes through
`Records.canonical`, which follows that row and names the person by the
earliest handle that leads to them. The alternative, rewriting the
record's identifications to the person, was passed over because nothing
in those tables is ever changed and the statement can be read back as
what it was: an editor's word on a day.

Settled while building, without asking, and written into the note. An
editor does not answer their own claim. A record with no published
article to its name has no page and is not claimed. A claim is refused
when claimant and record are two names of one article, and the check is
made again at confirmation, since an identification may have been made
between. The resolution is one step deep, which is all this note's case
needs: a record without an account is stated to be a person with one, and
such a person is never itself a record somebody claims. Not guarded: two
editors answering one claim in the same moment; the second meets the
unique index and is shown the 500 page.

Red before green: `RecordsTest` 6 of 7 against methods that did nothing
(the seventh, that the tables refuse update and delete, passes on the
rules alone); `IdentityPagesTest` 3 of 20; `LettersTest` 3 of 55 with
the two templates absent. Not seen red: the house style test's four new
pages (147). The five other classes of the package stayed green through
the change to how a person is looked up.

`scripts/provision.sh`: "built in 2403 seconds", installed, change 22
applied, the check passed. A whole build is now 98 test classes.

Trial through Apache. Hannah Whitcombe identified the author of
`1999.1/0005` anew as a new person, "G. M. Hopper", who was given
`1999.2/0004`; Grace Hopper's own page, with no article left to it, was
404 meanwhile, as IDENT-1 has it. The new record's page said where to
claim it; a stranger was sent to sign in; Robert Kellaway was told at his
own record's address that it belongs to somebody with an account. Hopper
claimed; Kellaway was then told that somebody had; both editors of the
work had the letter. Whitcombe was refused an answer that said neither,
then confirmed: `/people/1999.2/0004` now redirects to
`/people/1999.2/0002`, which is headed Grace Hopper, says that the handle
`1999.2/0004` leads there too and lists the article, whose byline links
`1999.2/0002`. Hopper's letter gives that address. After `rundig -a` a
search for "Hopper" finds her page under the earlier handle only.

A shell note for the host: a removal written with a variable for the
directory (`rm -f $D/*.jar`) is refused by the tool that runs commands;
name the files in full.

## 12 December 2026: identity, the decisions for the third note (IDENT-3)

Four questions were put to the user by interest group and our
recommendation was taken in each. The note is written
(`openpress/doc/identity-3.txt`) and nothing of it is built.

**Who may state that two records are one person.** Any editor of a work
either stands in (the managing editor and the founder; against it the DBA
and the charity's secretary, since an editor of one journal would be
speaking of a person in another's articles); **an editor who edits a work
of each, otherwise the press from the shell** (taken: the DBA's and the
architect's rule that nobody joins what they do not edit, with no waiting
state); the press only (the technical lead, the sysadmin and the library
adviser; against it that every duplicate becomes a letter to two
part-timers). Hindsight: wrong joins come from curators with wide reach
and thin evidence.

**Two accounts that are one human being.** Not joined in 1.0.0; **the
holder proves it by signing in with both, both accounts stay, and
sameness reaches the pages of people only** (taken); or the second
account closed on confirmation (the architect and the DBA, to keep "a
person has at most one account"; against it that a closed account may be
a submitter's or an editor's, so every rule of who may act would have to
follow sameness). Accepted knowingly: the rules that keep a submitter
from editing or reviewing their own paper do not see through the join,
which is no worse than two accounts nobody knows to be one.

**Whether a statement can be taken back.** Never through the program, as
the second note had it (the library adviser: a handle that redirected has
been cited as such); **by a later statement of difference, the latest
standing** (taken, and applied to the second note's joins too).
Hindsight: every registry that joined records had to learn to part them.

**Whose name heads the joined page.** The earliest record's alone; the
joiner's choice; **one heading with the other names beneath** (taken: the
library's heading and "see" references).

Settled without asking, and written into the note. Sameness is a relation
between two records followed from record to record, not a pointer from a
record to a person, so three records can be one person and parting one
statement leaves the others standing. An identification is kept against
the record that was named, not against the person it was then, so that
parting gives each record back what was said of it. The second note's
table `op_same_person` is carried into the new one by the change and
removed. The press names records by handle only, so it cannot part a
record from a claimant who has no handle of their own; the editors can.
Two authors of one article are never joined.

## 12 December 2026: records that are one person, and that are not (IDENT-3)

The third note, change 23, built in three steps.

**The storage, moved under green tests.** Sameness was a row of
`op_same_person` pointing a record at a person. It is now a statement
between two records in `op_sameness`, with its ground, and a statement of
difference in `op_difference` names the statement it takes back. The
change carries the old table's rows across (`insert ... select
nextval(...)`, ground `claim`) and drops it, both inside the change's
transaction, which 6.5 allows. `Records.members` follows the standing
statements breadth-first from a record, in Java, because 6.5 has no query
that follows a chain; it takes a statement number to leave out, which is
how the two parts a statement holds together are found before it is taken
back. `Records.canonical` heads the person by the record with an account
whose handle is earliest, failing that by the earliest handle. An
identification is now stored against the record that was named
(`Identities.identify`), and everything that asked "is this attribution
that person" asks `isOf`, which looks among the records. This step was a
refactoring, not test-first: the six classes of identity (58 tests) were
green before and after, and no test was written for it. The carrying of
rows is exercised by the tests only on an empty table; it was proved on
the installed database's one row at installation.

**The domain, test-first.** `SamenessTest` (8 tests) against methods that
did nothing: 6 failures and 2 errors, all eight red; two assertions of
`RecordsTest` changed by the decision on two accounts were red with them.
Green at the first run of the code. `Identities` gained `sameness`,
`mayJoin`, `joinObjection`, `join`, `mayPart`, `part`, `maySeeSameness`
and, for the shell, `join(handle, handle)` and `part(handle, handle)`.
`Command` discards what a method returns and reports an
`IllegalArgumentException` by its words, so the press's refusals are
written for the shell and begin with a small letter.

**The pages and letters, test-first.** `SamePersonPagesTest` (3 tests, a
class of its own on `IdentityCase`'s fixture) 3 of 3 red against a page
that answered 404; `LettersTest` red in 3 of 58. Not seen red: the house
style test's four new pages (151). Four older assertions of
`IdentityPagesTest` went red on the way: two because a line of the
editors' page was needlessly rewritten, which was put back; two because
the page of a record with an account now says where the holder of another
account claims it, which the decision requires, and those two assertions
were changed.

Settled without asking. An editor is offered the field for another handle
only when the record has no account among its records. The page of
statements gives each statement its own button, and a statement of the
press has none. The letter that says two records are parted gives the
reader their own page and not the page of statements (the note's 8.3 was
amended to say so). Nobody is written to when an editor joins or parts
two records without accounts: there is nobody to write to.

`scripts/provision.sh`: "built in 2601 seconds", installed, change 23
applied, the check passed first time. In the installed database
`op_sameness` holds the second note's statement (record 6, person 2,
ground `claim`, claim 1, made by 4, its time kept) and `op_same_person`
is gone; `/people/1999.2/0004` still leads to `/people/1999.2/0002`,
which now also says "Also recorded as G. M. Hopper."

Trial through Apache. Hannah Whitcombe identified the author of
`1999.1/0006` anew as "R. J. Kellaway" (`1999.2/0005`) and of
`1999.1/0004` as "Robert Kellaway of Oxford" (`1999.2/0006`); Kellaway's
own page, with nothing left to it, was 404. The editors' page of authors
linked the page of statements; a stranger was sent to sign in, Grace
Hopper got 404, both editors got the page. Whitcombe was refused an empty
handle, an unknown one, Kellaway's own ("the record of somebody who has
an account"), and the record itself; then joined the two: the later
handle redirected, the page had both names and both articles. Miles
McCarthy, the other editor, took it back, and Whitcombe's second attempt
at the same button was refused. The press, from the shell as `tomcat`,
was refused an unknown handle and the parting of two records nothing
joins, then joined each of the two records to Kellaway's: his page is
back under `1999.2/0003` with both other names, both other handles lead
to it, and he had a letter for each. Signed in, he is shown both
statements "by the press" and no button.

**A mistake in the trial.** A sixth line of that shell script, `identities
join 1999.2/0003 1999.2/0002`, was put in expecting a refusal. Nothing in
the note refuses the press two records that both have accounts, so for
about a minute the installed database held Robert Kellaway and Grace
Hopper to be one person: one page, headed by Hopper, with five names. It
was taken back with `identities part 1999.2/0002 1999.2/0003` (statement
5 and its difference stay in the tables; four letters about it are in
`/var/mail/kept`), which is also how the press's parting came to be
tried. It shows what that command can do with one mistyped handle, and it
is put to the user as an open question whether the press should be
refused two records with accounts.

Two accounts. "Grace M. Hopper" registered at `G.M.Hopper@example.org`
(password `the first compiler`) and confirmed. Hopper's page says where
the holder of another account says so; Hopper herself is told the record
is hers already; the second account claimed; Hopper had the letter;
Whitcombe is shown no form to answer; Hopper was refused an answer that
said neither, then confirmed. The page has "Also recorded as G. M.
Hopper." and "Also recorded as Grace M. Hopper."; the second account is
offered the button to take that statement back, Whitcombe only the
button of the claim she confirmed, and Kellaway gets 404. After `rundig -a` a search
for "Kellaway" finds `/people/1999.2/0003` and for "Hopper"
`/people/1999.2/0002`, each once.

**A fault the trial found.** The letter to the second account said "The
editors have confirmed it." The job now carries `by` (`holder` or
`editors`) and the template has words for each; red in `LettersTest` (2
of 61) and `SamenessTest` (1 of 8) first. Because the working copy had
changed, the whole build was run again before the commit
(`scripts/forge-install`: "built in 2662 seconds", installed). A whole
build is now 100 test classes.

**Decided the same day, on the question the mistake raised.** Whether the
press should be refused, from the shell, two records that both have
accounts. To refuse it unless a third argument says so in words (our
recommendation: the proof by signing in with both is otherwise bypassed
by one mistyped handle); or **to leave the command as it is** (taken, the
user's): a command for a privileged user at the shell may be a chainsaw,
which is how such tools were made at the time, and the guidance is not to
use it wrongly. The note has it as 6.4. It holds for the press's other
shell commands too: they are not to be given guards of this kind.

## 12 December 2026: the open questions closed

The guide's seven open questions were put to the user again, with SGML
submission as an eighth, and all were answered. The positions are the
user's own account of the interest groups; the role called "the managing
editor" in earlier entries is **the editor-in-chief** from here on.

**Is there an administrator (question 2).** There is one in the
publishing sense: the editor-in-chief of the press. Whether a journal is
admitted is hers to decide, and she and the founder expect that in time
she will receive and manage requests to found journals on the platform or
to migrate existing ones, through pages, with assistant editors. **No
such pages are in 1.0.0.** Nobody, the founder included, expects the
platform to grow fast in its first eighteen to thirty-six months. The
sysadmin is not delighted to go on receiving mail asking him to found a
journal from the shell; the technical lead, the architect and the DBA
agree that they do not yet know enough about the security model or about
scale to open these acts to anything a technical user does not supervise
directly and by hand. This sits with the decision recorded above that
the press's shell commands are sharp tools. Not answered by it, and left
for the release that brings administration: the charity secretary's wish
for a record, in somebody's name, of the demand behind a withholding.

**Replies to mail (question 3).** Out of 1.0.0, with any mailbox of the
press inside the program; the same later release. Mail stays outgoing
only.

**PostScript (question 4).** Not in 1.0.0. The founder would offer it;
the technical lead and the others want to understand the load on the work
queue, and how it scales, before doubling the typesetting.

**The handle prefixes (question 5).** `1999.1` for works and `1999.2` for
people, as in use.

**The copyright line (question 6).** "Copyright (C) 2000 Open Press". The
user wrote it without a year and, asked, kept the year, which is the form
the licence's own notice gives and the Iterator libraries use. The 192
files of the `openpress` module that said "The Open Press Project" were
changed in one sweep and the whole build run before the commit.

**Identity and citations (question 7)** were closed by being built.

**SGML (the eighth).** Cut from 1.0.0. The DTD is not in potato, it was
never established that anybody wrote ISO 12083 for journal articles, and
it would have been a second path through typesetting. A later release may
take a markup format for articles; the user names JATS, which is hindsight
and belongs to no release in the guide's table.

**The next release (decided the same day, the user's).** Release 1.1 is
the full text of articles in HTML, as soon after 1.0.0 as it can follow,
and before PostScript. Because lines are slow and there is nothing to
serve copies from nearer the reader, the pages are made once and kept as
static files, and an article's figures are a gallery of their own linked
from the page of its text. Nothing of it is designed or built. Potato's
archive has `latex2html` 99.1-pre2 and `tex4ht` 19990804; neither is
installed.

The guide's sections 3 (scope), 6 (the `nsgmls` row: installed, for the
pages only), 8, 14 and 16 are changed to match. Every item of the scope
list is now built. Not built, though the guide's section 9 names them:
the nightly database dump, link checking and image conversion.

## 12 December 2026: what stands before the release

Asked whether 1.0.0 was ready to ship, we answered that the scope is
built and the release is not made, and gave three ways to make it. The
user took the middle one and enlarged it; the list is in the guide's
section 13 ("Before 1.0.0 is released"). In short: the sysadmin's backup;
the sysadmin's and the DBA's housekeeping of spent tokens and logs; the
designer's error pages; HTTPS with a certificate of our own; operator's
notes, a run book for the data centre and some answer on watching and
reporting; then the rebuild from the base image, and only then the tags.
Open Press and the Iterator libraries are to be versioned separately.
`iterator-test` was never needed. The forge web site and the refactoring
pass are Iterator's own wishes and hold nothing up.

HTTPS came off that list within the hour. The user had proposed a
certificate of our own, expecting a browser of today to complain and go
on. Looked up before anything was installed: potato's non-US archive (on
`archive.debian.org`, not in the guest's `sources.list`) has `openssl`
and `libssl09` 0.9.4-5, `libapache-mod-ssl` 2.4.10-1.3.9 and `lynx-ssl`
2.8.3.1; the host's OpenSSL 3.5.5 lists, for SSL 3 and TLS 1.0, only AES
and Camellia suites and the two with no encryption at all, and no RC4,
DES or triple-DES, while 0.9.4 predates AES. The two share no cipher, so
the browser would fail before it saw a certificate. Offered: period SSL
in the guest proved by the guest's own clients, a modern front on the
host, both, or leaving it out. **Left out** (the user's); the guide's
departure says why. Nothing was installed and no port was forwarded.

## 12 December 2026: the night's copy (BACKUP-1)

The first item of the list before release. Tried by hand in the guest
before anything was written: 6.5's `pg_dump` of the installed database
(46 tables, 68 rules, 21 sequences, 147 KB) restores into an empty
database in about a second with no error, and a dump of the restored
database differs from the first only in the spacing of three serial
columns' defaults (`nextval('"x"')` comes back as `nextval ( '"x"' )`).
`pg_dump` ends with status 1 when it cannot connect; `psql -f` ends with 0
whatever the database said, so its output has to be read for `ERROR`.
Potato's base has `comm`, `logger`, `gzip`, `md5sum` and GNU `find` with
`-printf`; it has no `rsync`, no `cpio` installed and no `sha1sum`.

The design is the guide's own sentence about `db2`, "a standby restored
nightly from `pg_dump`": the dump is restored every night into a second
database and compared, and only a dump that restored is kept. Settled
without asking, and written into the note. The dump is taken before the
store is copied (a file is stored before the row that names it is
committed). The copy of the store is added to and never written over; a
file there with another length is reported and left, because the program
cannot tell a damaged copy from a store that changed a file, and the
second must never happen. Fourteen nights of dumps. The program is a
shell script in the module (`etc/backup`), its settings a file read as
shell (`etc/backup.settings`, installed once as `/etc/openpress/backup`),
run by cron as root at 02:17. Passed over: `logrotate`-style dated tar
files of the whole store each night (the store only grows, so every night
would copy all of it again); checking each file against the SHA-1 the
database keeps (no `sha1sum`; a Java program could, later); carrying the
copies to another machine, which here would be play-acting on one disk.

Test-first, as a JUnit class that runs the script (`BackupTest`, 5 tests,
on the scratch database with a standby `openpress_test_standby` and a
directory of its own): red 5 of 5 with no script (status 127), green at
the first run of it. The tests write to the system log under the tag
`openpress-backup-test`, so `/var/log/openpress.log` has their lines,
the failures among them, after every build.

`scripts/provision.sh`: "built in 2743 seconds" (101 test classes),
installed, the check passed, which now runs the backup itself and
compares a count in the standby. On the installed machine the first run
kept a dump of 29 KB compressed, restored it into `openpress_standby`
and copied all 40 files of the store; `/var/backups/openpress` and what
is in it are root's alone.

## 12 December 2026: what is not kept for ever (HOUSE-1)

The second item of the list before release: the system administrator
and the DBA want the spent tokens and PostgreSQL's log dealt with, "and
the same eye over everything else that grows without limit". What was
found growing on the installed machine, read before anything was
written: `job` kept every done row (154 of the queue `mail`, 8 of
`typeset`), and a letter's job has the token of its link in its body;
`op_sign_in_attempt` (86 rows), `op_registration` and
`op_password_reset` were never swept; `/var/log/postgres.log` was 28 MB
after ten days and nothing rotates it; `/var/log/tomcat/tomcat.log`,
`/var/log/apache/mod_jserv.log` and `/var/mail/kept` likewise; and
`/var/log/openpress` gains three files a day for ever. Already seen to:
sessions (cron's sweep at night), the system log with
`/var/log/openpress.log` (`syslogd-listfiles --weekly` names it, so
`/etc/cron.weekly/sysklogd` turns it over), Apache's access and error
logs (`/etc/cron.daily/apache`), uploads and the typesetting directories
(both empty: their programs clear up).

Settled without asking, as engineering, and written into the note
`openpress/doc/housekeeping.txt` so that there is one list: done jobs go
thirty days after they were finished, which is as long as the
longest-lived link a letter carries (a request for a review); a failed
job is never removed by the program, because it is the evidence of a
fault and somebody has to look at it; registrations never confirmed,
attempts to sign in and askings for a new password go thirty days after
they ran out or happened, each judged by that time and not by when it
was made, so that nothing still usable can go; a confirmed registration
stays; a request for a review stays, token digest and all, being part
of the record of who was asked. Daily logs of the programs go after
sixty days. The days are arguments in the wiring and the cron file. The
machine's four unowned logs are turned over weekly, four old ones kept,
by a script of our own that copies and empties in place, because the
programs hold their logs open for appending and `savelog` moves.
`logrotate` 3.2 is in potato; it was not installed to find out whether
it can do the same.

Where each thing lives followed who owns the table: the sweep of done
jobs is `DoneJobs` in `iterator-queue` (QUEUE-1, new section 8), as the
sweep of sessions is in `iterator-web`; the rest is `Housekeeping` in
`org.openpress.account`; the daily logs are a shell script,
`etc/old-logs`, tested from JUnit as the backup is; the machine's logs
are provisioning step `98-logs` with a check that tries the script on a
file of its own.

Test-first: `DoneJobsTest` red 2 of 2 against a class that did nothing,
then green; `HousekeepingTest` red 3 of 4 (the fourth, that nothing
still usable is removed, cannot fail against a class that removes
nothing, and was seen to pass only), then green; `OldLogsTest` red 2 of
2 with no script, then green; the check of step `98-logs` failed in the
guest before the step was applied. The parts in `install`, the cron
file and the probes in step 99's check were not seen red.

`scripts/provision.sh`: step `98-logs` applied, "built in 2943 seconds"
(104 test classes), installed, step 99's check passed, which now runs
the two new sweeps and the removing of old logs as `tomcat`. Nothing on
the installed machine was old enough to go: `job` still has its 166
done rows.

PostgreSQL's log on this machine is still its 30 MB: cron's weekly
turn is at 06:47 on Sundays and this machine is off at night. To turn
the four over by hand, as root: `/etc/cron.weekly/local-logs`.

## 12 December 2026: how the machine is watched (decided)

Put to the user as four options that do not exclude one another: a
morning report of our own by cron; `logcheck` 1.1.1 from potato; `mon`
0.38 from potato with a `/status` address of ours for it to ask; graphs
(`mrtg` 2.8.9, `cricket` 0.70 and `snmpd` 4.1.1 are all in potato).
The user's answer: **the morning report and `logcheck` for 1.0.0, `mon`
later**. Graphs were not chosen. Nothing of this was installed to look
it up. What exists before either is built: each program's daily log,
warnings and errors in `/var/log/openpress.log` by way of syslog, cron
mailing root whatever a job prints, and the line the night's copy
leaves; nothing notices a daemon that has died, and nothing runs
`Works.disagreements()`.

## 12 December 2026: the pages nobody designed (WEB-5; STYLE-1, 8)

The third item of the list before release: the designer will not have
the error pages go out bare. Looked at first: `Response.notFound()` is
returned in 46 places of 28 pages of Open Press, mostly for what a reader
may not see, and the tests compare with its text; the dispatcher makes a
404, 405, 400, 413 and 500 of its own, and `Response.redirect` a few
words. With the guest's Tomcat stopped for a minute, Apache answered 500
(527 bytes of its own words, with "webmaster@openpress") to every
address that is not a file, 404 for `/icons/no-such.gif` and
`/~nobody/`, and 403 for `/cgi-bin/htsearch` and `/doc/no-such`.

Settled without asking, as engineering. The library does not learn
templates and the pages do not each learn to make a 404: the library
marks what it made as a notice and hands it to a `NoticePage` the
application gives the dispatcher, so that all 46 places are dressed
without being touched and their tests stand. Passed over: a template
directory known to `iterator-web` (it would then depend on
`iterator-template` for one page); changing every action to render a
template of its own (46 edits, and the dispatcher's own pages would
still be bare). The titles are the library's ("Not Found", "Something
Went Wrong", "Found"); the designer may want other words, and the
template is where they would go. Apache's three pages are made from the
same template by `HouseNotice`'s `main` at installation, not kept as
files in the module, so that the banner is written in one place; they
are static because the 500 is sent exactly when Tomcat is away.

Test-first: `NoticeTest` in `iterator-web` red 6 of 8 against stubs
(the two that cannot fail against a dispatcher that dresses nothing
passed), then OK (8), and the module's `DispatcherTest` (12),
`ResponseTest` (14), `DispatchServletTest` (23) and `UploadsTest` (22)
still pass; `HouseStyleTest` red 18 of 18 with a stub, then OK (18) with
160 pages. The pages were read in Lynx. Step 99's check failed on the
machine as it was ("the wiring sets no notice in the house style").
The 512 bytes for Internet Explorer 5 are from memory of the period and
could not be tried here.

`scripts/provision.sh`: "built in 2949 seconds" (105 test classes),
installed, step 99's check passed. Through Apache from the host:
`/no/such/page`, a paper not for the asker and `/icons/no-such.gif`
answer 404 with "Not Found" under the banner; `/cgi-bin/htsearch` 403
with "Not Open to Readers"; the body under the redirect from `/account`
is the house's page too. With Tomcat stopped, a work's address answers
500 with "Not Answering Just Now" while the style sheet is still served,
and 200 again 45 seconds after Tomcat was started.

## 12 December 2026: watching the press, operator's notes, the run book

The fourth item of the list before release, after the user's answer on
how the machine is watched (the entry above).

**The morning report** (WATCH-1). A shell script, because its reader is
the system administrator and half of what it reports is the machine's
(disks, processes, the copy's line); the database's half is asked with
`psql`. Tried first: 6.5's `psql -q -t -A -F '|'` prints rows bare with
bars between columns; `-c` ends with 1 on an SQL error; a database that
is not there prints "Connection to database ... failed". The rule for a
work whose state disagrees with its history is not written a second
time: `awk` takes the statement `work.disagreements` out of the
installed `works.sql` and `psql -f` runs it. `job` has no time of
putting, so "has waited long" cannot be said; what is said is "waits to
be tried again after an attempt that failed". **Potato's `mktemp` has no
`-d`** ("-d option is not supported under Linux"): the script makes its
working directory with `mkdir -m 700 /tmp/morning-report.$$`, which
fails if the name is taken. Test-first as the backup was:
`MorningReportTest` (7 tests, the letter handed to `cat`) red 7 of 7
with no script (status 127), red 7 of 7 again on the `mktemp` fault,
then OK (7). The first letter, about the installed machine, said that
all was well: 169 done jobs, no disagreement, the disk 12 per cent full.

**Trying a failed job again.** The operator's notes tell whoever keeps
the machine to make a failed job wait once more with an `UPDATE` (state
`waiting`, attempts 0, `not_before` null), there being no command for
it. So that the notes do not recommend what was never tried,
`ClaimerTest` has a test of exactly that statement (QUEUE-1, new 4.10);
it passed at once, being a test of what the claimer already did.

**`logcheck`** (step `96-logcheck`). The package was fetched and
unpacked in `/tmp` to be read before anything was installed: 1.1.1-4
runs `/usr/sbin/logcheck.sh` from `/etc/cron.d/logcheck` at two minutes
past each hour; the script reads five logs whose names are written into
it (`messages`, `syslog`, `auth.log`, `mail.log`, `daemon.log`) from
where `logtail` left off, and mails with the command `mail`, which the
package does not depend on and the machine did not have. `apt-get -s`
showed that `mailx` brings only `liblockfile1` (Postfix is the
mail-transport-agent it asks for, so no second mailer comes). The step
marks the logs as read when it installs, or the first letter would be
the whole of them.

Its list of what to pass over was written from this machine's own
logs, in two parts kept apart in the step: what a machine of the press
would have (the line of a copy that was made, Postfix's lines about a
letter that went as it should, `sudo`'s line at every typesetting), and
what only this reconstruction has (telnet and CVS from the host,
guest-run's logging in and its `su` to root, the tests' and checks' own
lines). On a real machine a login and an `su` to root are what logcheck
is for; here there are hundreds a day. Each line of a log is in two of
the five files (`syslog` and one other), so a letter says most things
twice; that is the package's script and was left. **A loop was found
and closed**: Postfix told a biff service of each local delivery, none
runs, it logged "warning: biff_notify: Connection refused", and logcheck
files that under "Security Violations"; since logcheck's own letters
are delivered locally, each letter would have put a warning into the
next. The step now sets `biff = no` in `main.cf` (its check failed
first, then passed; nothing about where mail may go changes, and step
86's check still passes).

`scripts/provision.sh`: `96-logcheck` applied, "built in 2944 seconds"
(106 test classes), installed, step 99's check passed, which now writes
a morning report and waits for it in root's mail. The report on the
installed machine: all is well, 171 done jobs, no disagreement, the disk
12 per cent full, all eight programs running. A warning logged as the
web application logs them was in logcheck's next letter, and the letter
held nothing else.

**The operator's notes and the run book** (OPS-1, RUN-1) were written
from the scripts as they are: the order of `/etc/rc2.d`, what `install`
stops and starts, the lines of `/etc/cron.d/openpress` and of
`/etc/crontab`. The run book is written by the roles of the guide's
section 5, for a rack this reconstruction does not have; what in it can
be tried on one machine was tried (the `ps` lines of its section 3.2,
starting Tomcat and waiting, the report by hand). Not written:
anything about the hardware, the network or the tape, which are the
machine room's own.

### 12 December 2026: the rebuild from the base image fails on a vacuum; the schema changes in one directory; the last touch

`tests/provision.test.sh` was run from the golden image with two new
checks (the weekly turning of the logs, and logcheck). Provisioning
succeeded ("built in 2943 seconds"); **28 checks passed and 3 failed,
for one reason**. The test boots the machine it has made and runs its
checks at once; the eleventh, `provision/checks/jdbc.sh`, makes a table
in `openpress_test`, which the boot was still vacuuming in the
background after a whole build had bloated it to over 100 MB. In
PostgreSQL 6.5 that wrecks the database: the scratch machine's
`postgres.log` has the check's `drop table` followed at once by the
vacuum's "NUMBER OF INDEX' TUPLES (429) IS NOT THE SAME AS HEAP' (422)"
and then "cannot find attribute 1 of relation jdbc_check" at every later
vacuum. The check of step 87 (which vacuums) and "a second run finds
nothing left to do" failed after it. Nothing that was built or installed
was at fault. The JDBC check now waits, up to ten minutes, until no
vacuum is running, and its two callers allow it 900 seconds. The hazard
is older than this test run and was a matter of timing: a longer build
leaves more for the boot's vacuum to do.

**The schema changes in one directory** (note TABLES-1 in the module;
the user's decision that the technical lead does this before the tag,
and of the two ways put to them the one that keeps a hand-written list
in the source tree). `TablesTest` was written first and did not
compile, there being no `org.openpress.tables.Tables`. After the move
its first run was red in earnest, 2 of 3: the list had been generated
in the order of the old directories and not of the numbers ("expected:
<001-works.sql> but was:<002-accounts.sql>"). Sorted, OK (3 tests).
The 23 change files were moved without alteration; `Tables` moved with
them; twenty classes' imports, the web and typesetting wirings and the
module's README follow. Step 99's check now looks for the class in both
wirings, which is what made provisioning install the move. In CVS: 24
files removed and 26 added, each named, one commit whose message says
where each change came from; the earlier history is in the Attic of the
seven old directories. Copying the `,v` files inside the repository so
that history followed the files was not done.

**The last touch**: twelve comments, signed with initials, beside the
workarounds, in seven modules; comments only, and saying only what the
notes already record. The list was shown to the user and approved
before anything was changed. One was amended by five words when the
code was read again (the generator is still left to seed itself on a
system that has no `/dev/urandom`), and the class comment of `Secret`,
which still said the generator takes twelve seconds to find its seed,
was corrected with the user's leave. In one file (`Assertions.java`)
the comment was taken out for the commit of the move and put back for
the commit of the comments, so that each commit is one thing.

`scripts/provision.sh` with both in the working copy: "built in 2880
seconds" (107 test classes), installed, step 99's check passed; the
migrator's check at Tomcat's start accepted the database as it was (23
changes of the series, as before), and an article, the journal and a
person's page answered through Apache. Both CVS commits were made from
that one built state; the state between them differs by comments and
was not built by itself. The second dozen CVS connections of the move
passed inetd's limit of forty a minute after the last commit was
complete; inetd was sent a HUP and the working copy checked against the
repository again: nothing left over. Mirror: 651 history files.

## 13 December 2026: the rebuild fails on one refused connection; two trains

`tests/provision.test.sh` was run again from the golden image after the
JDBC check had been made to wait for the boot's vacuum: **19 checks passed
and 12 failed, for one reason**. Step `96-apache` fetches potato's `jserv`
package in the guest, and archive.debian.org refused that one connection.
Provisioning stopped there, and what comes after it was not there to be
checked.

The two steps that fetch a file themselves (`90-pgjdbc` and `96-apache`)
now share a shell function, `fetch URL FILE` in `provision/fetch.sh`,
which each puts in front of its script for the guest. It tries five times,
half a minute apart, and then fails; the step still checks the file's MD5
sum. Test-first: `tests/provision-fetch.test.sh` starts its server 45
seconds after the guest first asks. With a single try it was red in 1 of
2 (the second, that a far end which stays away fails the fetch, cannot
fail against a single try); with five tries, 2 of 2. What `apt-get`
fetches is not tried again by anything of ours.

A third run was cut off when the session on the host ended, and proves
nothing either way.

**Two trains of release** (decided by the user). The numbers first
proposed gave each library its own, graded by what its note recorded as
missing. That measured completeness, where a 1.0 promises that an
interface holds, and the evidence for that is a second application
standing on it. So Open Press is 1.0.0 and Iterator is 0.9.0, all ten of
its modules together; the tags are to be `openpress-1_0_0` and
`iterator-0_9_0` in CVS and `openpress-1.0.0` in git. The guide's section
13 has the reasons. No tag has been made.

## 19 December 2026: the rebuild from the base image passes

`tests/provision.test.sh` from the golden image, on the working copy of
12 December and the steps of 13 December: **31 passed, 0 failed**, from
22:54 to 23:56. The build inside it took 2853 seconds. It is the first
pass with everything 1.0.0 contains; the one before it was on 11 December
(29 of 29). The scratch disk was removed by the test.

Before it, the mirror in `forge/cvsroot` was compared with the guest's
repository file by file (651 files, no difference), and every file that
the fetch scripts bring was downloaded anew into a fresh clone: each
address still answers and each sum still matches. The installer was not
gone through again.

A slip: running `mutt` as root to read a letter made an empty directory
`/root/Mail` in the guest. It was removed; no letter was touched.

## 20 December 2026: Open Press 1.0.0 and Iterator 0.9.0 tagged

`openpress-1_0_0` is on the 389 files of the module `openpress` and
`iterator-0_9_0` on the 217 files of the ten Iterator modules. Nothing in
the working copy had changed since the rebuild of the day before; an
export of each tag was compared with it and was the same. A tag makes CVS
write each history file anew, with other spacing, so the mirror changed in
606 files; they were compared with the old ones and differ in nothing but
the tags and the spacing. Git has the tag `openpress-1.0.0` on the commit
that mirrors them. This entry is later than the tag.

The same night, before anybody else had the tags, the README of the
module `openpress` was brought up to the release: its first words still
said "This is the beginning of it", and it did not name the Iterator
release, as the guide's section 13 says it does, nor all that the program
needs. `openpress-1_0_0` was moved to the new revision of that one file
(1.12) and the tag in git from `0dc9d52` to `5fb26bb`. The README is
the only file of the release that differs from what the rebuild was made
from; nothing in the build or the tests reads it, so neither was run
again. An export of the moved tag was the same as the working copy.
