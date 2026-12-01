# CLAUDE.md

## What this project is

This is retro-programming for fun. The aim is to write and run **Open Press
1.0.0**, a scholarly publishing platform, exactly as it could have existed in
**January 2000**: period operating system, period compiler, period database,
period idiom. Open Press comes from a work of fiction; here it is being built
for real, as a museum piece that runs.

Nobody depends on this software and there is no deadline. Authenticity is the
point, so the period-correct way is the right way even when it is slower,
uglier or more work than a modern equivalent. When a period limitation gets in
the way, working within it is the interesting part of the job.

Read `docs/OPEN-PRESS.md` before doing any design or coding. It describes the
system, its scope and the reasons behind its design.

## Two machines

- **The host** is the modern computer this repository lives on. The repository
  (git) holds only the environment: scripts to build and run the virtual
  machine, and documentation.
- **The guest** is a Debian 2.2 "potato" system running under QEMU. All Open
  Press code is written for it, compiled on it and run on it. The source of
  truth for that code is a CVS repository inside the guest.

You run on the host and work in the guest through the ports that
`scripts/run.sh` forwards to localhost:

| Host port | Reaches |
|---|---|
| 2300 | the guest's serial console, as a telnet server |
| 2301 | the QEMU monitor, as a telnet server |
| 2323 | the guest's telnetd, once installed |
| 2401 | CVS pserver in the guest, once configured |
| 8080 | Apache in the guest, once installed |

There is no SSH: the guest only speaks SSH protocol 1, which modern clients
have dropped. The guest is emulated and slow, so allow generous timeouts and
prefer running one script over many small commands.

### Starting and stopping the guest

- **Start:** run `scripts/run.sh -display none` in the background. It does not
  return while the machine is running. Booting takes a while; wait for a
  `login:` prompt on port 2300.
- **Log in:** the sessions are plain-text telnet with `login:` and `Password:`
  prompts, so drive them with a scripted client such as `expect`. Log in as
  `miles` and use `su` for root; root may be refused on the serial line and is
  refused by telnetd.
- **Stop:** as root in the guest run `shutdown -h now` and wait for the
  "halted" message. The guest's kernel cannot power the machine off, so then
  connect to the monitor on port 2301 and send `quit`. Never `quit` or kill
  QEMU while the guest is running: its filesystem has no journal.
- Only one copy of the machine may run at a time, and only one session can use
  the serial console. Install `telnetd` in the guest when more are needed.

### Accounts

| User | Password | Use |
|---|---|---|
| `miles` | `password` | Ordinary user; do the work as this user |
| `root` | `password` | Administration only |

These are throwaway credentials for a machine that is reachable only from
localhost. They are written here deliberately; nothing else of value may ever
share them.

## The January 2000 rule

Treat **31 January 2000** as today's date for everything inside the guest.

- **Software.** Use what potato's package archive provides, plus the specific
  period tarballs recorded in this repository with checksums. Nothing released
  after January 2000 goes into the guest. Never copy modern binaries in, and
  never compile guest code with the host's tools.
- **Language.** Java means Java 1.2, compiled by the JDK in the guest.
  `docs/OPEN-PRESS.md` lists what does not exist yet; the list is long and
  includes generics, `assert`, regular expressions and `String.split`.
- **Libraries.** If a library did not exist, write the small part you need by
  hand or do without. That is what people did.
- **Ideas and words.** Code, comments, commit messages and anything else
  stored in the guest should read as written in 1999. Do not use terms coined
  later, such as "dependency injection", "JSON" or "REST". The guide has the
  list and the period equivalents. Documents in this git repository are
  written from today and may use any vocabulary.
- **Reasons.** Several design choices look far-sighted. Each one has a
  justification that was available at the time, given in the guide. Keep to
  those reasons; do not justify anything with knowledge of what happened
  later.

Your memory of what existed in 1999, and in which version, is not reliable
enough for this. Check in the guest (`dpkg -l`, `apt-cache show`,
`java -version`, the documentation under `/usr/doc`) before relying on a
feature. If you cannot establish that something is in period, say so and ask
rather than guessing.

## Known departures from January 2000

These are accepted and should not be "fixed":

- The guest is the released potato, whose packages run to mid-2001, not the
  January 2000 freeze. Potato's packages are the baseline even where one is a
  few months too new.
- The guest clock runs on real time, because a January 2000 clock would put
  the system's own files in the future.
- One virtual machine plays every server in the original ten-machine rack.
- Sophos Sweep and the 1999 CNRI handle server cannot be obtained. Virus
  scanning is omitted and handle resolution is stubbed.

Record any new departure in `docs/OPEN-PRESS.md` when it is made.

## Safety

The guest is unpatched 1999 software.

- Keep every forwarded port bound to `127.0.0.1`. Never expose the guest to a
  network.
- Never put real passwords, keys or personal data in the guest.
- The guest can reach the internet. Configure its mail system to deliver
  locally only, so that no test ever sends real email.
- `images/potato-base.qcow2` is the golden image. Do not modify or delete it.

## Ask first

- Before bringing anything into the guest that might postdate January 2000.
- Before changing how the guest is reachable from the host.
- Before any destructive operation on a disk image or on the CVS repository.

## Current state

Update this section as the project moves.

- Potato is installed and boots from its own disk; `apt-get update` works
  against archive.debian.org. `docs/INSTALL-NOTES.md` records what actually
  happened.
- `scripts/run.sh` has not been run yet, so the serial console, the monitor
  port and the port forwards are unproven. Confirm each one the first time it
  is used and correct this file if it behaves differently.
- The serial console only offers a login once the `ttyS0` getty line in the
  guest's `/etc/inittab` has been enabled. If port 2300 connects but shows no
  `login:` prompt, that has not been done; ask the user to do it from the
  QEMU window.
- Nothing beyond the base system is installed in the guest: no compiler, no
  JDK, no database, no CVS repository.
- Not yet decided: whether source is edited in the guest directly, or in a CVS
  working copy on the host that is committed to the guest and built there.
