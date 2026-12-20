# A development machine from January 2000

This repository builds a working Linux and Java development machine exactly
as one could have stood on a desk on 31 January 2000, and runs it under QEMU.
It is Debian GNU/Linux 2.2 "potato" with a 2.2 kernel, glibc 2.1, GCC 2.95,
Python 1.5.2, CVS 1.10 and the Blackdown port of the Java 2 SDK 1.2.2. Almost
every piece is the original binary, fetched from an archive. Where its
publisher gave a checksum at the time it is checked against that; none was
ever published for JUnit 2 or Tomcat 3.0, so theirs are of the copies that
survive. The JDBC driver and two classes of Tomcat are compiled in the
machine itself from their period source. Nothing is back-ported or built
with modern tools.

It exists for retro-programming: writing software the way it had to be
written then, with the tools and the limits of the day. What was written on
it is a web application in Java 1.2 against PostgreSQL 6.5, Open Press. The
machine is useful on its own to anyone who wants to know what `javac` felt
like before generics, or what `apt-get` did in its first release.

## What was built on it

Open Press 1.0.0 publishes scholarly journals on the web. An author submits a
paper in LaTeX; the editors ask for reviews by mail, decide, and ask for
revisions; the press typesets the paper to PDF; the author passes the proof;
the editors publish it in an issue. A published article is never altered:
corrections and retractions are signed and published beside it. Articles and
their authors have permanent identifiers, articles cite one another, and the
whole can be searched.

![A published article in a browser](docs/pictures/article-in-a-browser.png)

Every page can be read without pictures or a mouse, and every letter in a
plain-text mail program:

![The same article in Lynx](docs/pictures/article-in-lynx.png)

![A letter asking for a review, in mutt](docs/pictures/letter-in-mutt.png)

The journal, the paper and the people in the pictures are invented.

It is 210 Java source files and 135 of tests, with no framework beyond the
libraries written for it here. It was written in December 2026 with Claude
Code, under one rule: treat 31 January 2000 as today, in the software, the
language and the vocabulary. `CLAUDE.md` is the rulebook Claude worked under,
and lists the few exceptions. `docs/OPEN-PRESS.md` describes the design, and
`forge/work/openpress/doc` holds the requirements for each part.

## What the repository holds

The repository holds no disk images and no downloads. It holds the scripts
that fetch the originals, one manual step (the Debian installer, which is
part of the exhibit), and a provisioning script that takes the freshly
installed system the rest of the way. After the
installer, allow an hour for the rest, most of it building Open Press and
running its tests.

## What you need

A Linux host with `qemu-system-i386` and `qemu-img`, `curl`,
`python3` (standard library only), `rsync`, `cvs`, `bash`, and one of `xorriso`,
`genisoimage` or `mkisofs`. Allow 3 GB of disk. No root access is needed
and nothing is installed on the host. The scripts have been run with QEMU
10.2 and Python 3.14.

## Safety

The guest is unpatched software from 1999 to 2002 with a published password
(`password`, for both `root` and the user `miles`). Every port the scripts
open is bound to `127.0.0.1`, and it must stay that way: do not forward the
guest's ports to a network, and do not put anything in it that you would mind
losing or disclosing. The guest itself can reach the internet through QEMU's
user-mode networking, which is how it fetches its packages.

## Building the machine

### 1. Fetch the originals

```
scripts/fetch.sh        # the potato installer and base system, into dist/current/
scripts/fetch-jdk.sh    # the Blackdown JDK, into dist/jdk/
scripts/fetch-junit.sh  # JUnit 2, into dist/junit/
scripts/mkiso.sh        # pack the installer files into images/install-media.iso
scripts/mkdisk.sh       # create the empty 6 GB disk, images/potato.qcow2
```

`fetch.sh` takes about 20 MB from archive.debian.org and verifies each file
against Debian's own `md5sum.txt`. `fetch-jdk.sh` takes about 40 MB from the
Internet Archive's copy of a Blackdown mirror, the only place the JDK
survives, and verifies it against the checksums Blackdown published beside
it. Tomcat is fetched later, from the Apache Software Foundation's archive,
by the provisioning steps that need it, and the machine fetches its own
packages from archive.debian.org.

