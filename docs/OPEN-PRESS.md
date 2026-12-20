# A guide to Open Press 1.0.0

This guide describes the system being rebuilt: what it is for, what version
1.0.0 contains, how it is put together, and the period constraints it must
respect. It is written from the present day. Anything marked **(proposed)** is
a suggestion that has not been agreed; the last section lists open questions
and facts still to be checked.

## 1. What Open Press is

Open Press is a platform for publishing scholarly journals on the web, free to
read and free to publish in. It takes a manuscript from submission through peer
review to a typeset, permanently identified article in a journal issue.

Open Press comes from a story of the author's, which is not in this
repository. In the story it is written between July 1998 and December 1999
by a history postgraduate at Oxford and released as version 1.0.0 in January
2000, on general-purpose libraries from Iterator, a small company of
engineers. None of that happened. There was no such release in 2000, and the
company is invented; the people named or described in these documents as
building it are invented. The software is real: it was written in December
2026, for a machine of January 2000, under rules that keep it to what existed
by then.

Version 1.0.0 is a demonstration that the model works. It is deliberately
narrow: it does the editorial and publishing core properly and leaves almost
everything else for later.

## 2. Principles

1. **Unfashionable but sound.** Linux, Apache, Java servlets, PostgreSQL. No
   EJB, no CORBA, no application server, no commercial database, no message
   broker.
2. **The database is the one thing that cannot be undone.** Code can be rolled
   back; a schema change cannot. The schema is conservative and everything
   else is replaceable.
3. **Nothing is overwritten.** Published material is stored as immutable
   revisions. A correction is never an edit: before publication it is a new
   revision, and after publication it is a signed statement published
   beside the article, whose text and PDF stay as they were.
4. **Readable with the eyes.** Anything stored or sent between parts of the
   system is text that a person can inspect with `psql`, `grep` or an editor.
5. **Every choice has a 1999 reason.** Where the design avoids something that
   later proved a mistake, the justification given is one that was available
   at the time.
6. **Free software.** GNU GPL, version 2 or later, throughout.

## 3. Scope of 1.0.0

**In:**

- Accounts: registration, sign-in, password reset.
- Journals, volumes, issues and articles.
- Submission of manuscripts in LaTeX.
- Editorial workflow and peer review, with notification by mail.
- Typesetting to PDF through TeX.
- Publication and delivery of articles on the web.
- Search.
- Permanent identifiers (handles).
- Person identity and a minimal, largely manual identity claim.
- Citations stored as typed links between works; BibTeX export.

**Out, by decision:**

| Not in 1.0.0 | Why |
|---|---|
| Journal customisation, theming, skinning | Later release |
| Newsletters, news pages, feeds | Later release |
| RIS / EndNote export | Later release; BibTeX first |
| Word submission | Later release |
| Citation graph visualisation | Later release |
| Harvesting interface | The Santa Fe Convention is published in February 2000 |
| arXiv integration | Later release |
| Conference and event management | A separate product |
| A PDF library | TeX does the typesetting |
| A message broker (JMS) | See section 9 |
| CrossRef and DOIs | Refused on principle at this date |
| Video | Never |
| Full Unicode support | A known failing of 1.0.0, fixed later |
| Full text of articles in HTML | Release 1.1, as soon after 1.0.0 as it can follow (section 14) |
| Submission in SGML (ISO 12083) | Cut on 12 December 2026 from the first scope: the DTD is not in the distribution, none of the authors the press knows writes it, and it would be a second path through typesetting. A later release may take a markup format for articles |
| Administration through pages: admitting or migrating a journal, appointing editors, the acts of the press | Later release. In 1.0.0 the editor-in-chief decides and the system administrator does it from the shell (section 16, question 2) |
| Processing replies to the press's mail; a mailbox of the press in the program | Later release, with administration. Mail is outgoing only |
| PostScript beside PDF | Not until the load on the work queue is understood: it would double the typesetting |

## 4. The domain

Four kinds of thing carry the meaning of the system.

- **Work.** A piece of scholarship. A work has a sequence of revisions, each
  immutable once stored. Its progress from preprint to version of record is a
  change of state on the same work, not a copy. Manuscript files and typeset
  output live on the file store; the database holds their paths and hashes.
- **Person.** A stable identity for a human being, separate from any account
  and from the various ways a name is written. A person may claim authorship
  of works; in 1.0.0 claims are checked by hand.
  An **account** is how one person signs in (a mail address and a password)
  and a person has at most one; a **registration** is one request for an
  account, and the person and account come into being only when the address
  is confirmed (decided 3 December 2026; `openpress/doc/accounts.txt`).
  Decided 11 December 2026 (the user's; built as notes IDENT-1 and
  IDENT-2, section 8, "Persons"): a
  person is a **record the press keeps** of a human being, in the sense of
  a library's authority file, and may exist without an account. A name at
  a place in a byline is an **attribution**, part of an immutable revision;
  an **identification** is the statement, made by someone at a time, that
  an attribution refers to a person; a **claim** is the identification a
  person makes of themselves. The purpose is a durable record of who wrote
  what, over which collaboration and citation can later be worked out, so
  identity is concerned above all with *published* works, and a person has
  a public page listing them. In 1.0.0 persons are identified **only in
  the bylines of articles held here**, not among the authors of references.
  A person without an account is made **by an editor when publishing or
  afterwards, on what the submitter proposed**; an unidentified name stays
  a name. A person's identifier is **a handle under a second prefix, for
  people only**: people are a different kind of thing from works and have
  a naming authority of their own, which a body other than this press
  could one day run. It names the press's record of the person.
- **Assertion.** A signed, citable statement by a person about a work or a
  revision: a review or a comment.
- **Citation.** A typed link from one work to another, stored in adjacency
  tables.

Around these sits the publication structure: a **journal** has volumes and
**issues**, and an **article** is a work published in an issue. Issues add
little online, but editorial boards and citation practice require them.

## 5. Architecture

A request travels:

```
browser -> Apache 1.3 -> mod_jserv (AJPv12) -> Tomcat 3.0
        -> base servlet (assigns a request identifier)
        -> iterator-web dispatch -> domain code -> iterator-sql -> PostgreSQL
```

Apache serves static files and typeset articles directly from the file store.
Anything slow or liable to fail (typesetting, mail, image conversion) is not
done during a request. It is recorded in a work table and done afterwards by
the queue consumers (section 9).

Sessions are kept in the database, so the web tier holds no state and any web
server can answer any request.

### Installation (decided 3 December 2026)

Open Press is installed on a server by a deliberate step, not served from a
developer's build area: the built web application is copied to
`/usr/local/openpress`, its wiring is `/etc/openpress/web`, the file store
is under `/var/lib/openpress` and the logs under `/var/log/openpress`. A
Debian package is to follow later. When it does, the locally mended Tomcat
3.0 (section 16) will be given up for the earliest Tomcat release that has
`SimpleMapper`, which is 3.1 of April 2000; that will be a recorded
departure from the January 2000 rule, standing in for the story's
assumption that the technical lead's patch was taken upstream.

