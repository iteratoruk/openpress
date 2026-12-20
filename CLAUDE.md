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

- **The host** is the modern computer this repository lives on. Think of it as
  the developer's desktop in a room in Oxford: the code is read and edited
  here, in `forge/work`, and is never compiled here.
- **The guest** is a Debian 2.2 "potato" system running under QEMU. Think of
  it as the development server in the rack in London, reached over the
  network. All Open Press code is written for it, compiled on it and run on
  it. The source of truth for that code is the CVS repository inside the
  guest, `/var/lib/cvs`.

You run on the host and work in the guest through the ports that
`scripts/run.sh` forwards to localhost:

| Host port | Reaches |
|---|---|
| 2300 | the guest's serial console, as a telnet server |
| 2301 | the QEMU monitor, as a telnet server |
| 2323 | the guest's telnetd (installed) |
| 2401 | CVS pserver in the guest, serving `/var/lib/cvs` |
| 8080 | Apache in the guest (port 80 there) |

There is no SSH: the guest only speaks SSH protocol 1, which modern clients
have dropped. The guest is emulated and slow, so allow generous timeouts and
prefer running one script over many small commands.

QEMU accepts connections on 2323, 2401 and 8080 whether or not anything in the
guest is listening, and even after the guest has shut down. An open port
proves nothing; only an answer from the guest does.

### Working in the guest

Use the helpers in `scripts/` instead of driving telnet by hand.

- `scripts/guest-run [--root] [--timeout SECONDS] [--via serial|telnet] 'COMMAND'`
  runs a piece of shell script in the guest as `miles` (or root), prints its
  output and exits with its status. 124 means the command overran the timeout
  (default 300 seconds) and was interrupted; 125 means the helper itself
  failed. The command's standard input is `/dev/null`, so nothing can stop to
  ask a question: use `apt-get -y` with `DEBIAN_FRONTEND=noninteractive`.
  Prefer `--via telnet`; runs through it are independent of one another. The
  default is the serial console, which works when the guest's network does
  not.
- `scripts/qemu-monitor 'info status'` sends commands to the QEMU monitor and
  prints the replies.
- `scripts/guest-screen FILE.png` saves a picture of the guest's screen. The
  console is a 640x480 graphics screen, so it can only be looked at, not read
  as text. Its cursor blinks, so two pictures of an idle screen differ.
- `tests/guest-run.test.sh [telnet]`, `tests/guest-run-boot.test.py`,
  `tests/guest-run-upload.test.py`,
  `tests/monitor.test.sh`, `tests/guest-mail.test.sh`,
  `tests/provision.test.sh`, `tests/forge.test.sh` and `tests/stop.test.sh`
  check the helpers against a running guest. Run them
  after changing a helper. The last one stops the guest.

Every twentieth boot the root filesystem is checked in full, which takes up
to a minute and prints no prompt. `guest-run` waits for a booting guest for
as long as it keeps printing, typing nothing but newlines, and interrupts
only a line that has been silent for 30 seconds
(`tests/guest-run-boot.test.py`, which needs no guest). To force the check
for a trial, `touch /forcefsck` as root before stopping the guest. If the
guest ever does come up with `/` read-only, `reboot -f` as root in a
hand-driven session on port 2300 and listen without typing until `login:`
(`docs/INSTALL-NOTES.md`, 2 December 2026).

`guest-run` sends a command a hundred bytes at a time and waits for the
terminal to echo each piece before sending the next, because the guest
loses bytes that arrive faster than it empties its receive buffer
(`tests/guest-run-upload.test.py`, which needs a running guest). A 20 KB
command takes about three seconds to send.