### 2. Run the Debian installer

```
scripts/install.sh
```

This is the one part done by hand, in the QEMU window, with the QEMU monitor
on the terminal you started it from. It is the real potato installer and
takes ten to fifteen minutes. Every answer below was observed on 1 December
2026; where the installer offers a default that is right, the step just says
Enter.

1. At `boot:` press Enter. The kernel starts and stops at `VFS: Insert root
   floppy disk to be loaded into RAM disk and press ENTER`. Before pressing
   anything, type the `change floppy0 ...` command that `install.sh` printed
   into the terminal. Then press Enter in the window. (Pressing Enter first
   ends in a kernel panic; quit and start again.)
2. **Release Notes**: Enter.
3. **Configure the Keyboard**: Enter, choose your layout, Enter.
4. **Partition a Hard Disk**: Enter; `/dev/hda`, Enter; Enter again past the
   note about LILO. This starts `cfdisk`:
   - `N`, `P`, replace the size with `6000`, Enter, Enter (Beginning); then
     `B` to make it bootable.
   - Down arrow to the free space; `N`, `P`, Enter (all that remains); `T`,
     Enter, Enter (type 82, Linux swap, is already filled in).
   - `W` (capital), type `yes`, Enter; then `Q`.
5. **Initialize and Activate a Swap Partition**: Enter four times (the menu
   entry, `/dev/hda2`, skip the bad-block scan, yes).
6. **Initialize a Linux Partition**: Enter five times (the menu entry,
   `/dev/hda1`, keep 2.0 compatibility, skip the scan, yes); wait while the
   filesystem is made; Enter to mount it as root.
7. **Install Operating System Kernel and Modules**: Enter; `cdrom`, Enter;
   Enter at "Please insert the CD-ROM". It finds the files by itself.
8. **Configure Device Driver Modules**: Enter; Enter to skip the vendor
   floppy; Enter on `Exit`. The network card's driver is built into the
   kernel, so there is nothing to load.
9. **Configure the Network**: Enter; type a host name in place of `debian`
   (the reference machine is `openpress`), Enter; Enter to use DHCP; Enter.
10. **Install the Base System**: Enter; `cdrom`, Enter; Enter. Wait about
    half a minute.
11. **Configure the Base System**: Enter; choose a time zone (in the left
    list, Enter on a region; Tab to the right list; Enter on a city); Enter
    to say the hardware clock is GMT.
12. **Make Linux Bootable Directly From Hard Disk**: Enter; Enter to put
    LILO in the master boot record.
13. The menu now proposes a boot floppy. Instead, type `eject floppy0` in the
    terminal, then choose **Reboot the System** (Down, Enter) and confirm.

The new system boots from its disk and asks its first-boot questions:

14. MD5 passwords: Enter (no). Shadow passwords: Enter (yes).
15. Root password: `password`, twice.
16. Create a normal user: Enter; user name `miles`; Enter for the full name;
    password `password`, twice. The helper scripts log in with exactly these
    names and passwords.
17. Remove PCMCIA: Enter (yes). PPP: Enter (no).
18. APT reports "Bad CD", which is right: the installer CD holds no packages.
    Enter. In the list of methods choose **edit sources list by hand**. An
    editor opens. Type this line at the top and press Enter:

    ```
    deb http://archive.debian.org/debian potato main contrib non-free
    ```

    Then Ctrl-X Ctrl-W, Enter to save, and Ctrl-X Ctrl-C to leave. (The
    `http` method offered in the list does not work: it asks for `stable`,
    and the archive files potato under its own name only.) The installer
    fetches the package lists. Add another source: Enter (no).
19. How to choose additional software: `simple`, Enter. In the task list
    select nothing: Tab to **Finish**, Enter. It then proposes to install
    two dozen "standard" packages anyway, among them the mail system `exim`.
    Answer `n`.