Open Press answers at the root of the site: `/works/1999.1/0042`, with no
prefix naming the software, because an address that is cited must outlive
the program behind it. Apache keeps serving files itself and hands the rest
to Tomcat by a `mod_rewrite` rule, not by one `ApJServMount` per top-level
path: the engineers insisted, over the recommendation for explicit mounts.
Potato's Apache 1.3.9 ships `mod_rewrite.so` and loads it by default. The
rule rewrites every address that is not a file under the document root (and
not one of Apache's own aliases) onto the mounted prefix `/openpress` with
the `PT` flag; `mod_jserv` then sends Tomcat the address as the browser
gave it, not the rewritten one. This works only when `mod_rewrite` has its
turn before `mod_jserv`, which in Apache 1.3 means `mod_jserv` is loaded
first. Neither the load-order dependence nor `mod_jserv`'s use of the
original address was found documented; both were established by trial in
the guest. Anything Apache is later to serve through an `Alias`, such as
typeset articles from the file store, needs its own exclusion in the rule.

The tables are made and altered by numbered change files applied by
`com.iterator.sql.DatabaseMigrator`, which records each in the table
`schema_change` (note SQL-6 in `iterator-sql`). In the story it is a tool
the technical lead wrote in his own time and brought into `iterator-sql`.

### Server roles

In the story the system runs on ten machines in half a rack in London. Here one
virtual machine plays every role. The roles are still worth keeping distinct in
configuration **(proposed)**.

| Role | Function |
|---|---|
| `gate` | Packet filter (ipchains), router, primary DNS |
| `www1`, `www2` | Apache and Tomcat |
| `db1` | PostgreSQL |
| `db2` | Standby restored nightly from `pg_dump`; tape |
| `files` | File store: manuscripts, typeset output, static content |
| `work` | Queue consumers and nightly jobs |
| `mx` | Mail, handle server, secondary DNS |
| `forge` | CVS, builds, package repository, documentation |

## 6. Software

The first table gives the versions of the story's January 2000 installation
beside what the guest's package archive actually offers. The archive is
potato 2.2r7; everything in the "potato offers" column was read from it with
`apt-cache` in the guest on 1 December 2026. "Installed" means installed in
the guest and run there at least once.

| Component | In the story | Potato offers | State |
|---|---|---|---|
| Debian GNU/Linux | 2.2 "potato", kernel 2.2, glibc 2.1 | Kernel 2.2.19-compact (built 9 June 2001), `libc6` 2.1.3-20 | Installed |
| Java | Blackdown Java 2 SDK 1.2.2, a release candidate; needs glibc 2.1.2 or later | No Java 2 at all. `jdk1.1` 1.1.8v1-3 in non-free (JDK 1.1); `kaffe` 1.0.5e; `jikes` 1.10; `gcj` 2.95.2; `guavac` 1.2 | Installed from outside potato: Blackdown 1.2.2 RC4, built 27 January 2000, in `/usr/local/jdk1.2.2` |
| Servlet container | Tomcat 3.0 (Servlet 2.2, JSP 1.1) | No Tomcat. `jserv` 1.1-3 in contrib, a Servlet 2.0 engine, which contains `/usr/lib/apache/1.3/mod_jserv.so` | Installed from outside potato: Tomcat 3.0 of 15 December 1999, in `/usr/local/tomcat` |
| Web server | Apache 1.3, connected by mod_jserv | `apache` 1.3.9-14.1, `apache-dev` 1.3.9-14.1; mod_jserv as above | Installed: `apache` 1.3.9-14.1; `mod_jserv.so` taken out of the `jserv` package, which cannot itself be installed |
| Database | PostgreSQL 6.5.3 | `postgresql` 6.5.3-27, `postgresql-client`, `postgresql-dev`; `libpgjava` 6.5.3-2 in contrib (a JDBC 1 driver, already built with JDK 1.1) | Installed: `postgresql` 6.5.3-27, accepting TCP; the JDBC 2 driver built from the 6.5.3 source as `/usr/local/lib/postgresql.jar` |
| Scripting | Python 1.5.2 | `python-base` 1.5.2-10potato11. There is no package called `python` | Installed |
| Scripting | Perl 5.005 | `perl-5.005` 5.005.03-7.1. The package called `perl` is an empty 5.004 placeholder | Installed |
| Typesetting | teTeX with pdfTeX and dvips | `tetex-base` 1.0-10, `tetex-bin` 1.0.6-7 (has `pdftex`, `pdflatex`, `dvips`, `bibtex`), `tetex-extra` 1.0-10 | Installed (step `89-tex`) |
| PostScript | GNU Ghostscript, not Aladdin | `gs` 5.10-10.1 (GNU); `gs-aladdin` 5.50-8 in non-free | `gs` and `gsfonts` installed (step `89-tex`) |
| Images | ImageMagick | `imagemagick` 4.2.8-9 | Not installed |
| Search | ht://Dig 3.1 | `htdig` 3.1.5-2.0potato.1 (upstream's release of 25 February 2000; January's was 3.1.4), `htdig-doc` | Installed (step `96-htdig`) |
| Mail | Postfix | `postfix` 0.0.19991231pl11-2, the snapshot of 31 December 1999. Potato's usual mail system, `exim` 3.12, is not installed either | Installed (step `86-postfix`), unable to send to another machine: mail for an outside address is kept in `/var/mail/kept` |
| Version control | CVS 1.10 | `cvs` 1.10.7-9 | Installed; no repository yet |
| C compiler and make | not stated | `gcc` 2.95.2-13.1, `binutils` 2.9.5.0.37-1, `make` 3.79.1-1.potato.1, `libc6-dev` 2.1.3-20 | Installed |
| SGML parser | `nsgmls` | `sp` 1.3.4-1.2.1-16, which contains `nsgmls`; `sgml-data` 1.2.1 | Installed (step `88-readers`) to hold the pages to the HTML 4.01 DTD; not used for submissions, SGML submission being cut (section 3) |

Not in potato under any name: Tomcat, JUnit, Ant, any Java 2, and the ISO
12083 DTD. OpenSSL and SSH are absent from the main archive as well; in 2000
they lived in the separate non-US archive because of export rules.

The Java 2 SDK is the one component so far that does not come from potato.
It is Blackdown's Release Candidate 4, `java version "1.2.2"`, `Classic VM
(build Linux_JDK_1.2.2_RC4, native threads, sunwjit)`, which reached the
mirrors on 28 January 2000: three days inside the rule, and the release that
was current on 31 January. `scripts/fetch-jdk.sh` records where it comes from
and its checksum. Native threads with the JIT compiler is the default. Green
threads are chosen with `THREADS_FLAG=green` and the JIT is turned off with
`JAVA_COMPILER=NONE`. All four combinations compiled and ran a trial program
correctly, seven times each, under emulation; none has yet been shown to be
unstable, and none has been tried under a long-running load. The JDK's own
README says the JIT "does still not work entirely correctly".

The guest as it sees itself:

| | |
|---|---|
| Processor | One "Pentium III (Katmai)", as QEMU presents it |
| Memory | 516448 kB, of 512 MB given by QEMU |
| Swap | 433712 kB on `/dev/hda5` |
| Disk | `/dev/hda`, 6 GB; `/dev/hda1` is `/`, ext2, 5763616 1 kB blocks, 106900 used after the tools were installed |
| Network | `eth0` (NE2000 PCI) at 10.0.2.15, configured by DHCP with `pump` |
| Console | 640x480 graphics on `tty1`; serial login on `ttyS0` at 9600 baud |
| Time zone | Europe/London |
| Packages | 88 installed from potato, all current with the archive |

## 7. The Iterator libraries

Each is a separate CVS module, written for this project because nothing
equivalent existed.

| Library | Purpose |
|---|---|
| `iterator-commons` | Logging, I/O, string and type conversion, configuration |
| `iterator-bind` | Binds text to JavaBeans by property path in the notation of the JavaBeans specification (`author[1].surname`, zero-based), using `java.beans.Introspector`. Shared by web forms and queue messages |
| `iterator-sql` | SQL-first data mapper: statements declared in configuration and bound to objects. Every statement is written by hand and visible |
| `iterator-container` | Component and service container: configuration, lifecycle, wiring |
| `iterator-template` | Text templating for HTML and mail |
| `iterator-text` | A plain-text markup in the setext and wiki tradition, for editorial text. Never used for manuscripts |
| `iterator-web` | Request dispatch, database-backed sessions, form handling, the base servlet |
| `iterator-queue` | The work table, claimer and worker |
| `iterator-mail` | A mail message and the sending of it by SMTP. Not in the guide's first list; added 4 December 2026 |
| `iterator-test` | Test harness, fixtures and database test support. **Never written**: it turned out not to be needed for Open Press 1.0.0 (decided 12 December 2026). The tests run on JUnit 2 as it is, the build reads the runner's output, and each module keeps its own fixtures. The technical lead may yet introduce one |
| `iterator-build` | Build and release scripts in Python |

A sensible order of construction **(proposed)** is the order above, then the
Open Press domain, accounts, journals, submission, editorial workflow,
typesetting, publication, search and identifiers.

## 8. Subsystems

**Accounts.** Registration is confirmed by a link sent by mail. Passwords are
stored as salted SHA-1 digests using `java.security.MessageDigest`, repeated
a thousand times and stored as a text that names its own scheme
(`sha1$1000$SALT$DIGEST`). The repetition was decided on 3 December 2026; its
period reason is that Unix `crypt` and FreeBSD's MD5 scheme already repeated
their function to slow guessing. An account is signed in to by its mail
address. A request to register an address that already has an account is
answered exactly as any other, and the holder is told by mail, because
reviewers have accounts and their identities are confidential. A forgotten
password is reset through a one-time token sent by mail. A wrong address
and a wrong password are answered alike and in the same time; attempts are
recorded by the address typed, and an address at which five fail within a
quarter of an hour is refused for now (decided 4 December 2026, over no
limit, a lock undone by mail, and a limit by IP address, which Oxford's
shared proxy rules out). The session is renewed on signing in, lasts eight
hours unused, and every page that knows its reader offers signing out. A forgotten password
(decided 4 December 2026, note ACCOUNT-3): the link lasts twenty-four hours,
because readers collect Pine mail once a day and mail is slow; an address
without an account is sent nothing and answered the same; no address is
sent more than three letters in a day; and setting the password signs out
every browser signed in to the account, by a mark of the password carried
in each session. In the story the
sign-in form is posted over HTTPS and the session then continues over HTTP,
which was normal practice and is a known weakness. This reconstruction has no
certificate and uses HTTP only.

**Submission.** An author uploads a LaTeX manuscript written against the Open
Press article class, with its figures and a BibTeX file. Uploads use ordinary
`multipart/form-data` forms, read by `iterator-web` itself, because Tomcat
3.0 reads only url-encoded bodies (note WEB-3, 5 December 2026); each file
is written to a directory as it arrives and removed once the request has
been answered. A second format, SGML to the ISO 12083 article DTD, was
in the first scope with lower priority than LaTeX and was cut on
12 December 2026 (section 3).

Journals are founded, and editors appointed by the mail address of their
account, from the shell with the program's own wiring; the first is The
Stubbs Review, the Oxford postgraduate history journal, edited by Miles. A
signed-in author submits to a journal at `/submit` (decided 5 December 2026,
note SUBMIT-1): the LaTeX source, a BibTeX file and up to three PostScript
figures, each keeping the name the source uses for it. Only LaTeX is
taken.
Until a work is published, its page is seen only by its submitter and the
editors of its journal; to anyone else it does not exist (a 404 like that of
a missing work), so that nobody can learn that a paper is under
consideration. The author and the editors are told by mail.

**Editorial workflow.** An editor assigns reviewers, reviewers return reviews,
and the editor decides: accept, revise or reject. Reviews are stored as
assertions. Each step sends mail through the queue.

Decided 6 December 2026 (note EDITOR-1): each journal's editors have a list
of everything submitted to it, at `/journals/CODE/submissions`, the latest
first. Each line gives the title, handle, submitter, date and the state of
the proof. Anyone else gets a 404. Their account page links to the list of
each journal they edit. Being an editor is still an appointment to a
journal, not a role of the account (open question 2).

Decided 11 December 2026 (note EDITOR-2): the list is divided by who must
act next. Every paper lies with its editors, its reviewers, its author or
nobody, worked out from what is stored each time the list is asked for,
and the page has a part for each: "Waiting for the editors" (always
there), "Waiting for reviewers", "Waiting for their authors" and
"Finished", the latest submitted first within a part. A line gives the
state of the paper and what is owed: nobody is reviewing it; ready for a
decision; how many reviewers have yet to answer, have agreed, have
returned a review; to be published; the author asks to withdraw it; the
author proposes a correction; the author must send it again or has yet to
pass it for press. A paper whose proof failed lies with its author
whatever else is true of it, and a published article with a correction
waiting lies with the editors again. A paper of the reader's own is put
apart under "Your own papers" with its state and proof and nothing of its
review, because an author is shown nothing of who was asked (REVIEW-1).
The reason for dividing by who must act, available in January 2000, is the
editorial office's own practice: a journal's secretary keeps the
manuscripts in trays by whom she is waiting for, not in one ledger.

Decided 6 December 2026 (note REVIEW-1): an editor asks somebody to review a
paper by name and mail address, whether or not they have an account. Open
Press writes to them with the title, the authors, the abstract and a link
good for thirty days. Whoever follows the link signs in, registering first
if need be, and answers yes or no once; the answer attaches to the person
of the account signed in, whatever address was asked. Whoever agrees is a
reviewer of that work and may read it and its proof. Review is single-blind:
the reviewer sees the authors, the author never learns who was asked or
that anybody was. An editor who submitted the paper is only its author: they
cannot ask reviewers or see who they are, so a journal needs a second editor
before its only editor's paper can be reviewed. A reviewer, like an editor,
is a relation and not a kind of account.

Decided 6 December 2026 (note REVIEW-2): a review is a recommendation
(accept, revise or reject, the words in which the editor will decide), a
report meant for the author, and an optional note for the editors alone. The
reviewer types the report as plain text in mail conventions, is shown it as
it will read, and signs it; what is signed is exactly what was shown, and a
signed review is never changed. It is stored as the first kind of assertion:
a statement by a person about a revision of a work, with the name they then
had and the time. Until the editors decide, a review is read only by the
editors of the work and by whoever signed it; the editor who asked is told
by a letter that carries a link and nothing of the review's content. When
the decision is made the author will be shown the report without the
reviewer's name, never the recommendation or the note. Nothing is kept of a
review before it is signed, so the page advises writing a long report
elsewhere first.

Decided 6 December 2026 (note DECISION-1): any one editor of the work
decides, in the reviewers' three words, and the decision bears that editor's
name. It may be made at any time, with every review in, some, or none. It is
the second kind of assertion: its text is the editor's own words to the
author, written, previewed and signed as a review is. There is one decision
to a revision and it is never changed; accepting or rejecting ends the
matter, and asking for revision leaves the paper waiting for its author. A
decision is the first thing since submission that is an event of the work:
the states `accepted`, `awaiting revision` and `rejected` come with it. The
author is told by a letter that carries the outcome and a link, and on the
decision's page reads the editor's words and every report returned since
the decision before, numbered and without name, recommendation or note. A
reviewer who returned a review is told the outcome by letter and no more,
and cannot read the decision; whoever had agreed or not yet answered is
told that no review is needed. A decision closes every request made before
it, and nobody can be asked to review a paper that is accepted, rejected or
waiting for revision.

Decided 6 December 2026 (note REVISE-1): a submitted paper is sent again on
two occasions and no others. When the editors have asked for revision, its
author sends the whole paper again (title, abstract and byline come filled
in and may be changed; every file is sent again, since a revision is the
manuscript entire) with a required reply to the editors, which is shown
before it is sent and kept as the third kind of assertion, answering that
decision. When the latest version would not typeset, its author sends it
again without a reply and without waiting for an editor, and the state of
the work does not change. A revised paper that answers a decision puts the
work in the state `revised` and opens it again for a decision and for
reviews; people asked in the round before may be asked again. The reply is
read by the editors of the work and its author, and what it says by the
reviewers of the revised paper (ROUND-1, below). The same decision
narrowed who sees an unpublished paper as its reviewer: someone who agreed
keeps sight of it while their request is open, and for good once they have
returned a review, later versions included; someone released without
returning one loses it unless asked again.

Decided 6 December 2026 (note ROUND-1): a revised paper is reviewed as a new
one is, with two differences. Whoever agrees to review it, whether they
reviewed the version before or are new to the paper, reads the record of the
rounds before: the reports as the author was shown them (numbered, without
their writers, recommendations or private notes) and the author's reply, on
one page, `/works/PREFIX/NUMBER/rounds`. They do not read the editor's words
to the author, and the pages of the decision and of the reply stay with the
author and the editors. The author is told on the form of revision that
reviewers will read the reply, and a reviewer is told where a review is
written that the report goes to later reviewers. Second, the editors ask
those who reviewed before with one button each on the reviewers' page; the
request so made is an ordinary one, answered yes or no by the link in a
letter that says it is the revised version of a paper they have reviewed.
Nobody is asked again by the program, so a light revision can be decided on
without a second round. The page of a paper links the proof of every version
that typeset, for everyone who may see the paper, so that a reviewer has the
version the earlier reports were written on. Each decision's page still
carries only the reports of its own round.

Decided 6 December 2026 (notes PRESS-1 and PUBLISH-1): what acceptance sets
going. Acceptance publishes nothing. The author of an accepted paper may
send the whole paper again as its final copy, as often as they like; each
is typeset as any version is, and no decision is made on it. The author
then reads the proof and passes it for press, on a page that shows the
proof, the terms of publication and one box to tick. Passing is the fourth
kind of assertion: its text is the terms as they stood when signed, and it
names the typesetting that was shown, so that what the author approved and
what they agreed to are both kept. It happens once and is not undone; after
it there is no further final copy. The terms leave copyright with the
authors, give the press leave to publish the article, keep it published
without charge and preserve it, for good and not exclusively, and give
every reader leave to copy it whole, unaltered and attributed. The reasons
are the period's own: the physicists' preprint archive of 1991 and Harnad's
proposal of 1994 that authors keep and post their own papers, the electronic
journals that already left copyright with their authors, and a librarian's
need to copy an article in order to keep it.

Only then may an editor of the paper publish it, with one button. An
article joins the journal's open issue at the moment it is published;
there is no gathering of an issue beforehand, because nothing is printed
and a finished paper gains nothing by waiting. The editors open the first
issue (volume 1, issue 1) and each next one when they choose, saying the
year it bears; opening one closes the one before, and a closed issue is
not reopened. Volume and issue are labels for citation. Each article is
paged from 1 and is cited by its number in the volume, `The Stubbs Review
1 (2000), no. 3`, with its handle, as the electronic-only journals of the
time were; the proof the author passed is the PDF published, byte for
byte, so nothing is typeset after the author has seen it. A published
article is shown to anybody at the address the work always had, with its
abstract, citation, the days it was received, accepted and published, the
PDF and the terms; the reviews, decisions, replies, earlier versions and
the typesetting log stay with those who could read them before. The home
page lists the journals, a journal its issues and an issue its articles.
An article is not altered or withdrawn once published; what can be done
about one afterwards is a correction, a retraction or, by the press alone
and for the law alone, the withholding of its text (the three paragraphs
decided 10 December 2026, below).

Decided 10 December 2026 (note CORRECT-1): a mistake in a published
article is put right by a correction published beside it, never by
altering it, because a reader may hold a copy, a citation must lead to the
words cited, and a library must know that what it keeps is the article.
The author (the person who submitted the paper) writes the correction and
signs it; it is published only when one of the editors of the paper has
read it and publishes it, and an editor who will not publish it declines
it with words to the author and cannot alter it. An editor may also sign a
correction for the editors, for a fault of the press or where the author
cannot, and it is published as it is signed, the author being told.
Published corrections are numbered per article, shown in full on the
article's page with a notice at its head, each at an address of its own,
and marked in the issue; the citation and the PDF do not change. A
correction is the fifth kind of assertion; it and its outcome are never
changed, so a wrong correction is corrected by another.

Decided 10 December 2026 (note WITHDRAW-1): until the proof is passed for
press, the author of a paper (the person who submitted it) withdraws it
alone, by one signed act with a box ticked and, if they wish, words to the
editors. The paper's state becomes `withdrawn`; its editors and whoever
was reviewing it are written to; its requests for review are closed; no
decision, revised paper, passing or publication follows; and nothing is
deleted, so the record stays with those who could read it, except that a
reviewer who had only agreed sees the paper no longer. Once the proof is
passed the author has told the editors that the paper may be published as
it stands, and can only ask, with a reason, once: any editor of the paper
then releases it, which withdraws it, or publishes it, which is the answer.
An editor cannot withdraw a paper of their own motion. A withdrawal is the
sixth kind of assertion and is never changed or taken back; a paper sent
again is a new submission.

Decided 10 December 2026 (note RETRACT-1): when the editors of a journal
can no longer stand behind an article, one of the editors of the paper
retracts it by a signed notice, shown to them before it is signed, and
published at once. Nothing is taken away: the article stays at its
address, whole and unaltered, with its citation, number and PDF, so that
a citation still leads to the words cited and a reader can see what was
retracted; but its page says at its head that it has been retracted, its
heading and title begin "Retracted:", the notice is given in full above
any corrections and at an address of its own, and its issue marks it. The
author and the other editors are written to. The author cannot retract an
article and is not asked. An article is retracted once, the notice is the
seventh kind of assertion and is never changed, and a retracted article
can still be corrected, there being no other way to mend a notice. The
terms of publication tell authors of it before they agree: their fifth
clause says that a correction, or a notice that its editors retract it,
is published beside an article.

Decided 10 December 2026 (note WITHHOLD-1): the press itself, and nobody
through the web, can stop sending the text of a published article when
the law requires it; the terms of publication now say "is not taken away
unless the law requires it". It is done at the machine, as a journal is
founded (`Command /etc/openpress/web withholdings withhold 1999.1/0001
'statement'`), by whoever answers for the press in law, not by editors,
whose instrument is retraction. The text is the abstract and everything
typeset from any revision; it is sent to nobody afterwards, not the
author, the editors or the reviewers, and every address of a proof leads
to the article's page. That page keeps the title, authors, journal, issue,
number, citation, handle, dates, terms, corrections and any retraction,
and gives in place of the text a statement by the press of why, at most
2,000 characters. Nothing is deleted: files and rows stay. The withholding
is not signed by a person, so it is not an assertion; it is one row a
work, never changed, and there is no way through the program to send the
text again. The reason available in January 2000 is *Godfrey v Demon
Internet* (March 1999): one who goes on carrying a defamatory text after
notice has no defence of innocent dissemination.

Text is UTF-8 everywhere (decided 6 December 2026; notes SQL-7 and WEB-1
3.3). Pages were already sent as UTF-8, so browsers send what is typed in
UTF-8; but the 6.5 JDBC driver and the Servlet 2.2 engine both treat text as
ISO 8859-1, and a dash pasted from a word processor became a question mark
in the database. `Mapper` now writes and reads UTF-8 through the driver, and
the servlet reads form fields as UTF-8. The database stays `SQL_ASCII`,
which stores the bytes it is given; its own `length()` therefore counts
bytes.

**Typesetting.** A queue consumer runs TeX on an accepted manuscript and
stores the PDF and the log. A run can take minutes and can fail; it has a time
limit and its log is kept. Fonts must be embedded as Type 1 outlines, never as
bitmaps, which display badly. In 1.0.0 the typeface is Computer Modern.

Decided 5 December 2026 (note TYPESET-1): every submitted revision is also
typeset at once, as a proof for its author and editors, as the Los Alamos
e-print archive did with every submission. The version of record is typeset
again at acceptance. The PDF is made by pdfTeX directly. GNU Ghostscript 5.10
turns every Type 1 font it is handed into a Type 3 font, so dvips and
Ghostscript cannot meet the requirement above. Ghostscript only converts the
EPS figures to PDF (`epstopdf`). A graphics rule given to pdfLaTeX on its
command line lets a paper's `\includegraphics{mania.eps}` read that PDF
without the author's source being changed. A proof with a Type 3 font fails,
which in practice refuses papers set in the T1 encoding: the EC fonts have
only METAFONT sources here. TeX can read any file it is given the name of,
and Ghostscript reads any file a figure asks for, even with `-dSAFER`. So
both run as the user `typeset`, through potato's `sudo` and a script,
`typeset-as`, that runs only `pdflatex`, `bibtex` and `epstopdf`, in a clean
environment (`openin_any=p`), with a time limit it enforces itself. The file
store is readable by `tomcat` only. The proof and the log are served by Open
Press to whoever may see the work, not by Apache.

**Publication and delivery.** Publishing an article fixes a revision as the
version of record and places it in an issue. Each article has a page giving its
metadata and abstract with the PDF to download; full text in HTML is not part
of 1.0.0 and is the business of 1.1 (decided 12 December 2026, section 14). Journals and issues have contents pages.

**Search.** ht://Dig indexes the public pages each night, and the site's search
form passes queries to it. PostgreSQL 6.5 has no text search of its own.

Decided 11 December 2026 (note SEARCH-1): the search is at `/search`, linked
from every page's banner, one field of words sent by GET; a match has all
the words, a word being itself or one of ht://Dig's English endings of it,
and the answer is ten matches a page, each the title of its page as a link
and an excerpt with the words found marked. ht://Dig digs what a stranger
is given, from the home page by links: the journals, their issues and the
articles with abstracts, corrections and retractions. The papers
themselves, being PDF, are not indexed. The banner and foot of every page
stand between ht://Dig's marks and are not indexed; `/robots.txt` tells
every robot which addresses are forms; the pages of one correction, of the
retraction and of the terms as signed ask in their heads not to be
indexed, so an article is one match. The dig is the package's own nightly
job with Open Press's configuration in `/etc/htdig/htdig.conf`. **The
index is therefore a night behind the site, also for a text the press
withholds** (the user's decision, against our recommendation of digging
again as the press withholds): the article's page says so at once, and
the search's excerpts follow at the night's dig. The reader is answered by
a page of Open Press, not by ht://Dig's: the page runs `htsearch` as a
program, whose templates make it print lines for a program to read, and
sets them in the house style; `htsearch` as a CGI is refused by Apache.
ht://Dig 3.1 knows ISO 8859-1 only: a word with a letter beyond it is not
found and is shown wrongly in the search's titles and excerpts, though
rightly on its page, which is the known failing of 1.0.0 named in
section 3.

**Identifiers.** Every work receives a handle. In the story these are issued
under a prefix assigned by CNRI and resolved by a handle server on `mx`. Here
the identifiers have the same form and are resolved by the application itself.

**Citations and export.** References come from the BibTeX file submitted with a
manuscript **(proposed)**. Any work, and any list of citations, can be exported
as BibTeX.

Decided 11 December 2026 (the user's four choices; note CITE-1 and the two
to follow it). Almost nothing a paper cites is a work held here, so the two
things the word "citation" ran together are kept apart. A **reference** is
an entry of the BibTeX file a revision was submitted with: a record of what
that revision says, kept as its author wrote it. A **citation**, in the
sense of section 4, is a link from one work held here to another, and it
exists only where a reference names its work by handle, in a field `handle`
of the entry: the author says so, the program matches nothing by title and
no editor adjudicates. There is one kind of citation, that one work cites
another; "typed" in section 4 waits for a story that needs a second kind.
A reader is to be given three things: the BibTeX entry of each article, the
reference list on the article's page (each reference that is a citation as
a link, and the whole list as a `.bib` file), and on a cited article the
published articles here that cite it. The alternatives passed over were a
stub work for every cited thing (one graph, at the price of "work" meaning
both a thing held and a thing mentioned), links alone with the reference
lists thrown away, matching by editors or by the program with an editor's
confirmation, and kinds of citation stated by the author.

The first of the three is built (CITE-1): `/works/PREFIX/NUMBER/article.bib`
gives anybody the `@article` entry of a published article, as plain text,
linked from the article's page. Its key is the handle; `number` is the
article's number in its volume, which is what the citation in words gives;
the title stands in a second pair of braces so that the standard styles
leave its capitals alone; a name of the byline with a comma or an "and" in
it goes in braces of its own, because the byline is what the paper says and
the program does not know a surname from a college; a retracted article's
note begins "Retracted."; and the entry carries the field `handle` itself,
so an author who copies it has already made the citation. Titles and names
are typed as plain text and written as TeX: TeX's own characters as
commands, braces as `\textbraceleft{}` because BibTeX counts a brace even
after a backslash, the accented letters of ISO 8859-1 as TeX's accents.

The second is built too (CITE-2). The references of a paper are the entries
it cites, not every entry of the file it sent: when a proof has been made,
the typesetter reads the `.aux` file LaTeX wrote (the keys cited, in order
of first citation, and the names of the BibTeX files), takes those entries
from the files with a BibTeX reader of our own, and keeps them as
`references.bib` beside the proof and the log. Nothing goes into the
database. The page of a published article lists them under "References" in
a plain form of the press's own (authors or editors, title, where
published, year, note; the text taken out of TeX), and
`/works/PREFIX/NUMBER/references.bib` gives anybody the file. They are part
of the text: a withheld article shows neither. What the reader cannot make
out of a BibTeX file is written at the end of the typesetting's log and
never fails a typesetting. Articles typeset before this have no references
and are not gone back to.

The third is built as well (CITE-3), and with it the three. When a
typesetting keeps a paper's references it records, in the same transaction
as itself, each handle they name: the table `op_cited_handle`, a record of
what the file says, never changed, and written whether or not the press
holds such a work. A citation is not stored beyond that. It is read afresh:
a published article cites a work when the typesetting whose proof was
passed for press names that work's handle, so a reference taken out of the
final copy takes the citation with it, and a citation appears when both
works are published, in whichever order. The cited article's page lists
under "Cited by" the published articles that cite it; a retracted one is
listed and marked, and one whose text is withheld is left out, because that
it cites anything is known only from its text. In the citing article's
reference list a reference that names a published article here is followed
by a link to it; a reference to a work not yet published is followed by
nothing. The "Cited by" list stands between ht://Dig's marks so that the
citing article's title is not indexed as words of the cited one.

**Persons.** Built 11 December 2026 as the first of three notes
(`openpress/doc/identity.txt`, IDENT-1; package `org.openpress.identity`).
The editors of a published work say, on `/works/PREFIX/NUMBER/authors`,
which person each name of its byline is: the paper's submitter, the person
of a handle, a new person whose name they write, or nobody. An
identification is a row that is never changed, and the latest for a place
stands, so a mistake is put right by saying again and "nobody" sets one
aside. It is not an assertion: nobody signs it, and it carries only who
made it and when. A person is given a handle, `1999.2/0001`, under the
prefix for people set in the wiring, the first time they are identified
and not before: holding an account, editing or reviewing gives none. The
byline of the article then links the name, still as its authors wrote it,
to `/people/PREFIX/NUMBER`, which gives the person's name as the press
writes it, the handle, and the published articles they are identified in,
latest first, a retracted one marked. A person identified in no published
article has no page, and a handle once given is never given to another.
Somebody identified by another who holds an account is told by letter and
asked to answer if it is not them. One person cannot stand at two places
of one byline. Left for the second note: what the submitter proposes, what
an account-holder claims, and the objection; for the third, two records
that turn out to be one person. Until the second, an editor can name a
co-author who has an account but no handle only by making a new record of
them, which the third note will then have to join to their own.

Decided 11 December 2026 for the second note (the user's, on our
recommendation in all four; `openpress/doc/identity-2.txt`, IDENT-2). The
submitter **proposes** on a page of their own, at the address where the
editors identify, from acceptance and after publication; not on the
submission form and not while passing for press. An account-holder may
**claim** only a name that stands identified with nobody; the editor
confirms by identifying. A record an editor made without the person is
claimed whole, and the confirmation is a **statement that two records are
one person**, so that neither handle stops leading somewhere; nothing else
is joined before the third note. An **objection** ("that is not me")
stops the identification being shown at once, and an editor then sets it
aside or upholds it with a reason; an upheld one cannot be objected to
again through the program.

Built the same day in three stages, each a change to the tables (20 to
22). The editors' page at `/works/PREFIX/NUMBER/authors` remains the one
place where anybody is identified; everything else feeds it. The
submitter, at that same address, is shown a page of their own from
acceptance and says of each name: myself, the person of a handle, a
person the press has no record of, or nobody. A proposal is of a
revision's byline and is not carried to a final copy sent afterwards.
Whoever holds an account claims a name at `/works/PREFIX/NUMBER/claim`,
to which the page of an article with an unidentified name leads; one
claim waits on a name at a time, and the editor confirms by identifying
the claimant or declines by choosing nobody or somebody else, which is
also how a person who wrote with the submitter comes to have a handle.
A person objects at `/works/PREFIX/NUMBER/authors/PLACE/objection`, the
address the letter of identification now gives; while the objection has
no answer the byline is no link and the person's page leaves the article
out, and the editors' form offers "it is them all the same" with a
reason. A record made without its person is claimed at
`/people/PREFIX/NUMBER/claim` and answered there by an editor of any work
it stands identified in; confirmed, the record is stated to be the
claimant (`op_same_person`), every look-up of a person follows that
statement, the page lists what both were identified with, and the later
handle's address sends the reader on to the earlier. Nothing in any of
these tables is ever changed. Left out: inviting an author by letter,
which is the better evidence; taking a claim back; and joining two
records neither or both of which have an account, which is the third
note.

Decided 12 December 2026 for the third note (the user's, on our
recommendation in all four; `openpress/doc/identity-3.txt`, IDENT-3).
Two records neither of which has an account are stated to be one person
by **an editor who edits a work of each**, and otherwise by the press
from the shell; not by any editor of either, and not by the press alone.
One human being with **two accounts** joins them by proof: signed in with
one they claim the other's record, and only the holder of that other
account, signed in with it, confirms. Both accounts stay in use, and
sameness reaches the pages of people and the bylines only: the rules of
who may act on a paper go on looking at the account signed in. A
statement of sameness **can be taken back** by a later statement that the
two are different people, made by whoever could have joined them, and
this holds for the joins of the second note too. The joined page is
headed by **one name with the others beneath**, in the manner of a
catalogue's heading and its references: the name of the record with an
account where there is one, the earlier of two, and the earliest handle.

Built the same day (change 23). Sameness is no longer a pointer from a
record to a person but a **statement between two records**
(`op_sameness`: the two, the ground `claim`, `holder`, `editor` or
`press`, who and when), and a statement of difference (`op_difference`)
names the statement it takes back; neither table is ever changed, and
the second note's `op_same_person` was carried into the first by the
change and removed. The records of a person are found by following the
standing statements from record to record, in the program, since
PostgreSQL 6.5 has no query that follows a chain; three records can be
one person, and taking one statement back leaves the others standing. An
identification is kept against the record that was named and read as the
person that record now is, so parting gives each record back what was
said of it. An editor joins and parts at `/people/PREFIX/NUMBER/same`,
which the editors' page of authors leads to and which is shown to the
editors of any work the person stands in and to the holders of accounts
among the records. The holder of a second account claims a record that
has an account at the address of the second note's claim; the letter
goes to that account, an editor is not asked, and the holder confirms
signed in with it. The press joins and parts from the shell by handle
(`identities join H1 H2`, `identities part H1 H2`, through `Command`),
its refusals in words for the shell. The holders of accounts among the
records are written to when the press joins and when anybody parts.
The press is not refused two records that both have accounts (decided
12 December 2026, the user's): a command run from the shell by whoever
administers the machine is a sharp tool in the manner of the time, and
the rule is to use it rightly, not a guard in the program.
Left out: the press naming a record that has no handle, closing one of
two accounts, an objection by a person without an account to what was
stated of their record, and finding likely pairs for the editors.

**Mail.** All outgoing mail is queued and sent by Postfix. In this
reconstruction mail is delivered locally only and never leaves the machine.
Postfix's `master.cf` has no SMTP client, so no program on the machine can
carry mail to another; the default transport, `kept`, is a pipe that appends
each message for an outside address to `/var/mail/kept` in mailbox format,
with its addresses as written. That file is where a confirmation link is
read in a trial. The machine calls itself `openpress.example.org`.

A letter is written by `org.openpress.mail.Letters` from a template
`mail/KIND.txt` and handed to Postfix by `iterator-mail`'s own small SMTP
client (decided 4 December 2026, over running `sendmail`, JavaMail, and the
JDK's undocumented `sun.net.smtp`). The worker of the queue `mail` is a
process of its own, `/etc/init.d/openpress-mail`. Each part of a message is
sent in the smallest of US-ASCII, ISO-8859-1 and UTF-8 that holds it
(decided the same day), which is what Pine on a Latin-1 terminal needs.

## 9. The work queue

There is no message broker. In January 2000 the JMS specification was weeks
old, no mature free implementation existed, the commercial ones cost more than
the hardware, and PostgreSQL could not take part in a two-phase commit, so a
message and a database row could not have been committed together in any case.

There are two tiers instead.

**In-process events.** Domain code announces what has happened, such as a
revision being published or a review returned. Listeners run at once, inside
the same transaction. One thing a listener may do is add a row to the work
table.

**The work table.** A table in the same database as everything else, so a job
is recorded in the same transaction as the change that caused it.

- Jobs are ordered by a `SERIAL` sequence, not by time.
- Each has a state, an attempt count, a time before which it should not be
  retried, and a final failed state for a person to examine.
- **One claimer per queue, with one worker thread** (decided 2 December
  2026; the first design handed jobs to a pool of worker threads). The jobs
  of a queue are done strictly in sequence, one at a time, which keeps order
  without any further mechanism. A job waiting to be retried holds up the
  jobs behind it until it succeeds or is given up as failed. PostgreSQL 6.5
  has `SELECT ... FOR UPDATE` but it blocks, so several competing claimers
  would only queue behind one another. The typesetting queue is the one
  whose throughput will need watching.
- **The claimer polls on a timer** (decided 2 December 2026). The first
  design had `LISTEN`/`NOTIFY` wake it promptly, with polling as the
  safeguard against a lost notification; the 6.5 JDBC driver gives a program
  no way to receive a notification (section 11), so polling is all there is.
- A finished job's row is kept, in state `done` with the time. How long done
  jobs are kept is a matter of policy and maintenance, not of the library.
- A row is limited to about 8 KB. A job therefore names what it concerns and
  never contains it; documents stay on the file store.
- Delivery is at least once. Consumers must be idempotent, which immutable
  revisions make easy: doing the same thing twice is detectable.
- Order is preserved for jobs about the same work, not across works.

Queue consumers do typesetting, image conversion, outgoing mail, handle
registration and citation processing. Nightly jobs do the database dump,
`VACUUM`, the search index and link checking.

**The night's copy** (built 12 December 2026; note
`openpress/doc/backup.txt`, BACKUP-1). In the story `db2` is "a standby
restored nightly from `pg_dump`", and that sentence is the design: a dump
is believed only when it has been restored. `/usr/local/lib/openpress/backup`
(the module's `etc/backup`, a shell script run by cron as root at 02:17
with the settings `/etc/openpress/backup`) dumps the database, makes the
standby database anew, restores the dump into it, dumps the standby and
compares the two dumps, which are equal but for spacing; only then is the
dump kept, compressed, in `/var/backups/openpress/dumps`, fourteen nights
of them. Then it adds to `/var/backups/openpress/store` whatever the file
store holds that the copy has not: the store never changes or removes a
file, so the copy is only ever added to, and a file found in the copy
with another length is reported and left for a person. The dump is taken
before the store is copied because a file is stored before the row that
names it is committed, so the copy always has every file the dump names.
One line goes to the system log when it is done; when anything fails, the
line also goes to standard error, which cron mails to root, and the status
is 1. Here the standby is a second database, `openpress_standby`, on the
one postmaster, and the copies are on the one disk: the directory stands
for `db2` and its tape. Restoring by hand is in the note's section 4.

**What is not kept for ever** (built 12 December 2026; note
`openpress/doc/housekeeping.txt`, HOUSE-1, which is the one list). The
record of scholarship is never removed and grows with the press. Beside
it lies what served a moment, which grows with every visit: left alone it
fills a disk, and some of it holds what should not lie about. Each kind
is removed after a stated time, by cron, between the night's copy and
PostgreSQL's own maintenance at 04:00, whose `VACUUM` gives the room
back. In the database: sessions that have ended (as before); done jobs of
every queue thirty days after they were finished (`DoneJobs` in
`iterator-queue`, QUEUE-1 section 8; a letter's job carries the secret of
its link, and thirty days is as long as any such link can be used; **a
failed job is never removed** but by a person); and, thirty days after
they ran out or happened, registrations never confirmed, attempts to sign
in and askings for a new password (`Housekeeping` in
`org.openpress.account`). Nothing that could still be used is removed.
A request for a review, with the digest of its token, is part of the
record and stays. On the disk: Open Press's own daily logs older than
sixty days (`etc/old-logs`, installed in `/usr/local/lib/openpress`).
The numbers are in the wiring and the cron file and are the machine's to
change.

The logs that are not Open Press's are the machine's business, and
potato's packages see to most of them (`sysklogd` turns over the system
log and with it `/var/log/openpress.log`; `apache` its access and error
logs). Four files belong to no package's arrangement: PostgreSQL's log,
which the package appends to and never rotates (28 MB after ten days of
builds here); Tomcat's, Tomcat being no package; `mod_jserv`'s; and the
file of kept mail, this reconstruction's stand-in for mail that leaves.
Provisioning step `98-logs` installs `/etc/cron.weekly/local-logs`,
which copies each and empties it where it lies (the programs hold their
logs open, so a log that was moved would go on being written under its
new name) and keeps four old ones. `logrotate` 3.2 is in potato and was
passed over: nothing else on the machine uses it (potato's own packages
turn their logs over with `savelog`, which moves them), whether that
version can empty a log in place was not established, and thirty lines
of shell do the whole of what is wanted.

**Watching the press** (decided and built 12 December 2026; note
`openpress/doc/watching.txt`, WATCH-1). Until now what went wrong was
written down faithfully and told to nobody. Two things tell somebody in
1.0.0. The first is **the morning report**, a shell script of ours
(`etc/morning-report`, installed in `/usr/local/lib/openpress`, settings
`/etc/openpress/report`) that cron runs as root at 07:30: one letter to
root every morning, well or not, so that a morning without one is itself
the news. Its subject says the machine and either "all is well" or how
many things want looking at; what wants looking at comes first, and
after it the facts it was judged from: the line the night's copy left
(stale after 26 hours), the work queue's counts with each failed job and
its trouble, the works whose state is not the one their history ends in
(the application's own statement `work.disagreements`, read out of the
installed statement file so that the rule is written once; this is the
nightly check the design always named and nothing ran), how full the
disks are (85 per cent), and whether each program the settings name is
running. If the database does not answer the letter goes all the same.
The second is **`logcheck`** from potato (provisioning step
`96-logcheck`), which reads what is new in the system's logs at two
minutes past each hour and mails root every line it has not been told to
pass over; Open Press's warnings and errors are already there, since
syslog keeps `local0` in `/var/log/syslog` as well as in
`/var/log/openpress.log`. Neither notices within minutes that the press
does not answer, and neither is asked from outside: that is the watcher
of section 14.

**For those who keep it running** (12 December 2026). Two notes in the
module, in the period's words. `openpress/doc/operating.txt` (OPS-1) is
for whoever administers the press from its shell: what runs and in what
order, where everything is, the press's commands and the warning that
they are sharp, the night's timetable, and what to do about each thing
the morning report can say. `openpress/doc/runbook.txt` (RUN-1) is the
run book for the staff of the machine room, who know Unix and do not
know Open Press: how to tell that all is well, what they may do without
asking (look; start a program that is down; restart a machine cleanly),
what they will see and what to do, when to telephone, and what they must
never do. It is written by the roles of section 5; the names and numbers
to telephone are left to a sheet kept with it.

### Message format

Java serialization is not used. A serialized object breaks when its class
changes, cannot be read by a person, and is useless to the shell and Python
programs on either side of the queue.

A job has an **envelope** and a **body**. The envelope is a set of named
fields in ordinary columns: queue, sequence, correlation identifier, attempts,
content type. The body is text in the form of a JavaScript object literal,
read by a small hand-written parser and bound to a JavaBean by `iterator-bind`.
An illustrative body:

```
{ work: "PREFIX/0042", revision: 3, output: "pdf" }
```

This notation has no name at this date. Do not call it JSON.

## 10. Presentation

Pages are HTML 4.01 Strict, valid by `nsgmls` (the parser the W3C's
validation service ran). No table lays a page out; a page is one column. CSS
level 1 is used only for type, colour and margin, in one style sheet that
Apache serves as a file, and only as far as Netscape 4 does it correctly.
Pages must work in Netscape 4 and Internet Explorer 5 and must not depend on
script or on the style sheet. Every journal has the same plain appearance.
The rules are the note `openpress/doc/style.txt` (STYLE-1), and
`HouseStyleTest` renders every page and holds it to them, with `nsgmls` and
Lynx. (Until 4 December 2026 this paragraph said "Transitional, layout by
tables"; Double-A's checkpoints 3.2, 3.3, 5.3 and 11.2 decided it.)

### Readers as they are (decided 4 December 2026)

Miles insists on three requirements, each from what the press's readers
actually have on their desks in January 2000.

**Pine.** Oxford University Computing Services gives every student Pine as
the standard mail program, so every message Open Press sends must read
properly there: plain text only, lines short enough for an 80-column
terminal, a link on a line of its own and short enough never to be broken,
and a character set Pine on a Latin-1 terminal can show whenever the text
allows it. This is why a message is sent in the smallest of US-ASCII,
ISO-8859-1 and UTF-8 that holds it (note MAIL-1).

**Lynx.** College networks have Windows and Word, but many library
terminals have no windows at all. Every page on which something is read (an
article, a journal's contents, a work's record) must be readable in Lynx.
Registration and the submission of manuscripts may demand Netscape or
Internet Explorer.

**WCAG 1.0.** The Web Content Accessibility Guidelines became a W3C
Recommendation on 5 May 1999. Open Press conforms at least at Double-A:
every priority 1 and priority 2 checkpoint. This replaces the earlier entry
in section 3 that listed accessibility as a known failing of 1.0.0.

**House style.** The designer works on a Macintosh with Dreamweaver and
Fireworks, writes markup as well as drawing it, and dislikes all three
constraints. What they have made of them is a white minimalism after Google:
a white page, black text, blue links, almost no images, nothing that needs
a layout to be understood.

Netscape 4's style sheets are too poor to lay a page out, and Double-A
forbids laying it out with tables; the house style is the way through, since
a page with almost no layout needs neither. What the tests cannot judge is
left to a person: whether the words are plain, whether a link's text makes
sense alone, and how the pages look in a real Netscape 4 or Internet
Explorer 5, in which they have never been seen.

**The pages nobody designed** (built 12 December 2026; `iterator-web`'s
note WEB-5 and STYLE-1 section 8). A reader who asks for what is not
there, or meets a fault, has not left the press, and the designer would
not have the release go out with bare pages for them. There were two
kinds. The first `iterator-web` makes: the 404 that forty-six places in
the pages return for what a reader may not see, the dispatcher's own
404, 405, 400, 413 and 500, and the few words under a redirect. The
library cannot know an application's style, so it now calls each of
these a **notice** (a status, a title, a sentence) and gives it to the
application's **notice page** before it is sent; Open Press's is
`HouseNotice`, which sets it with the template `site/notice.html`, and no
page had to change. If setting it fails the bare page still goes out:
the reader is not to lose the answer to a fault in the page that
announces a fault. The 404 says besides how to go on, because here a 404
very often means "not for you until you sign in". The second kind Apache
makes before any program of ours is asked: 403 and 404 for what it keeps
itself, and 500 whenever Tomcat does not answer, which is the page a
reader sees during every restart. Those are the same template, written
out as files under `/errors` when Open Press is installed, because they
must be there exactly when the programs are not, and named to Apache with
`ErrorDocument`. All are longer than 512 bytes: Internet Explorer 5 puts
a "friendly" page of its own in place of a shorter one that comes with an
error (stated from memory of the period, not tried: there is no Internet
Explorer here).

## 11. Period constraints

### Java 1.2

Available: the Collections framework, JDBC 2.0, reflection, `java.beans`,
inner classes, `ThreadLocal`, weak and soft references, `MessageDigest`,
`BigDecimal`, `java.text`.

Not available:

| Arrived in | Missing from 1.2 |
|---|---|
| 1.3 (May 2000) | `java.util.Timer`, dynamic proxies, shutdown hooks, bundled JNDI |
| 1.4 (2002) | `assert`, `java.util.regex`, `String.split` / `replaceAll` / `matches`, `java.nio`, `java.util.logging`, chained exceptions (`getCause`), `LinkedHashMap`, bundled XML parsing, bundled SSL and cryptography |
| 5 (2004) | Generics, enhanced `for`, autoboxing, varargs, enums, annotations, static imports, `StringBuilder`, `java.util.concurrent`, `String.format`, `Scanner` |

Collections hold `Object` and need casts. Use `StringBuffer`. Threads are
managed with `synchronized`, `wait` and `notify`. The JDK's JIT compiler is
unreliable and reflection is slow, so cache introspection results.

### Servlet 2.2

No filters and no listeners; both arrive in Servlet 2.3 in September 2001.
Anything that must happen on every request goes in the base servlet.

### PostgreSQL 6.5

Available: MVCC, subselects, views, `SERIAL`, PL/pgSQL, `LIMIT`/`OFFSET`,
`SELECT ... FOR UPDATE`, `LISTEN`/`NOTIFY`.

| Missing | Arrives | Consequence |
|---|---|---|
| Foreign keys | 7.0 | Integrity is enforced by hand in triggers and code |
| Unlimited query text | 7.0 | Long statements can be rejected |
| Rows over about 8 KB | 7.1 | Large text is stored on the file store |
| Outer joins | 7.1 | Written as unions or done in code |
| Write-ahead log | 7.1 | Recovery is last night's dump |
| Non-blocking `VACUUM` | 7.2 | `VACUUM` locks tables; run it in a nightly window |
| Schemas | 7.3 | One namespace; prefix table names |
| `DROP COLUMN` | 7.3 | Columns are permanent; design carefully |
| Text search | 7.4 | Use ht://Dig |
| Replication | much later | The standby is a restored dump |

The JDBC driver is built from the PostgreSQL source tree with the JDK. Its
class is `postgresql.Driver` and its URLs are `jdbc:postgresql://host/database`.
It speaks TCP only. Observed in the guest on 2 December 2026:

- `executeBatch` commits what it has done even when the connection is not in
  auto-commit mode, so a batch cannot be rolled back. An ordinary
  `executeUpdate` is rolled back as expected, and so is a `create table`.
- In `CREATE USER ... WITH PASSWORD` the password is a name, not a string
  literal; a reserved word such as `password` has to be in double quotes.
  Passwords are kept in `pg_shadow` as written.
- After a statement fails inside a transaction, later statements on the
  connection raise no exception and `commit` raises none either, but nothing
  from the transaction is kept: the database has abandoned it and says so
  only in a notice. Code that catches an `SQLException` and carries on loses
  its work silently.
- Opening a connection took 40 ms in the guest and a trivial query on an open
  one 2 ms. A connection closed without `commit` loses its work.
- The driver's account of transaction isolation is not to be trusted: it
  reports serializable as the level and the only one supported, and
  `setTransactionIsolation` is not implemented.
- A connection with auto-commit off begins its next transaction when it
  commits or rolls back the last one, not at its next statement, and `now`
  is the time the transaction began: four seconds after a commit,
  `select 'now'::datetime` still gave the time of the commit. A pooled
  connection must therefore rest in auto-commit.
- After `close`, `isClosed` is true and using the connection throws a
  `NullPointerException`, not an `SQLException`.
- The JDBC driver gives a program no way to receive a `NOTIFY`. `LISTEN`
  and `NOTIFY` are accepted as statements and the connection carries on
  working afterwards, but the driver's classes have no method or class for
  notifications. Section 9's "`LISTEN`/`NOTIFY` wakes the claimer" cannot be
  done from Java with the driver as built.
- A `SERIAL` value taken in a transaction that rolls back is not reused
  (1, 2, 4), and a lower value can be committed after a higher one. A
  statement longer than about 8 KB is refused by the driver ("The SQL
  Statement is too long"). A second `SELECT ... FOR UPDATE` on a row waits
  until the first transaction ends.
- `javax.sql` (the JDBC 2 optional package) is not present.
- `java.lang.Runtime` in this JDK has no shutdown hooks (`addShutdownHook`
  arrived in 1.3). A JVM sent `SIGTERM` dies at once and runs no Java code:
  a program that printed "started" and slept printed nothing more.
- `syslogd` runs without `-r`, so it takes no messages over UDP. `logrotate`
  3.2-11 is in potato but not installed; `savelog` is there
  (`debianutils`, corrected 12 December 2026: this line once said it was
  absent) and is what potato's own packages turn their logs over with.
- The postmaster listens on every address or on none (`-i`); there is no
  option to bind it to one. Access is limited by `pg_hba.conf`.
- `work` and `position` are reserved words in 6.5 and cannot be column
  names (`abstract`, `name`, `path`, `length`, `state` and `sequence` can).
  A subselect is accepted in a `WHERE` clause but not in a select list.
  `UNION`, `NOT EXISTS`, `coalesce`, `lpad`, unique indexes and `ALTER TABLE
  ... ADD COLUMN` all work.
- PL/pgSQL is not installed in the databases (`pg_language` lists
  `internal`, `lisp`, `C` and `sql`), so there are no triggers written in
  it. A rule can stand in for one. A rule `DO INSTEAD NOTHING` suppresses
  the statement, but the backend then sends no completion message: `psql`
  prints nothing and the JDBC driver waits for ever. Open Press's rules
  instead insert into a table whose `CHECK` constraint rejects every row,
  which fails the statement with the constraint's name in the message
  ("ExecAppend: rejected due to CHECK constraint
  nothing_stored_is_ever_changed"). When the forbidden statement matches no
  row, nothing is inserted and nothing fails.

## 12. Vocabulary

Anything written inside the guest uses the words of 1999.

| Do not write | Coined | Write instead |
|---|---|---|
| dependency injection | 2004 | component container, wiring ("inversion of control" is fine) |
| JSON | 2001 | object literal |
| Markdown | 2004 | plain-text markup |
| aggregate (design sense) | 2003 | entity, or name the thing |
| event sourcing, CQRS | 2005, 2010 | append-only, immutable revisions |
| eventual consistency | 2007 in industry | describe the behaviour |
| transactional outbox | 2010s | work table |
| REST, RESTful | 2000, after January | describe the URLs and methods |
| Ajax, Web 2.0 | 2005, 2004 | not applicable |
| TDD | 2002 | test-first programming |
| open access (as a term of art) | 2002 | free access, freely available |

Usable: publish/subscribe, queue, message broker, idempotent (defined in the
HTTP/1.1 specification of June 1999), dead letter queue, refactoring, unit
test, continuous integration, user story.

## 13. Build, release and testing

Builds are Python 1.5.2 programs. There is no Ant, which appears in July 2000,
and the build is deliberately a program, not an XML document. In the story the
build caches by content hash and produces versioned `.deb` packages in a
private apt repository, giving atomic upgrades and one-command rollback.
Starting with plain scripts and growing towards that is **(proposed)**.

Development is test-first. Tests run on JUnit 2 of January 1999, installed
in `/usr/local/junit2`; the `iterator-test` first planned to stand on it
was not needed and is not written (section 7). JUnit 3.2 of
25 January 2000 also survives and was deliberately passed over: the test
framework is something a shop chooses early and is slow to change. JUnit 2's
text runner always exits with status 0, and reports failure only in what it
prints, so the build reads its output. Database tests run against a scratch
database.

Source lives in CVS in the guest, one module per library, plus
`iterator-build` and `openpress`. The Iterator libraries are in Java packages
under `com.iterator` (Iterator is a company) and Open Press under
`org.openpress`. Every Java source file carries the notice of the GPL,
version 2 or later.

### Before 1.0.0 is released (decided 12 December 2026)

Every item of the scope is built, and the release waited until the
following were done; it was tagged on 20 December 2026. They are the user's
decisions, given as the positions of those who would hold them.

- **A backup.** The system administrator will not let it go live without
  one: the database dumped each night and the file store copied, and a
  restore tried. *Done 12 December 2026* (section 9, "The night's copy").
- **Housekeeping of what only grows.** The system administrator and the
  DBA want the spent tokens (done rows of the work queue among them) and
  PostgreSQL's log dealt with before go-live: on machines of this size
  they are outages waiting to happen. The same eye goes over everything
  else that grows without limit. *Done 12 December 2026* (section 9,
  "What is not kept for ever").
- **The error pages in the house style.** The designer insists: the 404,
  the 500 and the body of a redirect that `iterator-web` makes, and
  Apache's own. *Done 12 December 2026* (section 10, "The pages nobody
  designed").
- HTTPS was on this list and was taken off it the same day: it stays the
  departure of section 15.
- **Operator's notes**, for whoever administers the press from the shell;
  **a run book** for the technical support on site at the data centre,
  who do not know the system; and an answer to how the machine's state is
  watched and its errors reported. The answer (the user's, 12 December
  2026): **a morning report of our own**, one letter a day to root from
  cron, saying what the night's copy said, which jobs failed or have
  waited long, whether the record and the convenience disagree
  (`Works.disagreements()`, which nothing ran until now), how full the
  disks are and whether each daemon is up; and **`logcheck`** from
  potato, which mails whatever is unusual in the system log, Open Press's
  own warnings and errors among it. A watcher that polls the services
  and raises an alarm within minutes (`mon`, with an address of ours for
  it to ask) is for a later release (section 14). *Done 12 December
  2026* (section 9, "Watching the press" and "For those who keep it
  running").
- Then the rebuild from the base image (`tests/provision.test.sh`), and
  only then the tags. *The rebuild passed 19 December 2026; the tags were
  made the next day.*

**Versions.** Open Press and the Iterator libraries do not share a version
number or a cadence of release. There are **two trains** (decided
13 December 2026, the user's): Open Press, which is 1.0.0, and Iterator,
which is 0.9.0 and is all ten of its modules (the nine libraries and
`iterator-build`) released together under the one number. Open Press 1.0.0
names the Iterator release it was built with.
The libraries are general and the technical lead means to use them for
other clients and to grow them into a family of their own, but in January
2000 they are built together from one tree and have one client. A number
for each would promise that releases of them can be mixed, which nobody
has tried; and a 1.0 would promise interfaces that hold, for which the
evidence is a second application standing on them. So Iterator becomes
1.0 when a second client's application runs on it, and a library gets a
number of its own when a client needs it at another release than the
rest. Until this decision the guide said that each library was released
on its own account, and a number for each had been proposed, graded by
what its note recorded as missing: that measured completeness, not
whether an interface holds. CVS allows no dot in a tag, so the tags are
`openpress-1_0_0` on the module `openpress` and `iterator-0_9_0` on each
of the ten Iterator modules. The tags waited until the list above was done.

**Not holding the release up.** The small faults of concurrency, such as
two editors answering one claim in the same moment, are for a later
release. So are two things Iterator wants for itself. One is a **forge
web site**, named "Forge Source" in the pub (the architect's argument:
it publishes the libraries *and* their source, so that order of words is
the correct one): at the least it lists the Iterator libraries, offers
their binary and source jars and shows their documentation and Javadoc.
The architect would also have a private side for clients' projects, with
their builds, entity-relationship and class diagrams and the management
of items of work; the technical lead thinks that a great deal of work and
says of the last that it is not Iterator's business and somebody else can
solve it. The other is **a pass of refactoring**, at the head of which
the technical lead puts the schema changes: the SQL of each lies beside
the class that owns it, and he wants them all visible in the order of
their numbers in one directory. **That item was done before the tag**
(12 December 2026; note TABLES-1 in the module): it had been set down
for after the release, and the technical lead did it first, because a
tag fixes the layout that others will read and copy and he would not
publish one he already meant to change. The 23 changes and the class
that lists them are now in `src/org/openpress/tables`; no change was
altered, nor any number or name, so a database made before the move
agrees with the program after it. The list stays written by hand, with
a test that it is the directory in the order of the numbers and that no
change lies anywhere else; finding the changes by reading the directory
when the program runs was considered and left, as a new thing to get
wrong in a release whose scope is closed. The libraries' own series
stay in their modules. Nothing else of the pass is named yet.

## 14. Later releases

For orientation only. None of this is to be built now.

| Release | When | Adds |
|---|---|---|
| 1.1 | Spring 2000 | **The full text of articles in HTML**; Santa Fe Convention harvesting; arXiv links |
| 1.2 | Autumn 2000 | RIS export; upload reliability; submission by mail |
| 2.0 | 2001 | Journal identity and typography (Times); OAI-PMH 1.0; PostgreSQL 7.1 |
| 2.1 | 2001–02 | Word template and conversion; servlet filters; Tomcat 4 |
| 2.2 | 2002 | Newsletters and feeds; Unicode; OAI-PMH 2.0; Lucene search |

Release 1.1 is first of all the full text of articles in HTML (decided
12 December 2026, the user's), to follow 1.0.0 as quickly as it can. The
pages are **made once, when the article is published, and kept as static
files**, not rendered for each reader: readers are on slow lines and
there is no network of mirrors to serve them from. For the same reason an
article's **figures are a gallery of their own**, linked from the page of
its text, so that the words arrive without the pictures. Whether
harvesting and the arXiv links, which this table already gave to 1.1,
stay in it was not said. Not designed, and nothing of it is to be built
now; for when it is, the archive this guest installs from has
`latex2html` 99.1 and `tex4ht` of August 1999 (looked up, not installed
or tried).

Put off on 12 December 2026 and not yet placed in a release, except that
PostScript comes after 1.1. **Administration
through pages**: the editor-in-chief receives and manages requests to found
a journal on the platform or to move an existing one to it, in time with
assistant editors; and with it a mailbox of the press and the processing of
replies to its letters. **PostScript beside PDF**, once the load on the work
queue and how it scales are understood. **A watcher of the services**
(`mon` 0.38 is in potato, looked up and not installed) that asks HTTP,
SMTP and PostgreSQL every few minutes and raises an alarm, with an
address of Open Press's own that says in a line whether it is well; 1.0.0
has the morning report and `logcheck` instead, which are a day and an
hour late and notice nothing that dies without a word. **A markup format for articles**, in
place of the SGML cut from 1.0.0; with hindsight that is JATS, which belongs
to no release in this table (its ancestor, the NLM DTD, is of 2003, and JATS
itself of 2012).

## 15. Departures in this reconstruction

- Released potato, not the January 2000 freeze. The archive is the last point
  release, 2.2r7 of 12 July 2002. The kernel dates from June 2001, and
  some packages are later than January 2000 (`make` 3.79.1 is believed to be
  a release of mid-2000; not checked against a period source).
- Real-time clock.
- One machine for all roles; no packet filter, DNS or standby database.
- No virus scanner and no CNRI handle server.
- No HTTPS (confirmed 12 December 2026, when a certificate of our own
  making was considered). In the story the site has a certificate and
  serves its forms over SSL. Here it could be built, but not seen: potato's
  OpenSSL 0.9.4 and mod_ssl 2.4.10 (in its non-US archive, not in this
  guest's sources) speak SSL 2 and 3 and TLS 1.0 with RC4, DES and
  triple-DES, a client of today has dropped all three ciphers, and potato
  predates AES, so a browser of today fails for want of a common cipher
  before any certificate is shown. Passwords and session cookies therefore
  cross in the clear, which is harmless only because every port is bound
  to 127.0.0.1.
- Mail never leaves the machine.
- The Java 2 SDK is not a Debian package; potato has none. It was installed
  by hand from Blackdown's own installer, as it would have been in 2000.
- Tomcat 3.0 is not a Debian package either. Its files are all dated
  15 December 1999, but the tarball that survives was rolled again on
  16 March 2000 round those files (only its directory entries carry that
  date).

## 16. Open questions and things to verify

**Open:** none of the seven is open any longer; an eighth was added and
closed with them on 12 December 2026.

1. Whether reviews are shown to authors with the reviewer's name. Settled
   6 December 2026: the report is shown without the name (note REVIEW-2).
2. The roles an account can hold. Settled in part (5 and 6 December 2026):
   an editor is a person appointed to a journal and a reviewer a person who
   has agreed to review a work; neither is a property of an account.
   Settled 12 December 2026 (the user's): there is an administrator in the
   publishing sense, the **editor-in-chief** of the press. Whether a journal
   is admitted to Open Press is hers to decide, and in time she will receive
   and manage requests to found journals or to migrate existing ones, with
   assistant editors, through pages. None of those pages is in 1.0.0. Nobody,
   the founder included, expects the platform to grow fast in its first two
   or three years, and the engineers do not yet know enough about the
   security model or about scale to open these acts to anything that a
   technical user does not supervise directly. Until then the
   editor-in-chief writes to the system administrator, who does it from the
   shell (section 8, "Submission"), and the press's shell commands are sharp
   tools without guards (IDENT-3, 6.4). Left for that later release: a
   record, in somebody's name, of the demand behind a withholding.
3. Whether replies to review mail are processed, or mail is outgoing only.
   Settled 12 December 2026: outgoing only. Processing replies, and a
   mailbox of the press in the program, come with administration through
   pages. A reply to a letter reaches a person's mailbox, as now.
4. Whether PostScript is also offered. Settled 12 December 2026: not in
   1.0.0. The founder would offer it; the engineers want to understand the
   load on the work queue, and how it scales, before doubling the
   typesetting. (PDF is made by pdfTeX directly: settled 5 December 2026,
   section 7; PostScript would be a second run through `latex` and `dvips`
   for every proof.)
5. The handle prefix to use as a placeholder. Settled 12 December 2026: the
   two in use, `1999.1` for works and `1999.2` for people.
6. The copyright line in the licence notice. Settled 12 December 2026: the
   `openpress` module says "Copyright (C) 2000 Open Press" (it said "The
   Open Press Project" provisionally until then; the year is kept, as the
   licence's own form of notice has it). The Iterator libraries say
   "Copyright (C) 2000 Iterator Ltd." and are unchanged.
7. Whether identity claims and citations are in 1.0.0 as described or cut
   further. Citations settled 11 December 2026 (section 8, "Citations and
   export"): references kept as written, a citation where a reference
   gives a handle, one kind; built in three notes, CITE-1 to CITE-3, the
   same day. Identity settled in outline the same day (section 4,
   "Person") and built as IDENT-1 and IDENT-2 on 11 December and IDENT-3
   on 12 December 2026 (section 8, "Persons"), the last of which says what
   is done when two records turn out to be one person.
8. Whether manuscripts are taken in SGML (ISO 12083), which the first scope
   had. Settled 12 December 2026: no (section 3). A later release may take
   a markup format for articles (section 14).

**Verified from the package archive on 1 December 2026:**

- Potato's versions of Apache, PostgreSQL, Python, teTeX, ht://Dig, Postfix
  and CVS are in the table in section 6. Each matches the story's version
  line.
- Type 1 Computer Modern fonts are in potato. The Blue Sky outlines, 89 files
  including `cmr10.pfb`, are in `tetex-extra` under
  `usr/share/texmf/fonts/type1/bluesky/cm`; the map files `bsr.map` and
  `pdftex.map` are in `tetex-base`. So `tetex-extra` is required, not
  optional. pdfTeX uses them as installed; dvips does only with `-Ppdf`,
  and Ghostscript 5.10 then turns them into Type 3 fonts (tried 5 December
  2026).
- The ISO 12083 DTD is not in potato: no file in the archive's contents list
  has 12083 in its name, and `sgml-data` carries HTML and the ISO 8879 entity
  sets only. `nsgmls` is available, in `sp`.
- JUnit is not in potato.
- Tomcat is not in potato. `mod_jserv.so` is, already built for potato's
  Apache, inside the `jserv` package in contrib; that may make building
  mod_jserv unnecessary.
- A JDBC driver for PostgreSQL 6.5.3 is in potato already built, as
  `libpgjava` in contrib. Looked at on 2 December 2026, it holds the JDBC 1
  classes only (`postgresql.jdbc1`), and depends on a packaged
  `java-virtual-machine`, which the Blackdown JDK is not. It is not used:
  the driver is built from the source with the JDK, as section 11 says, and
  that build gives the JDBC 2 classes.

**Verified in the guest on 2 December 2026:**

- Tomcat 3.0 runs on the Blackdown JDK and connects to potato's
  `mod_jserv.so` (Apache JServ 1.1) without anything being built: Apache
  with `ApJServDefaultProtocol ajpv12` and `ApJServMount /examples /root`
  passed a request to Tomcat's AJP 1.2 connector on port 8007 and returned
  the servlet's page. `inet="127.0.0.1"` on Tomcat's `ContextManager` is
  ignored; its ports listen on every address.

**Verified in the guest on 3 December 2026:**

- Tomcat 3.0 runs a web application built from this repository: the page of
  a work came from PostgreSQL through `iterator-sql`, `iterator-template` and
  the one servlet of `iterator-web`, in a Tomcat run by an ordinary user
  from its own directory. Two faults of the 3.0 release were found on the
  way, both by disassembling its classes, since the binary distribution
  carries no source for them. A servlet mapped to `/*` cannot be reached:
  `RequestMapper` reduces the servlet path to an empty string, stores null,
  and dereferences it. And `ServletClassLoader` lists the jars in
  `WEB-INF/lib` but builds each address without that directory, so none is
  loaded. Open Press keeps the JDBC driver on the engine's class path for
  the second. For the first, the guest runs Tomcat 3.0 with
  `RequestMapper` rebuilt from the release's own source (step
  `98-tomcat-mended`, patch in `provision/patches/`); in the story the
  technical lead does this on Sunday 30 January 2000, posts the patch to
  `tomcat-dev`, and the engineers do not mention it to the architect or the
  system administrator. This is a customised copy of a distributed jar and
  is recorded here as such; it uses nothing later than the 3.0 source.
- Tomcat 3.0 as released reads no request headers from `mod_jserv` 1.1:
  its AJP 1.2 handler leaves unread two SSL fields that the module sends
  before them, and takes an empty one for the end of the request. Found
  and mended on 3 December 2026 (decision: patch Tomcat again, not proxy
  to its HTTP port and not bring 3.1 forward; step `98-tomcat-mended`,
  `provision/patches/tomcat-3.0-ajp12.diff`). In the story this is Monday
  31 January 2000: the technical lead argued that the Tomcat source
  already expected the fields, the architect and the sysadmin objected to
  a second change in a distributed jar, and Miles ruled for the patch on
  condition that it went to the developers' list. Whether Tomcat 3.1 reads
  the fields has not been checked.
- With hindsight, from the sources of later releases (read on the host
  only, never brought into the guest): the patch was never needed
  upstream, because `RequestMapper` did not survive. Tomcat 3.1 of April
  2000 replaced it with `org.apache.tomcat.request.SimpleMapper`, whose
  prefix match sets the servlet path to whatever is left of the path when
  the pattern matches (the empty string for `/*`) and the path info to the
  rest, which is the behaviour of our patch. The same release carries a
  comment "Fix for the jar@lib directory problem" where `WEB-INF/lib` is
  scanned. So both faults were gone three months after the story's date,
  by rewriting rather than by patching.

**Still to verify in the guest or in period sources:**

- Which threading mode and JIT setting of the Blackdown JDK is stable under
  a long-running, many-threaded load such as Tomcat. It runs under emulation,
  and short trials pass in every mode (section 6).
- How the pages look in Netscape 4 and Internet Explorer 5: the style
  sheet was written to what those browsers are known to do, and has been
  seen in neither; nor has what Internet Explorer 5 does with the error
  pages (section 10). Potato's
  archive has no Pine package (only `pine-docs`); whether a Pine of the
  period can be had for the guest has not been looked into, and mutt reads
  `/var/mail/kept` meanwhile.
- Whether the JDK's AWT is needed at all. Its README says it requires the X
  printing library `libXp`, and no X libraries are installed.
- Whether ISO 12083 was in real use for journal articles in 2000, and whether
  its DTD can be obtained, was never established, and no longer needs to
  be: SGML submission is cut (question 8).