`inetd` in the guest turns a service off for ten minutes when it is asked
for more than 40 times in a minute ("server failing (looping), service
terminated" in `/var/log/daemon.log`); `kill -HUP` of inetd as root turns it
on again. Telnet reaches the limit when test suites that use `--via telnet`
are run one after another; leave a minute between them. `forge-attach`
checks out every module in one connection so that the CVS pserver stays
under the limit.

The serial console has two traps. `guest-run` leaves `miles` logged in there
between runs, because `init` disables a line for five minutes when its getty
has been restarted more than ten times in two minutes; do not log in and out
of port 2300 in a loop. And QEMU takes one connection to port 2300 at a time
and notices that a caller has gone only when the guest next reads the line, so
a connection that times out usually means a stale caller or a guest that is
not listening on the line.

### Writing code

`forge/` holds everything in the Iterator and Open Press namespaces.
`forge/work` is the working copy, one directory per CVS module (the
libraries of section 7 of the guide, `iterator-build`, and `openpress`;
`iterator-test` was never needed and is not written).
`forge/cvsroot` is a mirror of the guest's repository, kept in git so that a
rebuilt guest gets its history back; never edit it by hand.

The cycle, which is test-first like everything else:

1. Edit in `forge/work`.
2. `scripts/forge-push` makes the build tree, `~miles/work` in the guest,
   identical to the working copy. It replaces the tree outright, so builds
   must write their output elsewhere (for example `~miles/build`).
3. Build and test in the guest with `scripts/guest-run`.
4. When the tests pass, and only then, `scripts/forge-cvs commit` (plain
   `cvs` with the repository and password supplied; it runs in the current
   directory when that is inside `forge/work`, otherwise in `forge/work`). The
   repository's history should read as a 1999 history would: working
   changes, period wording, no failing intermediate states.
5. `scripts/forge-mirror`, then commit `forge/` to git.

`scripts/forge-install` puts the working copy's Open Press into the guest's
Tomcat: it pushes, builds `openpress` with its tests, and runs the module's
`install` script as root (application to `/usr/local/openpress/webapp`,
tables migrated, Tomcat restarted). After it, the pages are at
`http://127.0.0.1:8080/` on the host.

A new module starts as a directory in `forge/work`; `scripts/forge-cvs import`
from inside it puts it in the repository, and `scripts/forge-attach` then
makes the directory a working copy. `forge-attach` is also what turns a fresh
git clone's `forge/work` back into a working copy; it never overwrites a
file.

Java packages are `com.iterator.*` for the Iterator libraries (Iterator is a
company) and `org.openpress.*` for Open Press. Inside a module use the plain
layout of the time: `src/` and `test/` trees of packages, `README`,
`COPYING`; not `src/main/java`. `CVS/` directories in the working copy are
ignored by git. Code from outside the two namespaces (a period JUnit, the
servlet classes, Tomcat) does not go in `forge/`; it is fetched and
checksummed like the JDK.

### Starting and stopping the guest

This cycle was proven on 1 December 2026 with QEMU 10.2.1.

- **Accelerator** (5 December 2026): QEMU uses KVM whenever `/dev/kvm`
  can be opened (`ACCEL` in `scripts/common.sh`; `ACCEL=tcg` forces
  software translation). Under KVM an `openpress` build takes about four
  minutes against over ten, **but only with the disk in DMA mode**
  (step `45-disk-dma`): in programmed I/O every word stops the virtual
  machine and a build ran over forty minutes. `qemu-monitor 'info kvm'`
  says which is in use. **The test database must be vacuumed** (step
  `87-vacuum`, at boot; the hourly cron line was removed on 10 December
  2026, below): the tests make and drop tables
  constantly, 6.5 never vacuums by itself, and potato's 04:00 maintenance
  never runs on a machine that is off at night. Bloated to 280 MB it made
  a build take four minutes; vacuumed, 82 s; recreated, 67 s. 6.5's vacuum
  does not shrink indexes and it has no `REINDEX`: if the build slows
  again, drop and create `openpress_test` (as `openpress`, from
  `template1`; `psql` takes the user only from `PGUSER`). It was needed
  again on 6 December 2026: 513 MB a day after the last, a build over ten
  minutes, though the hourly vacuum was running.
- **Start:** run `scripts/run.sh -display none` in the background. It does not
  return while the machine is running. The kernel's and the boot scripts' messages
  appear on port 2300, followed after about ten seconds by the `login:`
  prompt. `scripts/guest-run 'echo up'` waits for it.
- **Log in:** `guest-run` does this. By hand, the sessions are plain-text
  telnet with `login:` and `Password:` prompts. Log in as `miles` and use `su`
  for root. Logging in as root directly has not been tried; the part of
  `/etc/securetty` that was read lists only the virtual consoles, so expect
  it to be refused on the serial line and by telnetd.
- **Stop:** run `scripts/stop.sh`. It asks the guest to shut down, watches
  port 2300 until the kernel prints `Power down.` (not "halted"), and only
  then tells the monitor to `quit`; the guest's kernel cannot power the
  machine off, so QEMU keeps running until told. If the message does not
  come it exits with status 1 and leaves QEMU running: look at the screen
  with `scripts/guest-screen` and decide by hand.

  Never `quit` or kill QEMU while the guest is running: its filesystem has no
  journal.
- Only one copy of the machine may run at a time, and only one session can use
  the serial console at a time.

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

- The guest is the released potato, not the January 2000 freeze. The archive
  it installs from is the last point release, 2.2r7 of 12 July 2002, which is
  potato of August 2000 plus security and bug fixes; the kernel was built in
  June 2001. Potato's packages are the baseline even where one is a few
  months too new.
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

## Housekeeping

The host is Linux; no other host system is supported or catered for. Delete
files as they become redundant (scratch disks, superseded copies, unused
downloads) instead of leaving them for later.

## Ask first

- Before bringing anything into the guest that might postdate January 2000.
- Before changing how the guest is reachable from the host.
- Before any destructive operation on a disk image or on the CVS repository.

## Current state

Update this section as the project moves. Last updated 11 December 2026
(search finished; the provisioning test; citations finished, CITE-1 to
CITE-3; persons, IDENT-1 and IDENT-2), 12 December 2026 (IDENT-3; the guide's
open questions closed; the list before release) and 19 December 2026 (the
rebuild from the base image passes; two trains of release).

- **The guide's open questions are all closed** (the user's decisions of
  12 December 2026; `docs/OPEN-PRESS.md` sections 3, 14 and 16). The
  administrator in the publishing sense is the **editor-in-chief** of the
  press, who decides whether a journal is admitted; **no pages for
  administration are in 1.0.0**: she writes to the sysadmin, who founds
  journals and appoints editors from the shell, and the press's shell
  commands are sharp tools without guards. Out of 1.0.0 with it:
  processing replies to mail and any mailbox of the press in the program
  (mail is outgoing only); PostScript beside PDF (not until the load on
  the work queue is understood); **SGML submission (ISO 12083), cut**. **Release 1.1
  is the full text of articles in HTML** (the user's, same day): made
  once at publication and kept as static files, the figures a gallery of
  their own linked from the text's page; before PostScript; not designed,
  not to be built now. The
  handle prefixes `1999.1` (works) and `1999.2` (people) are the
  placeholders. In repository documents the role is "the editor-in-chief"
  ("the managing editor" in entries before this date). **Every item of the
  scope list (section 3) is now built.** Not built, though the guide's
  section 9 names them as jobs of the machine: the nightly database dump,
  link checking, image conversion (handle registration is the known
  departure). Also left: the tidying (the author's list on `/account`
  shows no state; the editors' list does not say how long a paper has
  lain), the Debian package, and the "still to verify" list of the
  guide's section 16.
- **Before 1.0.0 is released** (the user's list of 12 December 2026;
  `docs/OPEN-PRESS.md` section 13): a backup with a restore tried
  (**done**, the next bullet);
  housekeeping of what only grows (spent tokens, done jobs, PostgreSQL's
  log and the rest; **done**, the bullet after it); the error pages in the house style (the
  dispatcher's and Apache's; **done**, the bullet "The pages nobody
  designed"); operator's notes, a run book for the data centre's support, and how the
  machine is watched and its errors reported (**decided 12 December
  2026: a morning report of our own by cron, one letter a day to root,
  and potato's `logcheck`; `mon` with a `/status` address is for a later
  release**; all **done**, the bullet "Watching the press"); then
  `tests/provision.test.sh` (**passed 19 December 2026, 31 of 31**);
  **only then any tag**: none is made yet, in CVS or in git. **HTTPS was struck from the
  list** (the user's, same day; guide section 15): potato's SSL and a
  browser of today have no cipher in common, so it could be built but
  not seen. **There are two
  trains of release** (the user's, 13 December 2026; guide section 13):
  Open Press is 1.0.0, tag `openpress-1_0_0` on the module `openpress`;
  Iterator is 0.9.0, all ten of its modules under one number, tag
  `iterator-0_9_0` on each; and git gets the tag `openpress-1.0.0` on the
  commit that mirrors them. **The tags wait for the user's word.** `iterator-test` is not
  needed and will not be written. **The refactoring's first item, the
  schema changes in one directory in numeric order, was done before the
  tag after all** (the user's, 12 December 2026: the technical lead
  will not have tagged what he means to change; the bullet "Where the
  tables are made"), and with it the last touch, **twelve in-character
  comments** in `forge/work` (the bullet after that one). Not blocking,
  for later: small faults of concurrency; Iterator's forge web site
  ("Forge Source"); whatever else of the refactoring pass is named.
  Tick these off here as they are done.
- **The night's copy** (note `openpress/doc/backup.txt`, BACKUP-1,
  12 December 2026; done, installed). `/usr/local/lib/openpress/backup
  /etc/openpress/backup` (the module's `etc/backup`, a shell script, and
  `etc/backup.settings`, read as shell: `DATABASE`, `STANDBY`, `PGUSER`,
  `PGHOST`, `STORE`, `BACKUPS`, `NIGHTS`, `TAG`), run by cron as root at
  02:17 (`etc/cron`): `pg_dump` of `openpress`; **the dump is restored
  into the database `openpress_standby`, made anew each night, and a dump
  of that compared with it** (equal with spaces removed: 6.5 respaces
  serial defaults); only then kept as
  `/var/backups/openpress/dumps/openpress.DATE.sql.gz`, fourteen nights;
  then every file of the store not yet in
  `/var/backups/openpress/store` is added to it (never written over;
  `*.partial` left out; a file there of another length fails the run and
  is left for a person). The dump comes before the store on purpose. One
  line to syslog `local0` under `openpress-backup` and into
  `/var/backups/openpress/last`; on failure a line on standard error and
  status 1. **`openpress_standby` is never to be written to.** 6.5 facts:
  `pg_dump` exits 1 when it cannot connect; `psql -f` exits 0 whatever
  happened, so grep its output for `ERROR`; potato's base has no
  `rsync`, `cpio` or `sha1sum`. `BackupTest` runs the script on the
  scratch database with the standby `openpress_test_standby` and logs
  under `openpress-backup-test`. Step 99's check runs the backup and
  compares a count in the standby; the step removes
  `/etc/openpress/backup` with the wirings before installing. Restoring
  by hand is the note's section 4. Not done: copies to another machine,
  checking files against the database's SHA-1.
- **What is not kept for ever** (note `openpress/doc/housekeeping.txt`,
  HOUSE-1, 12 December 2026; done, installed; **the note is the one list
  of what is removed and when: a new thing that only grows goes into
  it**). Cron as `tomcat`, each night after the backup and before
  PostgreSQL's 04:00 maintenance (`etc/cron`): 03:23 `sessions sweep`
  (as before), 03:29 `doneJobs sweep` (`com.iterator.queue.DoneJobs(
  database, 30)`, QUEUE-1 section 8: done jobs of every queue thirty
  days after `finished_at`; **failed jobs are never removed**), 03:35
  `housekeeping sweep` (`org.openpress.account.Housekeeping(database,
  30)`: unconfirmed registrations thirty days after `expires_at`, every
  sign-in attempt thirty days after it happened, every password reset
  thirty days after `expires_at`; confirmed registrations and requests
  for review stay), 03:41 `/usr/local/lib/openpress/old-logs
  /var/log/openpress 60` (the module's `etc/old-logs DIRECTORY DAYS`:
  only files named `NAME.YYYY-MM-DD.log`, by time last written). Each
  sweep runs through `Command` with the web wiring and prints nothing
  when it succeeds. The machine's own logs that no package rotates
  (`/var/log/postgres.log`, `/var/log/tomcat/tomcat.log`,
  `/var/log/apache/mod_jserv.log`, `/var/mail/kept`) are step `98-logs`:
  `/etc/cron.weekly/local-logs` copies each to `FILE.0` and empties it in
  place (their programs hold them open; `savelog` would move them), four
  old ones kept, `.1.gz` to `.3.gz`; given file names it turns those
  instead, which is how `provision/checks/logs.sh` tries it. **Old
  letters are therefore in `/var/mail/kept.0` and its `.gz` files after
  a Sunday on which the machine was up at 06:47**, and
  `scripts/guest-mail` reads only `/var/mail/kept`. On this machine,
  off at night, none of the cron lines ever runs by itself: as root,
  `/etc/cron.weekly/local-logs` turns the logs by hand. Potato's own
  arrangements cover the rest (`/var/log/openpress.log` is turned weekly
  with the system log; Apache's access and error logs daily). Tests:
  `DoneJobsTest`, `HousekeepingTest`, `OldLogsTest` (runs the script, as
  `BackupTest` does). Not done: the first password's digest in a
  confirmed registration; shrinking 6.5's indexes.
- **The pages nobody designed** (notes `iterator-web/doc/web-5.txt`,
  WEB-5, and STYLE-1 section 8, 12 December 2026; done, installed). In
  `iterator-web` a **notice** is a response the library made of a status,
  a title and a sentence in HTML (`Response.notFound()`,
  `Response.redirect`, the dispatcher's 400, 405, 413, 500):
  `isNotice()`, `getTitle()`, `getSentence()`, kept through `withHeader`
  and `withCookie`. `Dispatcher(routes, log, sessions, noticePage)`: the
  fourth argument is a `NoticePage` (`String page(status, title,
  sentence)`), to which every notice is given before it is sent, whether
  an action returned it or the dispatcher made it; the text it returns
  goes out with the same status, headers and cookies; if it throws or
  returns null the bare page is sent and an error logged. **Actions still
  return `Response.notFound()` and tests still compare with its bare
  text**: only a dispatcher dresses it. Open Press's is
  `org.openpress.web.HouseNotice(templates)` (wiring component
  `houseNotice`), template `site/notice.html` (values `status` as text,
  `title`, `sentence` written with `$!{...}`; `noindex`; a 404 adds how to
  go on: sign in, the first page, the search). `HouseNotice.write(
  directory)` and its `main TEMPLATES DIRECTORY` write `403.html`
  ("Not Open to Readers"), `404.html` and `500.html` ("Not Answering Just
  Now"), which `install` puts in `/var/www/errors` and step 99's
  `openpress.conf` names with `ErrorDocument`: **Apache answers 500
  whenever Tomcat does not (every restart), 403 and 404 for what it keeps
  itself**. Every such page is over 512 bytes because of Internet
  Explorer 5's own error pages (from memory, not tried). `HouseStyleTest`
  has 160 pages. Step 99's check asks Apache for a 403, a 404 of its own
  and a 404 of Open Press's and looks for the banner in each.
- **Watching the press, the operator's notes and the run book** (notes
  `openpress/doc/watching.txt`, WATCH-1; `doc/operating.txt`, OPS-1;
  `doc/runbook.txt`, RUN-1; 12 December 2026; done, installed).
  **The morning report**: `/usr/local/lib/openpress/morning-report
  /etc/openpress/report` (the module's `etc/morning-report`, a shell
  script, and `etc/report.settings`, read as shell: `DATABASE`,
  `PGUSER`, `PGHOST`, `STATEMENTS`, `BACKUPS`, `HOURS`, `FULL`,
  `PROGRAMS` as lines of `Name:words in its ps line`, `TO`, `MAILER`),
  cron as root at 07:30: one letter to root (so to `/var/mail/miles`)
  every morning, subject `Open Press on HOST: all is well` or `N things
  want looking at`; first what wants looking at, then the facts under
  "The night's copy" (stale after 26 hours), "The work queue" (counts;
  each failed job; a failed job and a waiting job with attempts want
  looking at), "The record" (`work.disagreements`, **taken by `awk` out
  of the installed `works.sql`**, so that statement must stay
  parameterless and under that name), "The disks" (over 85 per cent)
  and "The programs". Status 0 once the letter is handed over. **Run it
  by hand as root to see the state of the machine.** `MorningReportTest`
  runs the script with `MAILER=cat`. Step 99's check runs it and waits
  for the letter in `/var/mail/miles`; the step removes
  `/etc/openpress/report` with the wirings. **`logcheck`** 1.1.1 with
  `mailx` (step `96-logcheck`): hourly at :02 it mails root what is new
  in `messages`, `syslog`, `auth.log`, `mail.log` and `daemon.log` and
  not passed over by `/etc/logcheck/logcheck.ignore` (the package's own
  kept as `.orig`; ours added in two parts, the press's and this
  reconstruction's, which passes over guest-run's logins and `su`; the step also sets `biff =
  no` in Postfix's `main.cf`, without which each local delivery logs a
  warning that the next letter reports).
  **So `/var/mail/miles` gains a letter most hours the machine is up,**
  and a line logged under `openpress-backup-test` or `provision: check`
  is passed over on purpose. Potato's `mktemp` has no `-d`. A failed job
  is tried again by hand: `update job set state = 'waiting', attempts =
  0, not_before = null where sequence = N` (QUEUE-1 4.10, tested in
  `ClaimerTest`). **A change to how the press is started, stopped,
  installed or watched goes into OPS-1 and RUN-1 too.** Not done: `mon`;
  a `/status` address; graphs; how long a job has waited (`job` has no
  time of putting).
- **Where the tables are made** (note `openpress/doc/tables.txt`,
  TABLES-1, 12 December 2026; done, installed). All 23 changes of the
  series `openpress` are in `openpress/src/org/openpress/tables`, with
  the class that lists them, **`org.openpress.tables.Tables`** (it was
  `org.openpress.Tables`; `changes()` and `file(Class, name)` as
  before; the web and typesetting wirings name it). **A new change is a
  file there with the next number, added at the end of the list by
  hand**; `TablesTest` fails if a change lies anywhere else in the
  source, if the list is not the directory in the order of the numbers,
  or if the numbers have a gap. No change file was altered by the move
  (and none is ever to be: SQL-6 4.1), so a database made before agrees
  with the program after. Statement files stay beside their classes;
  the libraries' series (`queue`, `web`) stay in their modules. In CVS
  the files were removed and added, so their earlier history is in the
  `Attic` of the seven old directories. Step 99's check looks for the
  class in both wirings. Finding the changes by reading the directory
  at run time was considered and left (TABLES-1, 4.3).
- **The in-character comments** (the user's ask of 12 December 2026;
  done). Twelve comments in `forge/work`, signed with lower-case
  initials and sometimes a date or time (`mm 30/1`, `mm 04.10`), stand
  beside the workarounds: `openpress/web/WEB-INF/web.xml`,
  `Uploads.java`, `iterator-sql/BUILD`, `Secret.java`, `Program.java`,
  `Typesetter.java`, `etc/typeset-as`, `Assertions.java`,
  `Condition.java`, `ibuild.py`, `decisions.sql`, `Mapper.java`. They
  say only what the notes already record. **Twelve is the number: do
  not add more, and do not name whose the initials are in any document
  of the repository.**
- **A vacuum meets whatever uses the test database in the first
  minutes after a boot.** On 12 December 2026 the provisioning test
  failed 3 of 31 checks for that alone: it boots the rebuilt machine,
  whose test database a whole build has just bloated, and its JDBC
  check made a table while the boot's vacuum ran; the database was
  wrecked ("cannot find attribute 1 of relation jdbc_check"), and the
  vacuum check and the second provisioning run failed after it.
  `provision/checks/jdbc.sh` now waits up to ten minutes until `ps ax |
  grep "[v]acuum"` finds nothing (its callers allow 900 seconds). **A
  build begun straight after a boot is the same hazard and is not
  guarded: look first.**
- **A CVS command is a connection**: two dozen `cvs remove` and `cvs
  add` one after another passed inetd's forty a minute and the pserver
  was turned off (the commits before it were complete); `kill -HUP` of
  inetd as root. Give several files to one command when there are many.
- The guest boots headless, and the whole cycle of boot, login, `su`, clean
  shutdown and monitor `quit` has been carried out several times. The serial console,
  the monitor and the forward to telnetd all work as described above. The
  forward on 8080 reaches Apache.
- The guest is shut down between sessions; stop it with `scripts/stop.sh`
  at the end of a piece of work. After an unclean stop (2 December 2026) the
  boot forced an `fsck`, which passed; the check that followed compared the
  repository with the mirror file by file, and they matched. `images/potato.qcow2` holds the work so far;
  `images/potato-base.qcow2` is still the untouched fresh install.
- Installed from potato beyond the base system: `telnetd`, `gcc` 2.95.2,
  `make` 3.79.1, `cvs` 1.10.7, `python-base` 1.5.2 and `libc6-dev`, with what
  they depend on (`cpp`, `binutils`, `perl-5.005`, `zlib1g`, and `debconf` in
  place of `debconf-tiny`). Installing `libc6-dev` moved `libc6` from
  2.1.3-19 to 2.1.3-20. Each tool has been run once in the guest.
- The base system is up to date with the archive (`apt-get upgrade` reports
  nothing to do). Keep it so: the machine's owner would have.
- Java is the Blackdown Java 2 SDK 1.2.2 RC4 (built 27 January 2000) in
  `/usr/local/jdk1.2.2`, on the `PATH` through `/etc/profile`. It is not from
  potato: `scripts/fetch-jdk.sh` records its source and checksum, and
  `docs/INSTALL-NOTES.md` its provenance. Native threads with the JIT is the
  default; `THREADS_FLAG=green` and `JAVA_COMPILER=NONE` select the others.
  All four combinations pass a short trial; none is proven under load.
- `iterator-commons` also has `com.iterator.commons.convert`: a
  `ConverterRegistry` of stateless two-way `Converter`s (String, Integer,
  Long, Boolean, BigDecimal, Date as `2000-01-31` at Greenwich, and int, long,
  boolean). Blank or missing text is an absent value (null) for every type;
  primitives refuse it. `iterator-bind` is the second module: `Binder` sets
  bean properties from named texts and returns `Refusal`s (with a `Reason`).
  Names may be paths in the JavaBeans specification's own notation
  (`author[1].surname`, zero-based; section 7.2 of version 1.01 writes
  `b.fred[3]`) through nested beans and the members of indexed properties,
  arrays and Lists, creating absent beans on the way. Introspection is
  cached per `Binder` (`PropertyTable`): measured in the guest, 2000
  bindings fell from about 40 s to under 1 s. Notes
  `doc/binding.txt` and `doc/binding-2.txt`.
- `iterator-sql` is the fourth module (imported 2 December 2026); notes
  `doc/sql.txt`, `sql-2.txt`, `sql-3.txt`. `StatementText` is a statement
  with named parameters (`:title`, or a path, `:author[1].surname`; `::`
  casts and quoted strings are left alone). `StatementFile` reads a `.sql`
  file in which `-- name: manuscript.byId` heads each statement. `Mapper`
  runs a named statement on a JDBC connection the caller owns: `update`,
  `query` (a list) and `queryOne` (one bean, null for no row, an exception
  for more than one), values read from a bean through `Binder.readText` and sent
  with `setString`, rows bound back through `Binder.bind` from `getString`,
  column `received_on` to property `receivedOn`. Its tests use the
  database `openpress_test` and make and drop their own table. The
  binder given to a `Mapper` is made with `PostgresConverters.registry()`
  (note `sql-4.txt`): booleans are `t`/`f`, and a `java.sql.Timestamp`
  property is a `datetime` column, read in PostgreSQL's ISO notation and
  written at Greenwich. 6.5 keeps a datetime to a hundredth of a second.
  On this JDK `Timestamp.getTime()` is treated as possibly whole seconds;
  the fraction is taken from `getNanos()`.
- `iterator-sql` also has transactions and connections (note
  `doc/sql-5.txt`). `ConnectionPool` is a fixed-size pool that waits when
  all its connections are lent (no waiting limit, no check of idle
  connections yet). `Database.transact(Work)` borrows a connection, gives
  the work a `DatabaseSession` (the mapper's methods without the connection),
  commits when the work returns and rolls back when it throws. JDBC's
  exceptions come out as the unchecked `DatabaseException`. A session
  remembers a failed statement: it refuses later ones, is never committed,
  and its connection is discarded. Connections rest in auto-commit, because
  otherwise the next transaction's `now` is the time of the last commit.
  `Mapper` remains usable directly with a connection.
- `iterator-queue` is the fifth module (imported 2 December 2026; note
  `doc/queue.txt`). One table, `job`, holds the jobs of every queue
  (`schema.sql` and the statement file `queue.sql` sit beside the classes;
  `JobQueue.statements()` and `JobQueue.schema()` read them).
  `JobQueue.put(session, job)` records a job in the caller's transaction.
  `Claimer` takes the unfinished job of least sequence (a job found still
  claimed is taken again), and records `done` or `failed`: a failed attempt
  waits `secondsBeforeRetry` by the database's clock, holding up the jobs
  behind it, and after `attemptsAllowed` the job stays `failed`.
  `QueueWorker` is the one thread per queue that claims, hands the job to a
  `Consumer` and polls after a pause; it has no `NOTIFY` wake-up and writes
  to a `Log` handed to it. `start()` gives it a thread of its own and
  `stop()` then waits for that thread. A worker runs as a process from a
  wiring through `com.iterator.container.Program` (the note's section 7;
  `WorkerWiringTest` holds a complete wiring); the earlier `WorkerProcess`
  was removed.
- `iterator-container` is the sixth module (imported 2 December 2026; note
  `doc/container.txt`). The wiring is an object-literal file, comments
  allowed; each member is a component: `class`, `args` (constructor
  arguments in order: text converted through `ConverterRegistry`,
  `{ ref: "name" }`, a component written in place, arrays, null),
  optionally `method` (a public static method that returns it) and
  `start`/`stop` (names of no-argument methods). Classes need know nothing
  of the container. Everything is made at construction in name order,
  dependencies first; start runs in that order and stop in reverse.
  `Program WIRING-FILE STOP-FILE` runs a wiring until the stop file
  appears, removes it and exits 0 (2: could not be made or started; 1:
  would not stop cleanly). `iterator-queue` depends on it.
  `Job.writeBody(Map)` makes the body an object literal (content type
  `text/x-object-literal`) and `Job.readBody(binder, bean)` binds it to a
  bean, returning the binder's refusals.
- `iterator-commons` also has `com.iterator.commons.literal.ObjectLiteral`
  (note `doc/literal.txt`): the guide's JavaScript object-literal notation
  with nested objects and arrays. `read` gives Maps, Lists, Strings, Longs,
  BigDecimals and Booleans and reports mistakes as `character N: ...`;
  `write` gives one ASCII line (other characters as `\uXXXX`) and refuses
  Float and Double; `texts` flattens to bind paths. No exponents, comments
  or trailing commas.
- `Mapper` can be made from several statement files (a name in two is an
  error), which is how a library's statements run in an application's
  session. `iterator-build` copies files that are not Java source from
  `src` and `test` beside the classes. In a statement file, a comment
  written above a heading belongs to the statement before it, and the 6.5
  parser refuses a comment after the closing semicolon: put comments under
  the heading.
- `iterator-commons` has `com.iterator.commons.log` (note `doc/log.txt`): a
  `Log` (name, threshold, destinations) is handed to what uses it, never
  looked up. `DailyFile` writes everything to `PROGRAM.2000-01-31.log`,
  appending, with stack traces; `Syslog` sends warnings and errors as UDP
  datagrams (facility `local0`, one ASCII line, 1024 characters at most);
  `MemoryDestination` is for tests. Step `95-syslog` makes the guest's
  `syslogd` take datagrams and keep `local0` in `/var/log/openpress.log`.
- JDK 1.2.2 has no shutdown hooks, and `SIGTERM` kills the JVM without
  running any Java. Source files in `forge/work` must be plain ASCII
  (`\uXXXX` for anything else): the guest's `javac` reads Latin-1.
- `iterator-template` is the seventh module (imported 2 December 2026; note
  `doc/template.txt`). `Templates(directory, binder).render(name, values)`
  returns a whole text or throws `TemplateException` ("template NAME, line
  N: ..."). `${paper.authors[0].surname}` is a bind path from a named
  value; in a template named `*.html` every value is escaped (`& < > " '`
  and anything outside ASCII as a numeric reference) unless written
  `$!{...}`. Directives are whole lines: `#if`/`#elseif`/`#else`/`#end`,
  `#each NAME in PATH`, `#include NAME`; conditions compare with `== != <
  > <= >=` and join with `and`, `or`, `not` and parentheses. No Java in
  templates; no inline directives (break the line inside a tag). A file is
  re-read when its time or length changes; ext2 keeps times to the second.
  `Binder.toText(value)` was added for it.
- 1.2's `javac` will not let a nested subclass call a private static
  method of its outer class by plain name; qualify it (`Condition.number`).
- `iterator-text` is the eighth module (imported 2 December 2026; note
  `doc/text.txt`, TEXT-1); it depends on `iterator-commons`. `new Markup([level])
  .toHtml(text)` makes an HTML fragment in ASCII from editorial text in mail
  conventions: blocks parted by blank lines and classed by their first
  line (heading underlined with `===` or `---`, `* `/`- ` points, `1. `
  numbered points, `>` quotation rendered recursively, indented text as
  `<pre>`, `---` rule), `*strong*` and `_emphasis_` at word boundaries
  only, bare `http`/`https`/`ftp`/`mailto` addresses as links and
  `[ADDRESS words]`. Typed HTML is always escaped; nothing is an error;
  control characters are dropped.
- `iterator-commons` has `com.iterator.commons.html.Html.escape(text,
  StringBuffer)` (note `doc/html.txt`, HTML-1), the one escaping used by
  `iterator-template` and `iterator-text`: `& < > "` as named references,
  `'` as `&#39;`, 160 and above as numeric references, control characters
  dropped except tab, LF and CR.
- `openpress` is the first module of Open Press itself (imported 2 December
  2026, vendor tag `openpress`; note `doc/works.txt`, WORK-1). Its source
  files carry "Copyright (C) 2000 Open Press" (the user's decision of
  12 December 2026; "The Open Press Project" until then). `org.openpress.work.Works(
  database, fileStore, prefix)` has `submit(Manuscript)`, `revise(handle,
  Manuscript)`, `find(handle)` and `disagreements()`. A work has a handle
  `PREFIX/0042` from creation; revisions are numbered from 1 and carry
  title, abstract, byline (names as written) and files. Tables `op_work`,
  `op_revision`, `op_byline`, `op_file`, `op_work_event` (`schema.sql`
  and `works.sql` beside the classes), joined on `work_no`. The state is
  kept twice by decision: `op_work_event` is the record and
  `op_work.state` a convenience, both written by `Works.happened` only;
  `disagreements()` is the nightly check. `org.openpress.files.FileStore`
  keeps files at `works/0042/3/paper.tex`, never overwrites, and returns
  length and SHA-1. Who did each thing and journals came with SUBMIT-1
  (below).
- PostgreSQL 6.5 traps met there: `work` and `position` are reserved words
  and cannot name a column; a subselect is not allowed in a select list; a
  rule `do instead nothing` makes the backend send no completion, so psql
  prints nothing and **the JDBC driver waits for ever**. Tables that must
  not change have rules that insert into `op_refusal`, whose CHECK
  constraint `nothing_stored_is_ever_changed` rejects everything, so an
  `UPDATE` or `DELETE` fails by name. PL/pgSQL is not installed in the
  databases.
- `com.iterator.sql.Work` (a transaction's piece of work) and
  `org.openpress.work.Work` share a simple name; `Works.java` writes the
  former in full.
- `iterator-bind` also reads: `Binder.read(bean, path)` and `readText`
  (note `doc/binding-3.txt`); reading creates nothing, and a path that
  cannot be followed is an `IllegalArgumentException`.
- Requirements for the libraries are written as RFC-style notes in the
  module (`iterator-bind/doc/binding.txt`), in period vocabulary with RFC 2119
  key words, not as Gherkin; tests cite the note's section numbers.
- `iterator-build` is the third module and builds the others. In the guest:
  `cd work && python iterator-build/build [MODULE ...]` compiles each module
  and runs its JUnit tests, dependencies first, into `~/build`; with no
  names it builds every module. A module is a directory with a `BUILD` file
  (Python; `depends = ['iterator-commons']`, and `jars = [...]` for jar
  files from outside the tree, which also reach the modules that depend on
  it). Its own tests are Python
  1.5.2 scripts run by `cd work/iterator-build && python test/run.py`
  (Python 1.5.2 has no `unittest`; `test/run.py` is a hand-written runner).
  Its note is `iterator-build/doc/build.txt`. No caching, jars or packages
  yet.
- JUnit is JUnit 2 of January 1999 in `/usr/local/junit2` (step `70-junit`,
  `scripts/fetch-junit.sh`); the surviving 3.2 of 25 January 2000 was passed
  over on purpose. Its text runner exits 0 even when tests fail and says so
  only in its output (`OK (n tests)` or `FAILURES!!!`), and its `TestCase` has
  `assert(boolean)`, not `assertTrue`. Use `junit.jar` from there; it is on no
  class path by default.
- PostgreSQL is potato's 6.5.3 (step `80-postgresql`), started at boot,
  **writing its messages to `/var/log/postgres.log`** (`PGDEBUG=0` in
  `/etc/postgresql/postmaster.init`, 11 December 2026: as packaged they go
  to the console, which here is the serial line, and a backend's lines
  about the boot's vacuum damaged a command `guest-run` was typing;
  nothing rotates the log; `provision/checks/postgres-log.sh`),
  accepting TCP (`PGALLOWTCPIP=yes`; port 5432 is not forwarded to the host)
  with `pg_hba.conf` as shipped: trust for the local socket and 127.0.0.1
  only. Encoding `SQL_ASCII`, date style ISO. The PostgreSQL user is
  `openpress` (password `password`, may create databases, not a superuser);
  the databases are `openpress` and `openpress_test`, the scratch database
  for tests. From the shell: `PGUSER=openpress PGHOST=127.0.0.1 psql -d
  openpress_test`. The superuser is the Unix user `postgres`.
- The JDBC driver is `/usr/local/lib/postgresql.jar` (step `90-pgjdbc`),
  the JDBC 2 driver built in the guest from the 6.5.3 source; class
  `postgresql.Driver`, URL `jdbc:postgresql://127.0.0.1/openpress_test`. It
  is on no class path by default. Its `executeBatch` commits regardless of
  auto-commit. `provision/checks/jdbc.sh` is the check, shared by the step
  and the provisioning test.
- Apache is potato's 1.3.9 (step `96-apache`), started at boot, answering
  on host port 8080; `ServerName openpress` was added to
  `/etc/apache/httpd.conf` (original kept as `.orig`) because the machine
  has no domain. `mod_jserv.so` is in `/usr/local/lib/apache`, taken out of
  potato's `jserv` package, which cannot be installed (it depends on a
  packaged Java and on `logrotate`).
- Tomcat is 3.0 of 15 December 1999 in `/usr/local/tomcat` (step
  `97-tomcat`, `scripts/fetch-tomcat.sh`), not from potato. It runs as the
  user `tomcat` from `/etc/init.d/tomcat` (start, stop, restart), logs to
  `/var/log/tomcat/tomcat.log`, and takes about half a minute to start.
  Apache passes `/examples` to it through `mod_jserv` in AJP 1.2 on port
  8007 (`/etc/apache/tomcat.conf`); `http://127.0.0.1:8080/examples/servlet/HelloWorldExample`
  on the host goes the whole way. Its own web server on the guest's port
  8080 and the AJP port listen on every address in the guest and are not
  forwarded. `servlet.jar` (Servlet 2.2) is `/usr/local/tomcat/lib/servlet.jar`.
  It runs with the JDK's default native threads and JIT; not tried under
  load. `provision/checks/tomcat.sh` is the check.
- `iterator-web` is the ninth module (imported 3 December 2026; note
  `doc/web.txt`, WEB-1); it depends on `iterator-container`. One servlet,
  `DispatchServlet`, makes a `Request` (identifier, method, path,
  parameters) of the engine's request; a `Dispatcher` finds the `Action` in
  a table of `Route`s (`"GET"`, `/works/:prefix/:number`; named parts become
  parameters; first match wins; 404, 405) kept in the wiring; the action
  returns a whole `Response` (`Response.html`, `text`, `xml`, `literal`,
  `notFound`, or status, type and text; it was `Reply` until the rename of
  3 December 2026), sent as UTF-8 with the identifier
  in `X-Request`. An action that throws gives a 500 page quoting the
  identifier and an error in the log. The servlet reads its wiring file
  from the init parameter `wiring` (`Container.read(File)`, added to
  `iterator-container`) and stops the components in `destroy`. Its tests
  use hand-written fakes of the Servlet 2.2 interfaces.
- `iterator-web` has sessions and forms (note `doc/web-2.txt`, WEB-2,
  3 December 2026); it now depends on `iterator-sql` too. `Request` has
  headers (any capitals) and cookies; `Response` has `withHeader`,
  `withCookie`, `withoutCookie` and `Response.redirect(address)` (302; a
  path is sent as a whole address built from the browser's `Host`).
  `request.getSession()` is null unless the browser sent the cookie
  `session` of a live session, and looks nothing up until asked;
  `beginSession()` makes one. A `Session` holds named texts (`get`, `put`,
  `remove`, `end`); the `Dispatcher` (third constructor argument, a
  `Sessions`) stores what the action did after it returns, never when it
  throws, and adds or forgets the cookie. `DatabaseSessions(database,
  idleSeconds)` keeps them in `web_session` (change 1 of series `web`,
  `DatabaseSessions.changes()`; statements `DatabaseSessions.statements()`
  for the mapper; texts as one object literal; last use written at most
  once a minute; `sweep()` for cron). Identifiers and tokens are 128 bits
  from `SecureRandom` (see `Secret` below for its seeding), asked for
  when `DatabaseSessions` is constructed. `Form(request, fields)`:
  `bind(binder, bean)` binds only the named fields, `require`, `refuse`,
  `isAcceptable`, `getTexts`/`getRefusals` (Maps, for
  `${form.texts.title}`), `getToken` (hidden field `token`, one per
  session, begins a session) and `accepted()`; a POST without the
  session's token is refused under the name `form`. `Binder.read` follows
  a path through a Map (BIND-3, 2.7), which is what lets templates read
  those Maps. A template refuses a name it was given no value for: put the
  name in with null. Tests without a database use `MemorySessions` in the
  test tree.
- **Tomcat 3.0 is also mended for AJP** (decided and done 3 December 2026;
  step `98-tomcat-mended` applies both patches, always from
  `webserver.jar.orig`). As released, `Ajp12ConnectionHandler` does not
  read the two SSL fields that `mod_jserv` 1.1 sends before the headers;
  an empty one arrives as bytes 255 255, which Tomcat took for
  end-of-request, so no header, cookie or POST body reached any servlet
  through Apache. `provision/patches/tomcat-3.0-ajp12.diff` reads them and
  leaves the loop by a labelled break, so the code after it (query cut
  from the request URI, content length and type) now runs.
  `provision/checks/tomcat-ajp.sh` proves it with Tomcat's own examples
  through the system's Apache. In the story the technical lead did this on
  Monday 31 January 2000 on Miles's word, over the architect's and
  sysadmin's objections; `provision/patches/tomcat-3.0-ajp12.mail` is the
  second message to `tomcat-dev`, a document **never to be sent**. A
  `mod_jserv` that does not send the two fields would now be misread.
  Sessions and forms were proven through Apache with this mend in a
  private engine (private Tomcat 8081 with AJP on 8017, private Apache
  8090, as `miles`).
- `iterator-web` reads forms that send files (note `doc/web-3.txt`, WEB-3,
  5 December 2026): `Uploads(directory, mostBytes)` is the wiring component
  `uploads` (or the one the servlet's parameter `uploads` names); without
  one every such form is refused with 413. Field texts become parameters
  (UTF-8, taking the place of address parameters); `request.getUpload(name)`
  gives an `Upload` (field, file name without any directory, type, length,
  `getFile()`), written as it arrives to that directory and **removed once
  the request has been answered**, so an action that keeps one copies or
  renames it. Over-long bodies are refused with 413, unreadable ones with
  400, without asking an action. **Through `mod_jserv` a body must be read
  to its end** or the answer is lost (the connection is reset and Apache
  sends a 500), so the rest is read and dropped up to four times the limit;
  past that the browser gets Apache's 500. Tried through a private Apache to
  4.9 MB of every byte value (INSTALL-NOTES, 5 December 2026). Not yet in
  any wiring.
- The 6.5 JDBC driver reports an update count of 1 for every `DELETE`
  whatever was deleted (an `UPDATE` is counted properly), so
  `Mapper.update` cannot be trusted to count deletions.
- Tomcat 3.0 faults found on 3 December 2026 by disassembling it in the
  guest (WEB-1 section 8). The pattern `/*` in `web.xml` gave a
  `NullPointerException` in `RequestMapper` on every request. **The
  guest's Tomcat is patched for this** (step `98-tomcat-mended`): the one
  class is rebuilt in the guest from the 3.0 source bundle with
  `provision/patches/tomcat-3.0-requestmapper.diff` and put into
  `/usr/local/tomcat/webserver.jar`; the released jar is
  `webserver.jar.orig`, and `/usr/local/src/tomcat-3.0-iterator` holds the
  patch, the patched source and a README. In the story the technical lead
  did this on Sunday 30 January 2000 and posted the patch to `tomcat-dev`;
  `provision/patches/tomcat-3.0-requestmapper.mail` is that message, kept
  as a document and **never to be sent**. `provision/checks/tomcat-mapping.sh`
  proves it with a private Tomcat on port 8082. Still unpatched: jars in
  `WEB-INF/lib` are never loaded (the loader looks for them in the
  application's top directory), so the JDBC driver goes on the engine's
  class path through `CLASSPATH`, which `tomcat.sh` honours. Tomcat does
  call `destroy` on `tomcat.sh stop` without logging it. `patch` 2.5 from
  potato is installed by the step.
- `iterator-build` makes a web application: a module whose `BUILD` sets
  `webapp = 'web'` gets `~/build/MODULE/webapp` (its `web` directory,
  `WEB-INF/classes` from itself and its dependencies, `WEB-INF/lib` from
  `jars`). `engine_jars` are on the class path but not copied
  (`servlet.jar`, and `postgresql.jar` because of the fault above). Tests
  are told their module's directory in the system property
  `module.directory`. Test classes still go into `WEB-INF/classes`.
- `openpress` has its first page (note `doc/pages.txt`, PAGE-1):
  `org.openpress.web.ShowWork` at `/works/PREFIX/NUMBER`, template
  `web/WEB-INF/templates/work/show.html`, `web/WEB-INF/web.xml` (one
  mapping, `/*`) naming the
  wiring `/etc/openpress/web`. It is installed (step 99, below). Who may
  see it was settled by SUBMIT-1: until published, only the submitter and
  the journal's editors; anyone else gets the 404 of a missing work.
- `iterator-sql` has `DatabaseMigrator(pool, series, SchemaChange[])` (note
  `doc/sql-6.txt`, SQL-6): `migrate()` applies the pending changes in
  order, each in one transaction with its row in the table `schema_change`
  (series, number, name, applied_at), which is locked meanwhile;
  `pending()`; `check()` fails unless program and database agree and
  changes nothing. A database ahead of the program, or a number known by
  another name, is refused. Changes are numbered from 1 without a gap;
  `SchemaChange.beside(Class, "001-works.sql")` reads one from beside the
  classes. PostgreSQL 6.5 rolls back `create table` with a failed
  transaction (tried).
- **Open Press is installed in the guest** (step `99-openpress`, decided
  3 December 2026; `docs/OPEN-PRESS.md` section 5, "Installation"). The
  application is `/usr/local/openpress/webapp`, Tomcat's root context
  (`server.xml.orig` kept); the wiring is `/etc/openpress/web` (root.tomcat,
  640, written once from the module's `etc/web` and then the machine's
  own); the file store `/var/lib/openpress/store` and the log
  `/var/log/openpress/web.DATE.log` belong to `tomcat`; the database is
  `openpress`, its tables made by the migrator (`openpress`'s
  `schema.sql` is now `001-works.sql`, listed by `Tables.changes()`; the
  wiring's `migrator` component checks them at start, and `install` runs
  `java com.iterator.container.Command /etc/openpress/web migrator
  migrate`, the one-shot command added to `iterator-container`).
  `/etc/init.d/tomcat` exports `CLASSPATH=/usr/local/lib/postgresql.jar`.
- Apache hands Tomcat every address that is not a file under `/var/www`
  (`/etc/apache/openpress.conf`): `mod_rewrite` rewrites it under
  `/openpress` with `[PT]`, `ApJServMount /openpress /root` takes it, and
  `mod_jserv` sends Tomcat the original address. `/examples/`, `/icons/`,
  `/cgi-bin/`, `/doc/` and `/~user` are left to Apache. This needs
  `mod_jserv` loaded before `mod_rewrite`, so the step moved `Include
  /etc/apache/tomcat.conf` up to just before `LoadModule rewrite_module`
  in `httpd.conf`. The site root `/` is Open Press's home page; `/index.html` is still Debian's. A Debian package is to
  follow later, and with it Tomcat 3.1 as a recorded departure.
- `Command` does not stop the components it made, so PostgreSQL logs
  "unexpected EOF on client connection" after each use of it.
- `com.iterator.commons.secret.Secret` (note `doc/secret.txt`, SECRET-1):
  `next()` is 128 random bits as 32 hex digits, `ready()` seeds the
  generator **from `/dev/urandom`** (4 December 2026; 40 bytes handed to
  `new SecureRandom(seed)`, about 90 ms). **Never let this JDK seed a
  `SecureRandom` itself** (`new SecureRandom()` with no seed): Sun's seed
  generator takes 12 seconds and, with native threads, sometimes never
  returns; that hang, in a test and probably in the installer's JVMs, was
  what cut off two provisioning replays, `sha1(text)` is the digest by which a secret is kept; moved
  from `iterator-web` on 3 December 2026. `iterator-queue`'s table is now
  change 1 of series `queue` (`JobQueue.changes()`; `schema.sql` is gone).
- **Accounts and registration** (note `openpress/doc/accounts.txt`,
  ACCOUNT-1, 3 December 2026; package `org.openpress.account`). A
  **person** (`op_person`) is not an **account** (`op_account`, at most one
  per person, found by `address_key`, the address in small letters). A
  **registration** (`op_registration`) is one asking: name, address,
  password digest and the SHA-1 of its own token; **the person and account
  are made only when its token is confirmed**, with the name and password
  of that registration, so nobody can set an account's password by
  registering someone else's address after them. `Accounts(database,
  secondsToConfirm)`: `objections(Registration)` (field to words; the one
  place the rules are), `register` (stores, and puts a job on queue `mail`
  in the same transaction: `{ message: "registration", to, name, token }`,
  or `{ message: "already-registered", to }` with nothing stored when the
  address has an account; the caller cannot tell which), `confirm(token)`
  (null when unknown, used or over three days old) and `find(address)`.
  `Password.digest`/`matches`: `sha1$1000$SALT$DIGEST`, salted SHA-1 of a
  thousand rounds, about 13 ms in the guest; tried by the rounds written
  in the stored text. Account history is `op_account_event`, state
  `active`. Roles are deliberately not there yet. Tables are change
  `002-accounts.sql`; `org.openpress.tables.Tables.changes()` lists the
  changes (`Works.changes()` is gone; **every change is in
  `src/org/openpress/tables`**, the bullet "Where the tables are made"). Pages: `Register` at `/register`
  (GET and POST), `ShowPage` at `/register/sent`, `Confirm` at
  `/confirm/:token` (a GET that changes state, once; 404 when unusable).
  The letter is sent by the mail worker (below).
- PostgreSQL 6.5 cuts the implicit sequence name of a `serial` column at
  31 characters (`op_registrati_registration__seq`); long table names get
  an explicit sequence instead.
- The installed Open Press has all of this (step `99-openpress`): the
  wiring has sessions, accounts, three migrators (`migrator`,
  `webMigrator`, `queueMigrator`; `install` runs each through `Command`)
  and the routes; `install` leaves an existing `/etc/openpress/web` alone
  and says when it differs from the module's, and the provisioning step
  removes it first because this machine has no changes of its own.
  `cron` is installed (step `85-cron`; the base install had none) and
  `/etc/cron.d/openpress`, from the module's `etc/cron`, sweeps ended
  sessions at 04:23 as `tomcat`, logging to `/var/log/openpress/cron.log`.
  Cron's reports go to root, whose mail is `miles`'s. The database `openpress`
  holds one account made in the trial of 3 December 2026 (Ada Lovelace,
  `Ada.Lovelace@example.ac.uk`, password `analytical engine`).
- **Postfix is installed and can send nothing** (step `86-postfix`,
  4 December 2026; potato's snapshot 0.0.19991231pl11-2). `master.cf` has
  no SMTP client line and it MUST NOT be put back; `default_transport =
  kept` pipes every message for an outside address to
  `/usr/local/sbin/keep-mail`, which appends it to `/var/mail/kept` (600,
  user `mail`; read it as root); the SMTP server listens on 127.0.0.1:25
  only; root's mail goes to `/var/mail/miles`. The machine's mail name is
  `openpress.example.org`. Hand a message over with `/usr/sbin/sendmail -f
  SENDER RECIPIENT` (any user may) or by SMTP to 127.0.0.1.
  `provision/checks/postfix.sh` is the check; address test mail to names
  under `.invalid` or `example.*`. Never install the package any other way
  than the step does: its postinst configures SMTP delivery and starts it.
  `su tomcat -c` runs nothing (shell `/bin/false`); use `-s /bin/sh`.
- **Readers' requirements** (decided 4 December 2026; guide section 10):
  every letter must read properly in **Pine** (Oxford's standard mail
  program: plain text, lines to 72, a link alone on a line of at most 76,
  the plainest character set that fits); every page on which something is
  read must be readable in **Lynx** (registration and submission may demand
  Netscape or IE); pages conform to **WCAG 1.0 Double-A** (priority 1 and 2
  checkpoints); the house style is a white minimalism after Google.
  Colours are the designer's palette brought to the 216 browser-safe
  colours (decided 5 December 2026; STYLE-1 7.2): `#333333` words on
  `#FFFFFF`, links `#0066CC`, visited `#663399`, the press's name
  `#990000`, refusals `#CC0000`, small print `#666600`; `#3399FF` and
  `#FFFF66` for ornament only. Words in Georgia (Times), headings bold
  Verdana (Lucida Sans), 100% size, line height 1.5 (STYLE-1 7.5); the
  logo, a tree in a circle, is still being drawn.
- **The house style** (note `openpress/doc/style.txt`, STYLE-1, 4 December
  2026): every page is valid HTML 4.01 Strict with `lang="en"`, no markup
  for appearance, no layout tables, one `h1` whose words are the title
  (`... - Open Press`), labels by `for`/`id` before their fields, refusals
  as `<strong class="refusal">`, and includes `site/head.html`,
  `site/banner.html` and `site/foot.html`. The one style sheet is
  `openpress/static/style/openpress.css` (CSS 1, Netscape-4-safe);
  `install` copies `static/` under `/var/www`, where Apache serves it
  (`AddType text/css .css` in `openpress.conf`: potato's `mime.types` has
  no css). `HouseStyleTest` renders all ten pages and runs `nsgmls -s` and
  `lynx -dump` on each: **a new page must be added to it**. Step
  `88-readers` installs `lynx` 2.8.3, `sp` (nsgmls), `sgml-data` and `mutt`
  from potato; potato has no Pine. Over telnet `TERM` is `network`; set
  `TERM=vt100` for Lynx or mutt. `/` is now the home page (`home.html`).
  Never seen in a real Netscape 4 or IE 5.
- **Reading the guest's mail from the host**: `scripts/guest-mail` lists
  `/var/mail/kept`, `scripts/guest-mail last` (or a number) prints a
  message decoded (`tests/guest-mail.test.sh`). Open Press in a host
  browser is `http://127.0.0.1:8080/`, the forward that was always there.
- `iterator-mail` is the tenth module (imported 4 December 2026; note
  `doc/mail.txt`, MAIL-1); it depends on nothing. `Mailbox(name, address)`,
  `Message(from, to, subject, text)` with `written()` (the RFC 822 and MIME
  form: headers From, To, Subject, MIME-Version, Content-Type,
  Content-Transfer-Encoding; Date and Message-Id left to the relay), the
  interface `Mailer.send(Message)` (unchecked `MailException`) and
  `SmtpMailer(host, port, greeting, secondsToWait)`, a small SMTP client of
  our own, one connection a message. The text, each name and the subject
  are each written in the smallest of US-ASCII, ISO-8859-1 and UTF-8 that
  holds them (128 to 159 count as outside Latin-1); ASCII with lines to 76
  goes as `7bit`, anything else quoted-printable; names and subjects as
  RFC 2047 Q-encoded words. A control character in a name or subject
  becomes a space, so a line break cannot begin a header. Tests use
  `FakeRelay` (test tree), a scripted SMTP server on a port of its own.
- **Open Press sends its letters** (note `openpress/doc/letters.txt`,
  LETTER-1). `org.openpress.mail.Letters(templates, mailer, fromName,
  fromAddress, site)` is the `Consumer` of queue `mail`: the job's
  `message` names the kind (small letters, digits, hyphens), the template
  `mail/KIND.txt` under `web/WEB-INF/templates` holds the words (first
  line `Subject: ...`, an empty line, the text; given `letter`, the job,
  and `site`), and the result goes to the mailer. Anything wrong throws and
  the job fails. The worker is a process of its own:
  `/etc/init.d/openpress-mail` (from the module's `etc/mail.init`; start
  91, stop 09) runs `Program /etc/openpress/mail
  /var/run/openpress/mail.stop` as `tomcat`, logging to
  `/var/log/openpress/mail.DATE.log` and `mail.out`; five attempts ten
  minutes apart. Letters are from `press@openpress.example.org` (alias to
  root, so to `miles`) and their links begin `http://127.0.0.1:8080`, set
  in the wiring. Step `99-openpress` removes both wirings before
  installing; its check (run as root) puts an `already-registered` job on
  the queue and finds the letter in `/var/mail/kept`. Tokens appear in
  `/var/mail/kept` and in done rows of `job`; nothing removes either.
  The database `openpress` holds a second trial account (Grace Hopper,
  `Grace.Hopper@example.invalid`, password `eleven point eight inches`
  since the reset trial of 4 December 2026).
- **Signing in** (note `openpress/doc/sign-in.txt`, ACCOUNT-2, 4 December
  2026). `SignIns(database, failuresAllowed, secondsCounted).attempt(
  address, password)` gives an `Attempt` (`isAccepted`, `getAccount`,
  `isRefusedForNow`). Every attempt is a row of `op_sign_in_attempt`
  (change `003-sign-in.sql`), **by the address typed, not by account**, so
  that "too many attempts" says nothing of whether an account exists:
  five failures in fifteen minutes with none accepted since refuse the
  address for now, and attempts made meanwhile are neither tried nor
  recorded. An address without an account still costs a digest
  (`Password.matchesNone`). Pages: `SignIn` at `/sign-in` (on success
  `request.renewSession()`, added to `iterator-web` as WEB-2 4.13, and
  the session text `account` = the account number), `ShowAccount` at
  `/account` (302 to `/sign-in` for a stranger), `SignOut` at `/sign-out`
  (POST with the form token). `SignedIn.account(request, accounts)` reads
  the account afresh each request. `Accounts.numbered(n)` and
  `person(account)` were added. A page that requires being signed in
  calls `SignedIn.signInFirst(request, path)`, which keeps the path in the
  session text `then`; `SignIn` reads it before renewing the session and
  follows it only if it begins with one `/` (SUBMIT-1, 4.1).
- **A forgotten password** (note `openpress/doc/forgotten.txt`, ACCOUNT-3,
  4 December 2026). `Resets(database, secondsToUse, lettersAllowed,
  secondsCounted)`: `ask(address)` stores a row of `op_password_reset`
  (change `004-password-reset.sql`; only the token's SHA-1) and queues
  the letter `password-reset` (`to`, `name`, `token`), or does nothing
  for an address without an active account or already sent three
  letters in a day; `isUsable(token)`; `objections(password, again)`
  (`Accounts.passwordObjections`, where the password rule now lives);
  `use(token, password)` sets the password, records `password-changed`
  in the account's history and spends every other reset of the account
  (null for an unusable token, `IllegalArgumentException` for a bad
  password, which leaves the reset usable). A link lasts 24 hours.
  Pages: `Forgotten` at `/forgotten`, `/forgotten/sent`, `Reset` at
  `/reset/:reset` (the route part is not called `token`, which is the
  form's own field; 404 page when unusable), `/reset/done` (its route
  must stand before `/reset/:reset`). **A session carries a mark of the
  password it signed in with** (`SignedIn.signIn`, session text
  `password` = SHA-1 of the stored digest), and `SignedIn.account`
  believes no session whose mark differs: a changed password signs
  everybody out. Using a reset signs nobody in. A form token cannot be
  sent twice: fetch the form again before each POST when scripting.
  The build stops at the first failing test class, so later classes'
  failures are not seen in that run. Not done: the sign-in refusal is
  not lifted by a reset; no letter says the password was changed; the
  link is in Apache's access log.
- **Journals and submission** (note `openpress/doc/submission.txt`,
  SUBMIT-1, 5 December 2026; package `org.openpress.journal`). Change
  `005-journals.sql`: `op_journal` (code, title), `op_journal_editor`,
  `op_submission` (work, journal, submitter; never changed), and
  `op_work_event.person_no` (who made it happen; null before). `Journals`:
  `found(code, title)` and `appoint(code, address)`, run from the shell by
  `Command`, which now passes the texts after the method's name as String
  arguments (CONTAINER 6.5): as root, `su tomcat -s /bin/sh -c "java
  -classpath /usr/local/openpress/webapp/WEB-INF/classes:/usr/local/lib/postgresql.jar
  com.iterator.container.Command /etc/openpress/web journals found stubbs
  'The Stubbs Review'"` (mind the quoting). `Submissions.submit(account,
  code, manuscript)` stores the work (`Works.submit(session, manuscript,
  personNo)`, in the caller's transaction), the submission, and queues
  `submission-received` to the submitter and `submission-arrived` to each
  editor; `maySee(account, work)`; `ofPerson`; `ofWork`. Pages: `Submit` at
  `/submit` (GET, POST multipart; journal, title, abstract, byline one
  author a line, `paper` .tex with `\documentclass` or `\documentstyle`,
  `bibliography` .bib, `figure1`-`figure3` .eps/.ps; files keep their names,
  which must be file-store names and differ); `ShowWork` now only for the
  submitter and editors; `/account` lists one's submissions; the banner
  has "Submit a paper". Uploads go to `/var/lib/openpress/uploads` (700,
  `tomcat`), ten million bytes a request. `HouseStyleTest` has 19 pages.
  Only LaTeX: SGML (ISO 12083) was cut from 1.0.0 on 12 December 2026. A comment under a statement's
  heading must not contain an apostrophe: `StatementText` takes it for a
  quoted string and leaves the parameters after it unreplaced.
- **The installed database holds the first journal and paper** (5 December
  2026): The Stubbs Review (`stubbs`), whose editor is Miles McCarthy
  (`Miles.McCarthy@example.ac.uk`, password `the speculative public`), and
  his paper "The Speculative Public: Who Bought Railway Shares in 1845?",
  `1999.1/0001`, submitted through Apache from the host. Its files are
  `openpress/test/org/openpress/web/stubbs` (`manias.tex`, `manias.bib`,
  `mania.eps`), which `SubmitTest` also sends; they are the case for the
  TeX slice.
- **Typesetting** (note `openpress/doc/typesetting.txt`, TYPESET-1,
  5 December 2026; package `org.openpress.typeset`). Step `89-tex`
  installs potato's teTeX 1.0 (`tetex-bin`, `tetex-base`, `tetex-extra`),
  GNU `gs` 5.10 with `gsfonts`, and `sudo` 1.6.2. Every submission queues
  `{ work: "1999.1/0001", revision: 1 }` on queue `typeset` (in the
  submission's transaction); `Typesettings.queue(handle, revision)` does it
  from the shell through `Command` (`typesettings queue 1999.1/0001 1`
  with the web wiring). `Typesetter` (the consumer) copies the revision
  into `/var/lib/openpress/typesetting/N`, makes each `.eps`/`.ps` a PDF
  with `epstopdf`, runs `pdflatex` in batch mode with a graphics rule
  given before `\input PAPER` (`Typesetter.RULES`: a figure ending `.eps`
  is read from `BASE.pdf`), `bibtex` when the `.aux` has `\bibdata`, and
  pdfLaTeX again while the log says `Rerun` (five runs at most). Success
  is the last run ending 0 with a PDF without `/Type3`; otherwise the
  typesetting fails with a one-sentence reason and the job is still
  done; only faults of ours throw. It keeps `typeset/N/typeset.log` (the
  programs' words plus pdfLaTeX's last log) and `typeset/N/PAPER.pdf` in the
  store, and a row of `op_typesetting` (change `006-typesetting.sql`, never
  changed). **pdfTeX makes the PDF**, not dvips and Ghostscript: GNU gs
  5.10 makes every Type 1 font a Type 3 font. pdfTeX 0.14 has no
  `-jobname` and judges an image by its ending. Fonts in T1 encoding (EC)
  are METAFONT-only and fail. `epstopdf` exits 0 even when Ghostscript
  fails; look for `Error` in its output. **The programs run as the user
  `typeset`** through `sudo -u typeset /usr/local/lib/openpress/typeset-as
  DIR SECONDS PROGRAM ARGS` (from the module's `etc/typeset-as`; only
  pdflatex, bibtex, epstopdf; `env -i` with `openin_any=p openout_any=p
  shell_escape=f`; a watcher kills the program after SECONDS and the script
  exits 124), because TeX and Ghostscript (even `-dSAFER`) read any file.
  `/var/lib/openpress/typesetting` is `tomcat.typeset` 2770, the worker
  runs with `umask 002`, and the store is 700. The worker is
  `/etc/init.d/openpress-typeset` with wiring `/etc/openpress/typeset`
  (120 seconds a program), logging `typeset.DATE.log`/`typeset.out`. Tests
  run `etc/typeset-as` with `/bin/sh` as `miles`. `sudo` asks for a
  password on the terminal, not standard input: use `-S` in a check of a
  refusal. Pages: the work page shows the latest typesetting of its latest
  revision (the proof, its pages, the log; or the reason; or "waiting"),
  and `ShowTypeset` at `/works/PREFIX/NUMBER/typeset/N/NAME` sends
  `PAPER.pdf` or `typeset.log` as files to the submitter and editors only.
  Miles's paper is typesetting 1 in the installed database.
- **The editors' list** (note `openpress/doc/editors.txt`, EDITOR-1,
  6 December 2026): `ShowSubmissions` at `/journals/:journal/submissions`
  lists `Submissions.toJournal(journalNo)` (latest first, with the latest
  revision's title and number) with each line's latest typesetting, for the
  journal's editors only (404 otherwise, also for an unknown code). The
  template is `journal/submissions.html`. `/account` lists
  `Journals.editedBy(personNo)` under "Journals you edit". `ShowAccount`
  now takes `journals`. `HouseStyleTest` has 23 pages.
- **The editors' list is divided by who must act** (note
  `openpress/doc/editors-2.txt`, EDITOR-2, 11 December 2026; no table or
  statement is new). `Listings(database).ofJournal(reader, journalNo)`
  (null unless the reader is one of the journal's editors) gives a
  `Listing` a paper, latest submitted first, worked out afresh each time:
  `getLiesWith()` is `editors`, `reviewers`, `author` or `nobody` and
  `getOwed()` one of `reviewers` (nobody is reviewing it), `decision`,
  `reviews`, `publication`, `release` (the author asked to withdraw),
  `correction` (one proposed waits), `revision`, `proof` (**a failed
  proof puts the paper with its author whatever else is true**) and
  `passing`; `getYetToAnswer()`, `getAgreed()`, `getReturned()` count the
  open requests of a submitted or revised paper; `isSettled()` is
  published, rejected or withdrawn (no proof on its line);
  `isRetracted()`, `isWithheld()`. **A paper of the reader's own
  (`isOwn()`) is not placed and its requests not counted.**
  `ShowSubmissions(journals, listings, accounts, templates)` puts them
  under "Waiting for the editors" (always shown), "Waiting for
  reviewers", "Waiting for their authors", "Finished" and "Your own
  papers"; the line is the template `journal/line.html`, sentences
  ("State: revised. Ready for a decision; reviews returned: 2. Proof
  typeset, 3 pages."). `Corrections.pending(session, workNo)` is now
  visible to the package. `HouseStyleTest` has 121 pages. Step 99's
  check looks for `Listings` in the wiring. **A change to the wiring is
  installed by `scripts/provision.sh`, not `forge-install`**, which
  leaves `/etc/openpress/web` as it is. Not done: how long a paper has
  lain where it lies; the author's own list on `/account` still shows no
  state. In the installed database (trial of 11 December 2026) Robert
  Kellaway has proposed a correction of `1999.1/0004` (assertion 17),
  left unanswered on purpose: it is the one paper under "Waiting for the
  editors" at `/journals/stubbs/submissions`.
- **Asking for reviews** (note `openpress/doc/review.txt`, REVIEW-1,
  6 December 2026; classes in `org.openpress.journal`). Change
  `007-reviews.sql`: `op_review_request` (work, `asked_by`, name and
  address as typed, `address_key`, the token's SHA-1, `asked_at`,
  `expires_at`, then `answer` agreed/declined, `answered_at`, `person_no`,
  `answered_as`; never deleted). `Reviews(database, secondsToAnswer)`:
  `mayAsk(account, work)` is true for **the editors of a work, who are its
  journal's editors except its submitter**; `objections(work, name,
  address)` (not the submitter's address, not one already asked and pending
  or agreed); `ask(editor, work, name, address)` queues the letter
  `review-asked` (title, authors, the abstract folded to 72, the link, the
  days); `usable(token, account)` and `answer(token, account, agree)`
  (unusable for the submitter; answered once; queues `review-agreed` or
  `review-declined` to the editor who asked); `ofWork`; `ofReviewer`.
  `ReviewRequest.getStanding()` is asked, agreed, declined or lapsed.
  **`Submissions.maySee` now also admits whoever agreed to review the
  work**, so the work page and the proof are theirs. Pages: `AskReviewers`
  at `/works/PREFIX/NUMBER/reviewers` (GET, POST; 404 to all but the
  editors of the work, and the work page links it only for them),
  `AnswerRequest` at `/review/TOKEN` (404 page when unusable, else sign in
  first and back, then two radio buttons), `/review/declined` (its route
  before `/review/:request`), and "Papers you are reviewing" on `/account`.
  `ShowWork` and `ShowAccount` take `reviews`. Thirty days to answer, in
  the wiring. A request is no event of the work and its state does not
  change: the author is shown nothing. `HouseStyleTest` has 32 pages;
  STYLE-1 5.1 now puts the label of a radio button or check box after it.
  Step 99's check asks for a review link that is none, which only an
  install with these pages answers properly.
- `StringUtil.fold(text, width)` in `iterator-commons` sets a text again
  in lines no longer than a width, paragraphs kept apart by one empty line.
- PostgreSQL 6.5 rejects a row whose CHECK constraint comes to null: write
  `check (answer is null or answer = 'agreed' ...)` for a nullable column.
- The installed database also holds the trial of review (6 December 2026).
  The names are invented. Hannah Whitcombe
  (`Hannah.Whitcombe@example.ac.uk`, password `domesday and beyond`) is the
  second editor of The Stubbs Review. She asked Dr Robert Kellaway at
  `R.J.Kellaway@example.org` to review `1999.1/0001`; he registered as
  Robert Kellaway (`Robert.Kellaway@example.ac.uk`, password `tracks across
  the midlands`) and agreed. Miles gets 404 for his own paper's reviewers.
  For `Command` as `tomcat`, give `java` by its path
  (`/usr/local/jdk1.2.2/bin/java`): that user's shell has no `PATH` to it.
- **Text is UTF-8 from the browser to the database** (6 December 2026;
  notes `iterator-sql/doc/sql-7.txt`, SQL-7, and WEB-1 3.3). The 6.5 JDBC
  driver turns Strings into bytes with the JVM's own encoding (ISO 8859-1
  here; it has no setting), so every character outside Latin-1 was stored
  as `?`. `Mapper` now sends each value as its UTF-8 bytes, one character
  a byte, and reads rows back the same way; ASCII is untouched, and a
  `Mapper` refuses to be made on a JVM whose encoding does not keep every
  byte. Plain JDBC past the mapper (`Scratch.found`, `psql`) sees the
  bytes; the database's `length()` counts bytes and `lower()` knows only
  ASCII. Servlet 2.2 has no `setCharacterEncoding`, so `DispatchServlet`
  reads each ordinary form field as UTF-8 too (multipart fields already
  were). Bytes that are no UTF-8 come out as marks, not as an error.
- **Returning a review** (note `openpress/doc/review-2.txt`, REVIEW-2,
  6 December 2026). Package `org.openpress.assertion`: an `Assertion`
  (kind, work, revision, person, `signedAs`, time, text) is kept by
  `Assertions.store(session, assertion)` / `numbered` / `text` in
  `op_assertion` and `op_assertion_text` (change `008-assertions.sql`),
  **the text in parts of 2,000 characters, because PostgreSQL 6.5 holds no
  row over about 8,000 bytes and no statement over 16,382**; neither table
  is ever changed. A review is an assertion of kind `review` plus a row of
  `op_review` (change `009-reviews-returned.sql`: request, recommendation
  accept/revise/reject, note; a unique index makes one review a request).
  In `Reviews`: `awaited(account, work)` (the agreed request no review
  answers), `reviewObjections(recommendation, report, note)` (report at
  most 40,000 characters, note 2,000), `Reviews.kept(text)` (line ends to
  LF, leading empty lines and trailing space dropped), `sign(account, work,
  recommendation, report, note)` (null when none is awaited; queues
  `review-returned` to the editor who asked, with the review's number and
  nothing of its content), `read(reader, work, n)` (**the editors of the
  work and the signer only**: not the submitter, not another reviewer),
  `returnedBy(account, work)`; `ofWork` now gives each request its
  `review`. Pages: `WriteReview` at `/works/PREFIX/NUMBER/review` (GET,
  POST; 404 unless a review is awaited of the reader, 302 to their review
  once returned; button `show` renders report and note through
  `iterator-text`'s `Markup` and stores nothing; button `sign` signs **only
  if the hidden field `shown`, the SHA-1 of what was last shown, matches
  what the form holds**, otherwise it is shown again), `ShowReview` at
  `/works/PREFIX/NUMBER/reviews/N`; the work page links both for the
  reviewer alone, and the reviewers' page links each returned review.
  `openpress` now depends on `iterator-text`. Nothing is kept of a review
  before it is signed. `HouseStyleTest` has 40 pages. Step 99's check now
  also looks for the table `op_review` and for `WriteReview` in the wiring.
  `ShowReview` alone sends a reader who is not signed in to sign in and
  back (the editor comes from a letter), whatever the address; the other
  private pages give a stranger 404. In the installed database Robert
  Kellaway's review of `1999.1/0001` is review 1 (revise), at
  `/works/1999.1/0001/reviews/1`, read by Hannah Whitcombe and by him.
- **The editors' decision** (note `openpress/doc/decision.txt`,
  DECISION-1, 6 December 2026). A decision is an assertion of kind
  `decision` (its text the editor's words to the author) plus a row of
  `op_decision` (change `010-decisions.sql`: work, revision,
  `last_request_no`, accept/revise/reject; a unique index makes **one
  decision a revision**; never changed). `Decisions(database)`:
  `isOpen(work)` (the latest revision has no decision and the work is
  neither accepted nor rejected), `objections(decision, words)` (words
  required, at most 10,000 characters), `decide(editor, work, decision,
  words)` (null unless the work is open and the account is one of the
  editors of the work; any of them decides, at any time), `mayRead`,
  `read(reader, work, n)` (**the submitter and the editors of the work
  only**, not reviewers; with `getWords()` and `getReports()`, the texts
  of the reviews signed between the decision before and this one, by
  assertion number), `ofWork`. A decision is an event and a state of the
  work through `Works.record` (the public way to `happened`): `accepted`,
  `revision asked`/`awaiting revision`, `rejected`. Letters:
  `decision-made` to the submitter (outcome and link, never the words),
  `decision-reviewer` to each reviewer whose review is new since the last
  decision, `review-not-needed` to whoever agreed or had yet to answer;
  reviewers are written to at the address asked. **A decision closes every
  request numbered up to its `last_request_no`** (not by time: 6.5's `now`
  is whole seconds); `Reviews.ask` and `decide` both hold the work
  (`Works.lock`). A closed request cannot be answered or reviewed
  (`ReviewRequest.isClosed()`), and nobody is asked while the work is not
  open (`Reviews.objections` under `form`). Pages: `DecideWork` at
  `/works/PREFIX/NUMBER/decision` (GET, POST; 404 to all but the editors of
  the work; sent on to the latest decision when not open; shown and signed
  as a review is, hidden field `shown`), `ShowDecision` at
  `/works/PREFIX/NUMBER/decisions/N` (a stranger is sent to sign in and
  back); the work page links both; `work/requests.html` is the list of
  requests shared with the reviewers' page. `ShowWork` and `AskReviewers`
  take `decisions`. `HouseStyleTest` has 47 pages. Step 99's check looks
  for the table `op_decision` and `DecideWork` in the wiring. Not done:
  the author's revised paper (a new revision leaves the state `awaiting
  revision` though the work is open again), a second round, publication.
  In the installed database Hannah Whitcombe's decision on `1999.1/0001`
  is assertion 2 (revise), at `/works/1999.1/0001/decisions/2`.
- **The revised paper** (note `openpress/doc/revision.txt`, REVISE-1,
  6 December 2026). `Revisions(database, works)`: `occasion(account,
  work)` is `decision` (the submitter, while the work is `awaiting
  revision`), `proof` (the submitter, while the work is neither accepted
  nor rejected and **the latest typesetting of its latest revision
  failed**) or null: a revised paper is taken at no other time.
  `objections(occasion, reply)` (a reply is required on `decision`, at
  most 10,000 characters; none on `proof`), `revise(author, work,
  manuscript, reply)` (null when none would be taken; stores the next
  revision through `Works.revise(session, held, manuscript, state,
  personNo)`, event `revised` by the author, **state `revised` when it
  answers a decision and unchanged when it mends a proof**; queues the
  typesetting and the letters `revision-received` to the author and
  `revision-arrived` to each editor of the work), `read(reader, work, n)`
  (the editors of the work and the author only), `ofWork`. A reply is an
  assertion of kind `reply` about the new revision plus a row of
  `op_reply` (change `011-replies.sql`: the decision answered, one reply a
  decision, never changed). Pages: `ReviseWork` at
  `/works/PREFIX/NUMBER/revision` (GET, POST multipart; 404 unless a
  revised paper would be taken from the reader; fields as submission
  without the journal, filled in from the latest revision, **every file
  sent again**; on `decision` the reply is shown first by button `show`,
  which looks at no file, and button `send` appears only then and takes
  the paper only with the reply as shown, hidden field `shown`; on `proof`
  only `send`), `ShowReply` at `/works/PREFIX/NUMBER/replies/N` (a
  stranger is sent to sign in and back). The work page lists decisions and
  replies in order (`record`) and offers the submitter the way to revise;
  so does the decision's page; the page of deciding links the reply that
  came with the revision. `ShowWork`, `ShowDecision` and `DecideWork` take
  `revisions`. `PaperForm` holds the fields and file checks shared by
  `Submit` and `ReviseWork`; `work/files.html` is the file fields. **Who
  sees a work as its reviewer is narrower** (REVISE-1, 8): whoever agreed
  to a request no decision has closed, or returned a review; someone
  released without one sees it no longer, and `/account` leaves it out.
  A closed request does not stop the same address being asked again.
  `HouseStyleTest` has 57 pages. Step 99's check looks for the table
  `op_reply` and `ReviseWork` in the wiring. Not done: a date for the
  revision, withdrawal (the second round is ROUND-1, below). In the
  installed database Miles's revised paper is revision 2 of
  `1999.1/0001` (typesetting 2), his reply is
  assertion 3 at `/works/1999.1/0001/replies/3`, and the work is
  `revised`, open for a decision.
- **The second round** (note `openpress/doc/round.txt`, ROUND-1,
  6 December 2026; no schema change). `Rounds(database).read(reader,
  work)` gives a `Round` (number, `revisionNo`, `reports` as texts,
  `reply`, `repliedAt`, `revisedAs`) for each decided round the reader may
  read: **a reviewer reads the rounds decided before the latest request by
  which they see the work** (statement `request.sighted`; the decision's
  `last_request_no` below that request's number), the editors of the work
  read every decided round, the author and everybody else none. A round is
  the reports its decision showed the author and the reply that answered
  it: no names, recommendations, notes or editor's words. Page:
  `ShowRounds` at `/works/PREFIX/NUMBER/rounds` (404 when there is nothing
  to read; template `work/rounds.html`); the work page and the page of
  writing a review link it (`hasRounds`), so `ShowWork` and `WriteReview`
  take `rounds`. `Reviews.askable(work)` lists the earlier reviewers (per
  address, the last request closed by a decision and answered by a review,
  unless that address is asked now; empty while the work is not open) and
  `askAgain(editor, work, requestNo)` asks one through `ask`; the
  reviewers' page has a form with the hidden field `again` for each. The
  letter `review-asked` now carries `revision`, `revised` (yes once the
  work has had a decision) and `returning` (yes when a review has answered
  a request to that address), whoever typed or pressed. The work page gives
  each listed revision the proof of its latest typesetting if it succeeded.
  The form of revision and the page of writing a review say who else will
  read. `HouseStyleTest` has 59 pages. Step 99's check looks for
  `ShowRounds` in the wiring. Not done: a reviewer's own earlier review
  beside the form, asking all earlier reviewers at once, what changed
  between revisions. In the installed database Kellaway was asked again
  (request 2), agreed, and returned review 4 (accept) on revision 2;
  `1999.1/0001` is open for a second decision.
- **Passing for press** (note `openpress/doc/press.txt`, PRESS-1,
  6 December 2026). Acceptance publishes nothing. `Revisions.occasion` has
  a third value, `final`: the submitter of an accepted work not yet passed
  may send the whole paper again as its **final copy**, as often as they
  like (event `revised`, state stays `accepted`, letters say final copy);
  no decision is made on it (`Decisions.finished(state)`: accepted,
  rejected, passed and published works are not open). `Passings(database)`:
  `terms()` (the terms of publication, **one text, `terms.txt` beside the
  classes**: copyright stays the authors', leave to the press to publish and
  preserve for good and not exclusively, leave to every reader to copy whole
  and attributed), `awaited(account, work)`, `typesetting(work)` (the latest
  of the latest revision), `objections(agreed)`, `pass(author, work,
  typesettingNo)` (null unless awaited and that is the current proof;
  assertion of kind `passing` **whose text is the terms as signed**, a row
  of `op_passing` naming the typesetting, change `012-passings.sql`, one a
  work, never changed; state and event `passed for press`; letter
  `passed-for-press` to each editor of the work), `read(reader, work)` (the
  signer and the editors of the work until publication), `ofWork`. Page:
  `PassForPress` at `/works/PREFIX/NUMBER/press` (GET, POST; a stranger is
  sent to sign in; the submitter's form shows proof, terms and the box
  `agreed`, with hidden `shown` = SHA-1 of the proof's number and the terms;
  once passed, the same address shows what was signed). **A label must fit
  one line of Lynx** (the house style test looks for it whole): say the long
  thing in a paragraph. `HouseStyleTest` has 66 pages. Step 99's check looks
  for the table `op_passing` and `PassForPress` in the wiring.
- **Publication** (note `openpress/doc/publication.txt`, PUBLISH-1,
  6 December 2026; classes in `org.openpress.journal`). Change
  `013-issues.sql`: `op_issue` (journal, volume, issue, year, opened at and
  by) and `op_article` (work, issue, journal, volume, `article` the number
  in the volume, revision, typesetting, published at and by); neither is
  ever changed. `Issues(database)`: `mayOpen(account, journal)` (its
  editors), `current(journalNo)` (**the open issue is the latest; there is
  no flag, and opening the next closes it**), `ofJournal` (latest first,
  each with `articles` and `open`), `numbered(code, volume, issue)`,
  `objections(journal, next, year)`, `open(editor, journal, next, year)`
  (the first is volume 1 issue 1; then `Issues.NEXT_ISSUE` or
  `NEXT_VOLUME`; the year is typed, four digits, not before the last).
  `Publications(database)`: `mayPublish(account, work)` (an editor of the
  work, state `passed for press`), `destination(work)` (the open issue or
  null), `publish(editor, work)` (null unless it may be and an issue is
  open; holds the work and the journal's row, statement `issue.hold`;
  **numbered through the volume**, the count plus one; state and event
  `published`; letter `article-published` to the submitter), `ofWork`,
  `ofIssue`. `Article.getCitation()` is `The Stubbs Review 1 (2000), no.
  3`. Pages: `OpenIssue` at `/journals/CODE/issues` (GET, POST; 404 to all
  but the journal's editors), `PublishWork` at
  `/works/PREFIX/NUMBER/publication` (GET, POST, one button; a stranger is
  sent to sign in; no button while no issue is open; once published
  everybody is sent to the work), `ShowJournal` at `/journals/CODE` and
  `ShowIssue` at `/journals/CODE/VOLUME/ISSUE` (anybody), `ShowHome` at
  `/` (lists the journals; it replaced the `ShowPage` of `home.html`).
  **A published work's page is anybody's**: `ShowWork` (which takes
  `publications`) shows the article (journal, issue, number, citation,
  handle, days received, accepted and published, the PDF, abstract, the
  terms) and, beneath it and only to those `Submissions.maySee` admits, the
  record as before (`#if privy` in `work/show.html`; nobody else is given
  its values). `ShowTypeset` (takes `publications`) sends **the passed
  proof, and nothing else, to anybody** once published; `PassForPress`
  shows the passing to anybody then. `HouseStyleTest` has 80 pages. Step
  99's check looks for the table `op_article` and `PublishWork` in the
  wiring. Not done: corrections, withdrawal, search, telling reviewers and
  other editors, a description for indexing programs.
- **The installed database holds the first article** (trial of 6 December
  2026). Hannah Whitcombe accepted `1999.1/0001` (decision, assertion 5);
  Miles McCarthy sent a final copy (revision 3, typesetting 3) and passed
  its proof for press (assertion 6); Whitcombe opened volume 1, issue 1
  (2000) of The Stubbs Review and published it: The Stubbs Review 1 (2000),
  no. 1, public at `http://127.0.0.1:8080/works/1999.1/0001`, the journal
  at `/journals/stubbs`, the issue at `/journals/stubbs/1/1`, the PDF at
  `/works/1999.1/0001/typeset/3/manias.pdf`.
- **Corrections** (note `openpress/doc/correction.txt`, CORRECT-1,
  10 December 2026; classes in `org.openpress.journal`). A published
  article is never altered; a correction is an assertion of kind
  `correction` published beside it. Change `014-corrections.sql`:
  `op_correction` (assertion, work) and `op_correction_outcome`
  (assertion, work, `published` with its `number` or `declined` with the
  editor's `reason`, who answered and when); neither is ever changed, and
  a correction's standing (proposed, published, declined) is read from its
  outcome. `Corrections(database)`: `mayPropose(account, work)` (the
  submitter of a published work), `mayPublish` (an editor of the work),
  `pending(work)` (**one proposal of the author's waits at a time**),
  `objections(words)` (required, at most 10,000 characters),
  `propose(author, work, words)` (letter `correction-proposed` to each
  editor of the work), `publish(editor, work, assertionNo)` (numbered from
  1 per article while the work is held; event `corrected`, state stays
  `published`; letter `correction-published`), `answerObjections(answer,
  reason)` and `decline(editor, work, assertionNo, reason)` (reason
  required, at most 2,000; letter `correction-declined`, without the
  words), `correct(editor, work, words)` (an editor's own, published as it
  is signed, the author told), `read(reader, work, n)` (anybody once
  published; else the author and the editors of the work), `published(
  workNo)` (with words, by number) and `ofWork(reader, work)`.
  `Article.getCorrections()` is how many are published. Pages:
  `ProposeCorrection` at `/works/PREFIX/NUMBER/correction` (GET, POST; 404
  to all but the author and the editors of the work; shown then signed,
  hidden `shown`; the author's goes to the editors, an editor's is
  published at once), `ShowCorrection` at
  `/works/PREFIX/NUMBER/corrections/N` (N the assertion's number; anybody
  once published; otherwise a stranger is sent to sign in; an editor of the
  work gets the form `answer` publish/decline with `reason`). The article's
  page says at its head that it has been corrected and gives each published
  correction in full; its record lists every correction for the author and
  the editors of the work only; the issue marks a corrected article.
  `ShowWork` takes `corrections` after `publications`. `HouseStyleTest` has
  96 pages. Step 99's check looks for the table `op_correction_outcome`
  and `ProposeCorrection` in the wiring.
- **Withdrawal before publication** (note `openpress/doc/withdrawal.txt`,
  WITHDRAW-1, 10 December 2026; classes in `org.openpress.journal`). A
  withdrawal is an assertion of kind `withdrawal` about the latest
  revision (its text what the author wrote to the editors, at most 2,000
  characters) plus a row of `op_withdrawal` with its `effect`, `withdrawn`
  or `asked`; a release is a row of `op_release` (change
  `015-withdrawals.sql`; one of each a work, never changed).
  `Withdrawals(database)`: `occasion(account, work)` is `withdraw` (the
  submitter, while the work is submitted, awaiting revision, revised or
  accepted), `ask` (the submitter, once it is passed for press and has
  not asked) or null; `objections(occasion, agreed, words)` (the box
  `agreed` must be `yes`; words required only to ask); `withdraw(author,
  work, words)` (on `withdraw`: event and state `withdrawn`, letters
  `paper-withdrawn` to each editor of the work and `review-withdrawn` to
  each request no decision had closed; on `ask`: no event, letter
  `withdrawal-asked` to each editor of the work); `mayRelease(account,
  work)` and `release(editor, work)` (an editor of the work, only after
  the author asked; state `withdrawn`, letter `paper-released`);
  `read(reader, work)` (the author and the editors of the work).
  `Withdrawal.getStanding()` is `withdrawn` or `asked`. **A withdrawn
  work is finished** (`Decisions.finished`) **and its requests for review
  are closed**: five statements of `reviews.sql` ask whether the work's
  history has the event `withdrawn` as well as whether a decision closed
  the request. An editor who publishes instead has answered by doing so.
  Page: `WithdrawWork(works, submissions, withdrawals, accounts,
  templates)` at `/works/PREFIX/NUMBER/withdrawal` (GET, POST; a stranger
  is sent to sign in; the form `work/withdraw.html` for the author while
  there is an occasion; afterwards `work/withdrawn.html` for the author
  and the editors of the work, with the one-button form of release).
  `ShowWork` takes `withdrawals` after `corrections`, `PublishWork` after
  `passings` (its page says when the author has asked). `HouseStyleTest`
  has 108 pages. Step 99's check looks for the table `op_withdrawal` and
  `WithdrawWork` in the wiring. Not done: the lists do not show a paper's
  state; a withdrawal cannot be taken back.
- **Retraction** (note `openpress/doc/retraction.txt`, RETRACT-1,
  10 December 2026; classes in `org.openpress.journal`). A retraction is
  an assertion of kind `retraction` about the published revision (its
  text the notice, at most 10,000 characters) plus a row of
  `op_retraction` (change `016-retractions.sql`; one a work, never
  changed). **The state stays `published`** and the event is `retracted`:
  whether an article is retracted is read from the table
  (`Article.isRetracted()`, set in `Publications.withAuthors`).
  `Retractions(database)`: `mayRetract(account, work)` (an editor of the
  work, published, not yet retracted), `objections(words)`,
  `retract(editor, work, words)` (null unless they may; letter
  `article-retracted` to the author, `yours: "yes"`, and to each other
  editor of the work, `yours: "no"`, with the signer as `editor`),
  `ofWork(workNo)` (with the notice, for anybody). The author cannot
  retract. Page: `RetractArticle(works, retractions, publications,
  accounts, templates)` at `/works/PREFIX/NUMBER/retraction` (GET, POST):
  the form `work/retract.html` for the editors of the work until it is
  retracted (404 to anybody else), shown then signed with hidden `shown`;
  afterwards the notice `work/retraction.html` for anybody. The article's
  page has "Retracted: " before the title in `<title>` and `<h1>`, a
  strong sentence at its head and the notice in full under
  `<a name="retraction">` above the corrections; the PDF is still sent;
  the issue marks it; corrections can still be made. `ShowWork` takes
  `retractions` after `withdrawals`. `HouseStyleTest` has 116 pages. Step
  99's check looks for the table `op_retraction` and `RetractArticle` in
  the wiring.
- **Withholding by the press** (note `openpress/doc/withholding.txt`,
  WITHHOLD-1, 10 December 2026). The press, **from the shell only**, stops
  sending the text of a published article when the law requires it: as
  root, `su tomcat -s /bin/sh -c "/usr/local/jdk1.2.2/bin/java -classpath
  /usr/local/openpress/webapp/WEB-INF/classes:/usr/local/lib/postgresql.jar
  com.iterator.container.Command /etc/openpress/web withholdings withhold
  1999.1/0004 'The statement ...'"`. `Withholdings(database)`:
  `withhold(handle, statement)` (refused with words for the shell, as an
  `IllegalArgumentException`: no such work, not published, withheld
  already, no statement, over 2,000 characters; else a row of
  `op_withholding`, change `017-withholdings.sql`, one a work, never
  changed; event `withheld` **with no person** through the new
  `Works.record(session, work, event, state)`; state stays `published`;
  letter `article-withheld` to the author and each editor of the work,
  `yours` as for a retraction) and `ofWork(workNo)`. It is not an
  assertion: nobody signs it. `Article.isWithheld()`. **The text is the
  abstract and everything typeset**: `ShowTypeset` (takes `withholdings`
  after `publications`) answers every address of a withheld work, for
  anybody, the log included, with a redirect to the article's page;
  `ShowWork` (takes `withholdings` after `retractions`) gives the press's
  statement in place of the abstract and the PDF, drops the sentences
  about the PDF and the invitation to copy, and offers the record no
  proofs; the issue says "Its text is withheld." Citation, handle, dates,
  terms, corrections and retraction stay, and nothing is deleted. There
  is no way through the program to send a text again. **Term 5 of
  `terms.txt` now reads "is not altered, and is not taken away unless the
  law requires it. A correction, or a notice that its editors retract
  it, is published beside it"** (the retraction clause by the user's
  decision of 10 December 2026); passings signed before keep the old
  words.
  `HouseStyleTest` has 119 pages. Step 99's check looks for the table
  `op_withholding` and `Withholdings` in the wiring.
- **Search** (note `openpress/doc/search.txt`, SEARCH-1, 11 December
  2026; package `org.openpress.search`). Step `96-htdig` installs
  potato's ht://Dig 3.1.5 and `htdig-doc` (its maintainer script asks a
  question that `apt-get` cannot answer: the step finishes it with `echo
  n | dpkg --configure htdig`, runs `/usr/sbin/htdigconfig` and removes
  the sample `/var/www/search.html`; `provision/checks/htdig.sh` digs two
  pages of `~miles/public_html` and pins how 3.1.5 writes its answers).
  The module's `install` makes `/etc/htdig/htdig.conf` Open Press's
  (`etc/htdig.conf`; the package's kept as `.orig`; `locale: en_GB` so
  that Latin-1 letters belong to their words) and puts `etc/search/*.txt`
  in `/etc/openpress/search`: templates that make `htsearch` print
  `matches N`, `page N`, `pages N`, `match ADDRESS TITLE EXCERPT` (each
  written with `$%(...)`, words found between `{{{` and `}}}`) and `end`.
  `Finder(command, secondsToWait).find(words, page)` runs
  `/usr/lib/cgi-bin/htsearch 'words=...&page=N'` **as a program, never
  through a shell**, and gives a `Found` (total, page, pages, `Match`es
  with `path`, `title`, `excerptHtml`); a `SearchException` when the
  program cannot be run, overruns or prints what cannot be read. Page:
  `Search(finder, templates, log)` at `/search` (GET; parameters `words`,
  at most 200 characters, and `page`; 503 and a warning in the log when
  the engine does not answer); template `search/search.html`; the banner
  links it. **The banner and foot stand between `<!--htdig_noindex-->`
  marks**; `static/robots.txt` names the forms; `work/passed.html`,
  `correction.html` and `retraction.html` carry `<meta name="robots"
  content="noindex">`. Apache refuses `/cgi-bin/htsearch`
  (`openpress.conf`, written by step 99). The dig is the package's
  `/etc/cron.daily/htdig` (`rundig -a`, as root, into
  `/var/spool/htdig`); **this machine is off at night, so run
  `/usr/bin/rundig -a` as root after publishing in a trial**. **The index
  is a night behind, also for a text the press withholds** (the user's
  decision). ht://Dig 3.1 keeps one byte a character: letters beyond
  ISO 8859-1 are damaged in the search's titles and excerpts. Tests use
  `test/org/openpress/search/htsearch.sh` in the place of `htsearch`
  (`FinderTest.program()`). `HouseStyleTest` has 126 pages. Step 99's
  check digs, searches through Apache and expects 403 from the CGI. Not
  done: the text of the PDFs, fields, a description for other robots.
- **Citations** (decided 11 December 2026; guide section 8). A
  **reference** is an entry of the BibTeX file a revision came with, kept
  as written; a **citation** is a link between two works held here and
  exists only where a reference has the field `handle`; there is one
  kind, cites. Built in three notes, all done: CITE-1 (the article's own
  entry), CITE-2 (the reference list of a revision, on the article's
  page and as `references.bib`), CITE-3 (citations by handle and "cited
  by"). **CITE-1** (note `openpress/doc/citation.txt`;
  package `org.openpress.citation`): `ArticleEntry.of(article)` is the
  `@article` entry of a published article (key the handle; `author` from
  `Article.getNames()`, the byline's names in order, which
  `Publications` now fills; a name with a comma or an "and" in braces of
  its own; `title` in a second pair of braces; `number` the article's
  number in its volume; `note` "Handle ...", begun "Retracted." when it
  is; `handle`). `Tex.of(text)` writes plain text as TeX: TeX's own
  characters as commands, **braces as `\textbraceleft{}` because BibTeX
  counts a brace even after a backslash**, ISO 8859-1's accented letters
  as `{\'e}`, dashes and turned quotes; anything else is left. Page:
  `ShowBibtex(works, publications)` at
  `/works/PREFIX/NUMBER/article.bib`, `text/plain`, anybody once
  published, 404 before; the article's page links it. Step 99's check
  looks for `ShowBibtex` in the wiring. `ArticleEntryTest` runs the
  guest's `bibtex` on an entry. **`PublicationPagesTest` is full at 16
  tests** (an eighteenth ran out of `-Xmx128m`): put new page tests in a
  class of their own with a small fixture, as `ShowBibtexTest` does.
- **CITE-2: the references of a paper** (note
  `openpress/doc/citation-2.txt`, 11 December 2026; done, installed).
  `BibtexFile.read(text)` (never throws; `getEntries()`, `entry(key)`
  without regard to capitals, `getFaults()` as `line N: ...`; `@string`,
  the months, `#`, `@comment`, `@preamble`; no `crossref`),
  `BibtexEntry(kind, key)` with `put`, `get`, `getNames()` and
  `written()` (which `ArticleEntry` uses), and `Tex.plain(tex)`, TeX to
  the plain text a reader would see. `References.bibdata(aux)`,
  `cited(aux, texts)`, `faults(names, texts)` and `read(text)` (a list
  of `Reference`: `getKey()`, `getHtml()` the reference in words,
  escaped, and `getHandle()`). **After a proof is made the typesetter
  keeps the entries the paper cites** (from the `.aux` file, in order of
  first citation, `*` for all) as `typeset/N/references.bib` in the
  store, nothing in the database; faults of the BibTeX files go at the
  end of `typeset.log` under "---- Open Press, reading the references
  of the paper ----" and never fail a typesetting (BibTeX's own errors
  already do: only what it merely warns of reaches our reader). Files
  are read and written as ISO 8859-1. `Works.getStore()` is new;
  `Typesettings.referencesFile(n)` (null if none) and `references(n)`.
  The page of a published article has "References" (an `<ol>`, after the
  abstract) and links `ShowReferences(works, publications, withholdings,
  typesettings)` at `/works/PREFIX/NUMBER/references.bib` (`text/plain`;
  404 before publication or without a file); **a withheld article shows
  no list and the address redirects to its page**. Articles typeset
  before have none. Step 99's check looks for `ShowReferences` in the
  wiring. JUnit 2 has no `assertNull`: write `assert(x == null)`.
- **CITE-3: citations between works held here** (note
  `openpress/doc/citation-3.txt`, 11 December 2026; done, installed).
  `Typesettings.record` records, in its own transaction, each handle the
  kept references name (`Citations.record(session, n, references)`;
  table `op_cited_handle`: `typesetting_no`, `place` from 1, `handle`;
  change `018-citations.sql`; never changed; written
  whether or not the press holds such a work). `Reference.getHandle()`
  is the field out of TeX and trimmed, null when empty. **A citation is
  not stored**: `Citations(database).citedBy(workNo)` gives a `Citation`
  (`citingWorkNo`, `citedWorkNo`, `publishedAt`) for each published
  article whose **passed** typesetting names the work's handle, the work
  itself and withheld articles left out, first published first
  (statement `citation.ofCited` in `citations.sql`, which both wirings
  list: the typesetter's too). `ShowWork` takes `citations` after
  `withholdings`: the article's page has "Cited by" (`<a
  name="cited-by">`, between `<!--htdig_noindex-->` marks, a retracted
  citing article marked; shown also on a withheld article), and in
  "References" a reference whose handle names another *published*
  article here is followed by "Published here as HANDLE". `Scratch`
  drops the table; **a new table must be added to `Scratch`'s list** or
  every test after the first fails at `setUp`. `HouseStyleTest` has 129
  pages and expects three pairs of marks on a page with "Cited by".
  Step 99's check looks for the table and for `Citations` in both
  wirings. Not done: handles of typesettings made before (so
  `1999.1/0005` is not under "Cited by" on `1999.1/0001`); telling an
  author that a handle of our prefix names no work.
- **Persons and the authors of published articles** (decided
  11 December 2026, guide section 4 "Person" and section 8 "Persons";
  note `openpress/doc/identity.txt`, IDENT-1; package
  `org.openpress.identity`; done, installed). A **person** is the record
  the press keeps (`op_person`), with or without an account; an
  **attribution** is a name at a place in the byline of the published
  revision; an **identification** says which person an attribution is.
  Change `019-identity.sql`: `op_identification`
  (work, revision, place, `person_no` null for nobody, `made_by`,
  `made_at`; never changed, **the latest for a place stands**) and
  `op_person_handle` (**a handle is given at the first identification**,
  never changed). `Identities(database, prefix)`, the prefix for people
  being `1999.2` in the wiring and not that of the works:
  `mayIdentify(account, work)` (an editor of the work, once published),
  `attributions(work)` (`Attribution`: place, name, affiliation,
  `personNo`, `personName`, `handle`), `objections(work, place, who,
  handle, name)` and `identify(editor, work, place, who, handle, name)`
  with `who` one of `SUBMITTER`, `HANDLE`, `NEW` (a new person, name at
  most 200 characters) and `NOBODY`; refused: an unknown handle, the same
  person at two places of one byline, what already stands. It queues the
  letter `person-identified` when the person has an account and is not
  the editor. `person(handle)` (a `PersonRecord`) and `articlesOf(person)`.
  It is **not an assertion**. Pages: `IdentifyAuthors(works, submissions,
  identities, accounts, templates)` at `/works/PREFIX/NUMBER/authors`
  (GET, POST; 404 to all but the editors of a published work; one form an
  author, fields `place`, `who`, `handle`, `name`; template
  `work/authors.html`), `ShowPerson(identities, templates)` at
  `/people/PREFIX/NUMBER` (anybody; **404 for a person identified in no
  published article**; `person/show.html`; indexed by the search).
  `ShowWork` takes `identities` after `citations`: the byline links an
  identified name, as written, to its person, and the record offers the
  editors of the work "Say who its authors are". `Reviews.mayAsk`,
  `Publications.ofWork` and `Submissions.ofWork` with a session are now
  public. `HouseStyleTest` has 134 pages. Step 99's check looks for the
  table `op_identification` and `IdentifyAuthors` in the wiring.
- **Proposals, claims, objections and the claim of a record** (decided
  11 December 2026 on our recommendation in all four questions; note
  `openpress/doc/identity-2.txt`, IDENT-2; done, installed). **`Identities`
  is still the one component the pages are given**; the work is in
  `Proposals`, `Claims`, `Objections` and `Records`, classes of the
  package with static methods that take the caller's transaction, and
  every statement is in `identities.sql`. Changes
  `020-proposals-claims.sql`, `021-objections.sql`,
  `022-same-person.sql`; none of their tables is ever changed.
  *Proposals* (3): `mayPropose(account, work)` (the submitter, while the
  work is accepted, passed for press or published), `proposed(work)`
  (the byline of the **latest** revision, each `Attribution` with
  `getProposal()`), `proposalObjections`, `propose(submitter, work, place,
  who, handle, name)` (table `op_proposal`, latest of a place of a
  revision stands; **not carried to a final copy**; identifies nobody,
  nobody is written to). `IdentifyAuthors` serves the submitter
  `work/propose.html` at the same address `/works/PREFIX/NUMBER/authors`,
  and sets the editors' form to the proposal. *Claims* (4):
  `claimObjection(account, work, place)` (null if they may: the name
  stands with nobody, no claim waits on it, theirs was not declined
  before, they are not at another name of the article), `claim(account,
  work, place)` (tables `op_claim`, `op_claim_outcome`; letter
  `claim-made` to each editor of the work); the editor answers through
  `identify`: **`who` = `Identities.CLAIMANT` confirms, nobody or anybody
  else declines** (so `nobody` is allowed where nobody stands if a claim
  waits); letter `claim-answered`, and a confirmed claimant gets no
  `person-identified`. Page `ClaimAuthorship(works, identities, accounts,
  templates)` at `/works/PREFIX/NUMBER/claim` (a stranger is sent to sign
  in); the article's page leads there while a name stands with nobody.
  *Objections* (5): `mayNotObject(account, work, place)`,
  `wordsObjections`, `object(account, work, place, words)` (words
  optional, at most 1,000 characters; tables `op_objection`,
  `op_objection_outcome`; letter `identification-objected`, without the
  words), `objectionAt(work, place)`, `upholdObjections`, `uphold(editor,
  work, place, reason)`. **An objection without an answer suspends the
  identification**: `Attribution.isShown()` is false (the byline does
  not link) and `identification.articles` leaves the article out; any
  later identification of the place sets it aside; an upheld one is
  shown again and cannot be objected to again. Letter
  `objection-answered` (the reason folded to 72). Page
  `ObjectToAuthorship` at `/works/PREFIX/NUMBER/authors/PLACE/objection`,
  which the letter `person-identified` (now with `place`) and the claim
  page give; the editors' form has `who` = `uphold` with `reason` while
  one waits. *Records* (6): `record(handle)` is **the record a handle
  was given to**, `person(handle)` **the one person it now leads to**
  (`PersonRecord.getOtherHandles()`); `isUnclaimed(record)`,
  `recordClaimObjection`, `claimRecord(account, record)`,
  `mayAnswerRecordClaim` (an editor of any work the record stands
  identified in, not the claimant), `confirmationObjection`,
  `answerRecordClaim(editor, record, confirm)`. Confirming states
  that the two are one person (in `op_sameness` since IDENT-3): **every
  look-up of a person goes through `Records.canonical`**, so attributions, `byHandle`, the
  person's page and the check of one person twice in a byline all see
  the one person, by the earliest handle. Page `ClaimRecord(identities,
  accounts, templates)` at `/people/PREFIX/NUMBER/claim` (claimant and
  answering editor at one address; letters `record-claimed`,
  `record-claim-answered`); `ShowPerson` redirects a later handle to the
  earliest and says where an unclaimed record is claimed.
  `Journals.editors(session, journalNo)` is public and
  `submission.ofWork` now selects the latest revision's number
  (`Works.lock` gives a work **without its revisions**). The tests of
  identity extend `IdentityCase`. `HouseStyleTest` has 147 pages. Step
  99's check looks for the tables `op_claim` and `op_objection` and
  the three pages in the wiring. Not done: inviting
  an author by letter; taking a claim back; two editors answering one
  claim of a record at once (the second gets a 500 from the unique
  index). **IDENT-3 (below) replaced `op_same_person` and changed who may
  claim a record.**
- **Records that are one person, and that are not** (decided 12 December
  2026 on our recommendation in all four questions; note
  `openpress/doc/identity-3.txt`, IDENT-3; done, installed). Sameness is
  a **statement between two records** (`op_sameness`: `one_no`,
  `other_no`, ground `claim`, `holder`, `editor` or `press`, `claim_no`,
  `made_by` null for the press) and a statement of difference
  (`op_difference`) names the statement it takes back; change
  `023-sameness.sql` carried `op_same_person` across and dropped it;
  neither table is ever changed. `Records.members(session, personNo
  [, without])` follows the standing statements from record to record in
  Java (6.5 has no query that follows a chain), `Records.canonical` heads
  the person by **the record with an account whose handle is earliest,
  else the earliest handle** (`PersonRecord.getOtherNames()`,
  `getOtherHandles()`, `getMembers()`, `isOf(personNo)`;
  `Attribution.isOf`). **An identification is stored against the record
  named**, and read as the person that record now is, so parting gives
  each record back what was said of it. `Identities`: `sameness(record)`
  (a `Sameness` each, with both names and handles and `madeByName`),
  `maySeeSameness`, `mayJoin(editor, record)` (no account among its
  records, and the editor edits a work one of them stands in),
  `joinObjection(editor, record, handle)` (the other must have no account
  either and stand in a work this editor edits; never two authors of one
  article), `join(editor, record, handle)`, `mayPart(account,
  statementNo)` (ground `editor`: an editor of a work of each part;
  `claim`: an editor of a work of the claimed record's part, not the
  claimant; `holder`: either holder; `press`: nobody), `part(account,
  statementNo)`. **A record that has an account may now be claimed** by
  the holder of another account (`claimRecord`; refused only "This record
  is yours already." and for two authors of one article); the letter
  `record-claimed` goes to the record's holder (`yours: "yes"`), **only
  that holder answers**, no editor, and the statement has the ground
  `holder`; both accounts stay in use and **the rules of who may act on a
  paper do not see through the join** (accepted knowingly). The press,
  from the shell: `... com.iterator.container.Command /etc/openpress/web
  identities join 1999.2/0003 1999.2/0005` and `identities part H1 H2`
  (a standing statement directly between those two records), refusals as
  words on the shell; **nothing refuses the press two records that both
  have accounts, by the user's decision of 12 December 2026** (IDENT-3,
  6.4): a shell command for whoever administers the machine is a sharp
  tool and gets no guard against a wrong argument; that holds for the
  press's other shell commands too. Letters
  `records-joined` (the press only) and `records-parted` to the holders
  of accounts among the records, not to whoever did it;
  `record-claim-answered` carries `by` (`holder` or `editors`). Pages:
  `SamePerson(identities, accounts, templates)` at
  `/people/PREFIX/NUMBER/same` (GET, POST; field `handle` to join, hidden
  `statement` to part; for the editors of any work the records stand in
  and the holders among them; a stranger is sent to sign in; 404
  otherwise; template `person/same.html`, not indexed); the editors'
  page of authors links it; `person/show.html` has "Also recorded as
  NAME." and, for a record with an account, where the holder of another
  account says so; `ClaimRecord` gives the template `held`. Tests:
  `SamenessTest` and `SamePersonPagesTest` (both on `IdentityCase`, whose
  `accounts` and `journals` are now fields). `HouseStyleTest` has 151
  pages. Step 99's check looks for the table `op_sameness` and
  `SamePerson` in the wiring. Not done: the press naming a record that
  has no handle; closing one of two accounts; an objection by a person
  without an account; finding likely pairs.
- In the installed database (trial of IDENT-3, 12 December 2026):
  Whitcombe identified the authors of `1999.1/0006` and `1999.1/0004`
  anew as "R. J. Kellaway" (`1999.2/0005`) and "Robert Kellaway of
  Oxford" (`1999.2/0006`), **which set aside Kellaway's upheld
  objection on `1999.1/0004`**; she joined the two and Miles McCarthy
  parted them (statement 2); the press joined each to Kellaway
  (statements 3 and 4), so `/people/1999.2/0005` and `/0006` redirect to
  `/people/1999.2/0003`. Statement 5, the press joining Kellaway and
  Hopper, was a mistake of the trial and is taken back. A second account
  of Grace Hopper's, "Grace M. Hopper" (`G.M.Hopper@example.org`,
  password `the first compiler`), claimed her record and she confirmed
  (statement 6, ground `holder`); it has no handle of its own.
- In the installed database (trials of IDENT-2, 11 December 2026): Robert
  Kellaway's proposal of himself stands on `1999.1/0006`; his objection
  to being the author of the retracted `1999.1/0004` was upheld by Hannah
  Whitcombe with a reason, so it cannot be made again; Miles McCarthy
  objected to `1999.1/0001`, was set aside, claimed the name and was
  confirmed; Whitcombe made a second record of the author of
  `1999.1/0005`, "G. M. Hopper", `1999.2/0004`, which Grace Hopper
  claimed and Whitcombe confirmed, so **`/people/1999.2/0004` redirects
  to `/people/1999.2/0002`** (statement 1 of `op_sameness`, ground
  `claim`).
- After a provisioning replay step 99's check has once failed with
  "guest-run: su did not give a root shell" though the installation was
  good (11 December 2026, not looked into): run the check again by
  itself before believing it.
- In the installed database (trial of 11 December 2026) Hannah Whitcombe
  identified the authors of all four articles: Miles McCarthy is
  `1999.2/0001` (`1999.1/0001`), Grace Hopper `1999.2/0002`
  (`1999.1/0005`), Robert Kellaway `1999.2/0003` (`1999.1/0006` and the
  retracted `1999.1/0004`), at `/people/1999.2/0001` and so on.
- In the installed database (second trial of 11 December 2026)
  `1999.1/0006` is The Stubbs Review 1 (2000), no. 4: "Scrip and
  Signature: A Reply on the Share Lists of 1845" by Robert Kellaway,
  accepted by Hannah Whitcombe (assertion 20), typesetting 8, citing
  `1999.1/0005` and `1999.1/0001` by handle; both list it under "Cited
  by".
- In the installed database (trial of 11 December 2026) `1999.1/0005`
  is The Stubbs Review 1 (2000), no. 3: "Counting the Subscribers: A
  Note on the Railway Share Lists of 1845" by Grace Hopper, accepted by
  Hannah Whitcombe (assertion 18), typesetting 7, with five references,
  the first of them `1999.1/0001` by its handle.
- In the installed database (trial of 10 December 2026) Robert Kellaway
  has two withdrawn papers: `1999.1/0002`, which he withdrew himself
  after Grace Hopper (`Grace.Hopper@example.invalid`) had agreed to
  review it, and `1999.1/0003`, passed for press, asked for and released
  by Hannah Whitcombe. His third, `1999.1/0004`, is The Stubbs Review 1
  (2000), no. 2: published, retracted by Whitcombe (at
  `/works/1999.1/0004/retraction`), and its text withheld by the press
  from the shell. The first article is untouched by these trials.
- In the installed database (trial of 10 December 2026) `1999.1/0001` has
  three corrections by assertion number: 7, proposed by Miles McCarthy and
  declined by Hannah Whitcombe; 8, his, published as correction 1; 9, hers
  for the editors, correction 2.
- PostgreSQL 6.5 keeps each CHECK constraint in one row of its catalogue:
  a long one fails with "Tuple is too big" when the table is made; write
  several small ones. A unique index admits any number of rows whose
  indexed column is null. 6.5's `psql` runs only the last of several `-c`
  options; use `-f`.
- **Never drop `openpress_test` while a vacuum is running on it**: look
  with `ps ax | grep "[v]acuum"` first. Dropped during the boot's vacuum
  (`/etc/rc2.d/S92openpress-vacuum`, up to five minutes after boot), a
  backend died and the database was left listed without its directory;
  dropping and creating it again mended that. **A vacuum beside a
  running test wrecks the database**: on 10 December 2026 cron's hourly
  vacuum (minute 37) met a test's `create table`, `pg_relcheck` lost a
  table's constraints ("RelCheckFetch: 2 record not found"), and every
  later test failed until the database was recreated. The cron line was
  removed that day by decision (step `87-vacuum` now takes
  `/etc/cron.d/openpress-vacuum` away and its check requires it gone);
  only the boot's vacuum remains. Never vacuum `openpress_test` while a
  build runs, and do not run `provision.sh` during one (its check of
  step 87 vacuums).
- `iterator-build` runs each test class with `-Xmx128m` (BUILD 3.3,
  6 December 2026): JUnit 2 keeps every test object of a class, with what
  its `setUp` made, until the class is done, about 2 MB a test in
  `openpress`'s page tests, and a class of seventeen ran out of the default
  heap. A whole build is now 107 test classes and takes about 48 minutes
  (2944 and 2880 seconds on 12 December 2026).
  **`Scratch.database()` now makes its `Database` once a test** (11
  December 2026): it used to read every statement file again at each
  call, about fifteen times a page test, which is very probably what the
  128 MB and the "full at 16 tests" below were really about; with it,
  classes of 17 and 18 page tests pass under `-Xmx32m`. Neither limit has
  been measured again.
- A session of many builds bloats `openpress_test` by about 45 MB a build
  (measured 6 December 2026), and 6.5's vacuum does not shrink the
  catalogue's indexes: recreate it when test classes take over half a
  minute each. Not automated: drop and create it before each full build,
  which is now the only thing that keeps it small while the machine is up.
- `iterator-web` sends files (note `doc/web-4.txt`, WEB-4):
  `Response.file(type, file)` (no text; `getFile()`), sent a piece at a
  time with no character set, though Tomcat 3.0 adds `charset=iso-8859-1`
  on the way.
- The CVS repository exists in `/var/lib/cvs`, owned by `miles`, served by
  pserver through inetd (provisioning step `60-cvs`). `forge-push`, `forge-mirror`, `forge-attach` and `forge-cvs` work and are tested
  (`tests/forge.test.sh`).
- **Name new files to `cvs add` one by one, and look at `forge-cvs -n -q
  update` for `?` lines after every commit.** The host's shell is zsh,
  which does not split `$NEW` into words: on 10 December 2026 an add of
  eleven files failed that way, the commit went ahead with only the
  changed files, and the repository held a state that did not build until
  a second commit a minute later (INSTALL-NOTES).
- The host's `cvs` 1.12.13 works against the guest's 1.10.7 pserver: login,
  checkout, import, commit, status and log have all been run. The password
  file is `forge/.cvspass` (ignored by git), not `~/.cvspass`, by decision:
  CVS configuration stays inside this project, and `scripts/forge-cvs` is
  the way in.
- `iterator-commons` is the first module in CVS (imported 2 December 2026,
  vendor tag `iterator`, release tag `start`). It holds `StringUtil.split`
  and the conversion package. Source files carry the GPL notice with
  "Copyright (C) 2000 Iterator Ltd."; `COPYING` is the guest's own copy of
  the GPL.
- `docs/OPEN-PRESS.md` section 6 records what potato offers of each
  component, and section 16 what remains to verify. `docs/INSTALL-NOTES.md`
  records what happened in each session.
- The guest's `/etc/lilo.conf` has `append="console=tty0 console=ttyS0,9600"`
  (the original is kept as `/etc/lilo.conf.orig`). Kernel messages go to the
  screen and the serial line; `/dev/console`, and so the output of the boot
  and shutdown scripts, is the serial line only. The screen shows kernel
  messages and the `tty1` login.
- `scripts/provision.sh` replays everything done to the guest since the
  base install, from the numbered steps in `provision/`. **Every further
  change to the guest's system goes in as a new step there**, with a check
  and an idempotent apply, never as a one-off command; `tests/provision.test.sh`
  proves the whole chain from `potato-base.qcow2` (62 minutes on
  19 December 2026, 48 of them the build). A step that brings a file into
  the guest from outside puts `$(cat provision/fetch.sh)` in front of its
  script and uses `fetch URL FILE`, which tries five times, half a minute
  apart (`tests/provision-fetch.test.sh`, which needs a running guest);
  what `apt-get` fetches is not tried again.
  **Run it only on a working copy that builds, and leave `forge/work`
  alone until it reports**: step 99 builds Open Press from it. When the
  first pass fails at step 99, five more checks fail after it for that
  reason alone (INSTALL-NOTES, 11 December 2026). README.md is written for a
  newcomer to the repository and leaves the fiction out; keep it so.
- To bring a file into the guest, serve it from the host with
  `python3 -m http.server PORT --bind 127.0.0.1` and fetch it in the guest
  from `http://10.0.2.2:PORT/` with Python's `urllib.urlretrieve`.