20. "Have fun!": Enter. Log in as `root` and enable a login on the serial
    port, which is how the host will reach the machine from now on:

    ```
    sed 's/^#T0:/T0:/' /etc/inittab > /tmp/inittab && cp /tmp/inittab /etc/inittab && telinit q
    shutdown -h now
    ```

21. When the screen ends with `Power down.`, type `quit` in the terminal.
    The kernel cannot switch the machine off itself. Never quit QEMU before
    that line: the filesystem has no journal.

Keep the result. It is the one thing here that took effort to make:

```
cp images/potato.qcow2 images/potato-base.qcow2
```

### 3. Provision it

```
JDK_LICENCE=accept scripts/provision.sh
```

This starts the machine without a window, applies each step in `provision/`
that is not yet in place, checks each one, and shuts the machine down again.
It takes about an hour, 48 minutes of it building Open Press with its tests.
`scripts/provision.sh --list` says what the
steps are:

| Step | What it adds |
|---|---|
| `10-serial-console` | Kernel and boot messages on the serial line, so the host can watch the machine start and stop |
| `20-telnetd` | `telnetd`, a second way in |
| `30-upgrade` | The last potato point release, 2.2r7 |
| `40-basic-tools` | GCC 2.95.2, GNU make 3.79.1, CVS 1.10.7, Python 1.5.2 |
| `45-disk-dma` | `hdparm` from potato, and a boot script that drives the disk by DMA |
| `50-jdk` | The Blackdown Java 2 SDK 1.2.2 RC4 of 27 January 2000, in `/usr/local/jdk1.2.2` |
| `60-cvs` | A CVS repository in `/var/lib/cvs`, served by pserver, with its history restored from `forge/cvsroot` |
| `70-junit` | JUnit 2 of January 1999, in `/usr/local/junit2` |
| `80-postgresql` | PostgreSQL 6.5.3, accepting TCP from the guest itself, its messages in `/var/log/postgres.log`; user `openpress`, databases `openpress` and `openpress_test` |
| `85-cron` | `cron` from potato, which the base installation leaves out |
| `86-postfix` | Postfix from potato (the snapshot of 31 December 1999), unable to send to another machine: `master.cf` offers no SMTP client, mail for any outside address is appended to `/var/mail/kept`, the SMTP server listens on 127.0.0.1 only, and root's mail goes to `miles` |
| `87-vacuum` | Vacuums the test database once at boot (not from cron, which collided with running tests): PostgreSQL 6.5 never does so itself |
| `88-readers` | Lynx 2.8.3, James Clark's `nsgmls` with the HTML 4.01 DTDs, and mutt, from potato: what the pages and letters are read and checked with |
| `89-tex` | teTeX 1.0 and Ghostscript 5.10 from potato, which typeset the papers, and `sudo`, by which Open Press runs them as a user of their own |
| `90-pgjdbc` | The JDBC 2 driver, built from the PostgreSQL 6.5.3 source with the JDK, as `/usr/local/lib/postgresql.jar` |
| `95-syslog` | `syslogd` accepts messages over UDP (`-r`) and keeps facility `local0` in `/var/log/openpress.log` |
| `96-apache` | Apache 1.3.9 from potato, answering on host port 8080; `mod_jserv.so` taken from potato's `jserv` package into `/usr/local/lib/apache` |
| `96-htdig` | ht://Dig 3.1.5 from potato, the search engine, with its endings database made and the package's sample search page removed from the site |
| `96-logcheck` | `logcheck` and `mailx` from potato: whatever is unusual in the system log, Open Press's own warnings and errors among it, mailed to root each hour |
| `97-tomcat` | Tomcat 3.0 of December 1999 in `/usr/local/tomcat`, run by the user `tomcat` from `/etc/init.d/tomcat`, reached through Apache and `mod_jserv` |
| `98-logs` | The logs that no package rotates (PostgreSQL's, Tomcat's, `mod_jserv`'s and the file of kept mail) copied and emptied each week by `/etc/cron.weekly/local-logs`, four old ones kept |
| `98-tomcat-mended` | Tomcat 3.0 mended in two places, each class rebuilt from the release's source with a patch in `provision/patches/`: `RequestMapper`, so that a servlet can be mapped to `/*`, and `Ajp12ConnectionHandler`, so that request headers, cookies and posted forms arrive from `mod_jserv` 1.1. The released `webserver.jar` is kept as `webserver.jar.orig` |
| `99-openpress` | The machine made ready for Open Press (Tomcat's root context, the JDBC driver on Tomcat's class path, Apache passing every address that is not a file to Tomcat by `mod_rewrite`), and Open Press built from `forge/work` and installed in `/usr/local/openpress` with `scripts/forge-install`: its wiring, its tables (three series of changes), what cron does for it (the night's backup, the clearing out of what is spent, the morning report), and the two programs that run beside it, `/etc/init.d/openpress-mail`, which sends its letters, and `/etc/init.d/openpress-typeset`, which typesets its papers |

The JDK's installer shows Sun's binary code licence of the time and asks for
agreement. `JDK_LICENCE=accept` is how you give it; without it the script
stops before that step and tells you how to read the licence first. The
licence does not allow redistribution, which is one reason this repository
ships scripts and not a disk image.

Each step is a short shell file saying what it is for, how to tell that it is
in place, and how to apply it. Running `provision.sh` again changes nothing.
As the machine grows, each addition arrives as a new numbered step, and
running `provision.sh` after `git pull` applies just the new ones. To rebuild
from scratch, copy `potato-base.qcow2` over `potato.qcow2` and run it again.

## Using the machine

```
scripts/run.sh                    # with a window
scripts/run.sh -display none &    # without; reach it through the ports below
scripts/stop.sh                   # shut down cleanly, then stop QEMU
```

QEMU runs the guest under KVM whenever `/dev/kvm` can be opened, and
otherwise translates every instruction in software; `ACCEL=tcg` forces the
latter. The guest sees the same Pentium III either way. KVM is only fast with
the disk in DMA mode, which step `45-disk-dma` sets at every boot.

`stop.sh` waits for the guest's `Power down.` on the serial line before it
lets QEMU exit, and refuses to stop QEMU on any other evidence.

| Host port | Reaches |
|---|---|
| 2300 | The serial console: boot messages and a login |
| 2301 | The QEMU monitor |
| 2323 | `telnetd` in the guest |
| 2401 | The CVS pserver in the guest |
| 8080 | Apache in the guest: Open Press is at `http://127.0.0.1:8080/` in any browser on the host |

There is no SSH. The guest speaks only SSH protocol 1, which modern clients
have dropped. `telnet 127.0.0.1 2323` gives a login; so does port 2300, even
when the guest's network is down. Log in as `miles` and use `su` for root.

From scripts, or to try something quickly:

```
scripts/guest-run 'uname -a'                             # as miles
scripts/guest-run --via telnet 'java -version'           # through telnetd
scripts/guest-run --root 'apt-get -y install less'       # as root
scripts/qemu-monitor 'info status'                       # a QEMU monitor command
scripts/guest-screen /tmp/screen.png                     # a picture of the screen
scripts/guest-mail                                       # list the mail the guest has kept
scripts/guest-mail last                                  # read the newest message
```

`guest-run` runs a piece of shell script in the guest, prints its output and
exits with its exit status. A terminal line echoes what is typed and has no
notion of exit status, so this takes some care; the comment at the top of the
script explains how it is done and what its limits are.

`scripts/guest-put FILE GUEST-PATH` copies a file into the guest. It serves
the file on a loopback port for the length of the transfer; the guest, which
sees the host's loopback as 10.0.2.2, fetches it with Python 1.5.2's `urllib`
and the copy is checked with `md5sum`.

## Writing code for it

The arrangement is the one a developer of the time would have had: a desktop
where the code is read and edited, and a development server, reached over
the network, that holds the CVS repository and does all the compiling. Here
the host is the desktop and the guest is the server.

`forge/work` is the working copy and `forge/cvsroot` a mirror of the
repository in the guest; `forge/README.md` explains the pair.

```
scripts/forge-push      # make the guest's build tree, ~miles/work, match forge/work
scripts/guest-run ...   # build and test there
scripts/forge-cvs ...   # cvs against the guest's repository, e.g. commit
scripts/forge-mirror    # after a commit: copy the repository into forge/cvsroot
scripts/forge-install   # push, build openpress in the guest and install it in the guest's Tomcat
scripts/forge-attach    # after a git clone: make forge/work a CVS working copy again
```

The host's `cvs` is a modern 1.12 client and the server is 1.10.7 of 1999;
they agree on the protocol.

The mirror is in git because the guest's disk is not. Rebuilding the machine
from `potato-base.qcow2` restores the repository, history and all, from the
mirror.

## How period-correct is it?

The target date is 31 January 2000. The JDK was released on 28 January 2000.
The rest departs from the date in ways that are recorded and accepted:

- Potato was frozen in January 2000 but released in August. The archive that
  survives is its last point release, 2.2r7 of July 2002: potato as released,
  plus two years of security and bug fixes. The kernel, 2.2.19, was built in
  June 2001.
- The clock runs on today's date. A clock set to January 2000 would put the
  system's own files in the future.
- The hardware is QEMU's: a "Pentium III (Katmai)" with 512 MB of memory, an
  NE2000 network card and a 6 GB IDE disk, which is generous but not
  impossible for the date.

`docs/INSTALL-NOTES.md` records where each piece came from, how its date was
established, and what the machine actually did at each stage, including the
things that went wrong.

## Tests

The helpers are tested against the running machine:

```
tests/guest-run.test.sh           # guest-run, through the serial console
tests/guest-run.test.sh telnet    # and through telnetd
tests/guest-run-boot.test.py      # guest-run and a booting guest; needs no guest
tests/guest-run-upload.test.py    # long commands through the serial console
tests/monitor.test.sh             # qemu-monitor and guest-screen
tests/guest-mail.test.sh          # guest-mail (leaves one message in the guest)
tests/stop.test.sh                # stop.sh (stops the machine)
tests/forge.test.sh               # the CVS server and the forge-* scripts
tests/provision-fetch.test.sh     # the guest's own downloads, tried again when refused
tests/provision.test.sh           # potato-base.qcow2 to a finished machine, on a scratch copy
```

## If something does not work

- **`cfdisk` says "Bad signature on partition table".** The disk was not made
  by `mkdisk.sh`, which writes an empty partition table for this reason.
- **Kernel panic, "Unable to mount root fs", at the start of the install.**
  Enter was pressed before the floppy was changed. Quit and start again.
- **No network card found.** Try another model: `NIC=pcnet scripts/install.sh`
  (module `pcnet32`) or `NIC=rtl8139` (module `rtl8139`), and load the module
  under Configure Device Driver Modules, `net`.
- **A checksum mismatch in `fetch.sh`.** Compare against
  `dist/current/md5sum.txt`, which is Debian's own list. One file, the 2.88 MB
  boot image, is known not to match on archive.debian.org and is not used.
- **Port 2300 connects but nothing answers.** QEMU serves one caller on the
  serial port at a time and only notices that one has gone when the guest
  next reads the line. Also, logging in and out there more than ten times in
  two minutes makes `init` disable the line for five minutes; `guest-run`
  stays logged in to avoid this.
- **`provision.sh` says the guest did not come up.** The serial login of step
  20 of the install is missing, or the user is not `miles` with the password
  `password`.
- **`stop.sh` gives up after three minutes.** It saw no `Power down.` on the
  serial line, which is the case before provisioning step 10. Look at the
  screen with `scripts/guest-screen`, and `scripts/qemu-monitor quit` once
  the line is there.

## What is not in git

`dist/` (downloads) and `images/` (disks) are ignored. Everything in `dist/`
can be fetched again and is checksummed. `images/potato-base.qcow2` is worth
backing up: it is the only artefact here that cannot be regenerated by a
script.

## Licence

The GNU General Public License, version 2 or later (`LICENCE`), except for
the patches made from Tomcat's source, which are under Apache's. `NOTICE`
says whose work this is, and why many of its files are dated 2000.
