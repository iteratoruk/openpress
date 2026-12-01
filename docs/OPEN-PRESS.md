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

It comes from a work of fiction. In the story it is written between July 1998
and December 1999 by one person, a history postgraduate at Oxford, and released
as version 1.0.0 in January 2000. The general-purpose libraries and tooling
underneath it come from a loose international group of engineers who had just
started calling themselves Iterator. This project builds that release for real.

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
   revisions. A correction is a new revision, never an edit.
4. **Readable with the eyes.** Anything stored or sent between parts of the
   system is text that a person can inspect with `psql`, `grep` or an editor.
5. **Every choice has a 1999 reason.** Where the design avoids something that
   later proved a mistake, the justification given is one that was available
   at the time.
6. **Free software.** GNU GPL version 2 throughout.

## 3. Scope of 1.0.0

**In:**

- Accounts: registration, sign-in, password reset.
- Journals, volumes, issues and articles.
- Submission of manuscripts in LaTeX, and in one SGML format (ISO 12083).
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
| Accessibility work | A known failing of 1.0.0 |

## 4. The domain

Four kinds of thing carry the meaning of the system.

- **Work.** A piece of scholarship. A work has a sequence of revisions, each
  immutable once stored. Its progress from preprint to version of record is a
  change of state on the same work, not a copy. Manuscript files and typeset
  output live on the file store; the database holds their paths and hashes.
- **Person.** A stable identity for a human being, separate from any account
  and from the various ways a name is written. A person may claim authorship
  of works; in 1.0.0 claims are checked by hand.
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

Versions are those of the story's January 2000 installation. What the guest
actually provides must be checked there.

| Component | Version | Notes |
|---|---|---|
| Debian GNU/Linux | 2.2 "potato" | Kernel 2.2, glibc 2.1 |
| Java | Blackdown Java 2 SDK 1.2.2 | A release candidate in January 2000; needs glibc 2.1.2 or later |
| Servlet container | Tomcat 3.0 | Servlet 2.2, JSP 1.1 |
| Web server | Apache 1.3 | Connected to Tomcat by mod_jserv |
| Database | PostgreSQL 6.5.3 | |
| Scripting | Python 1.5.2, Perl 5.005 | Python for builds and operations |
| Typesetting | teTeX, with pdfTeX and dvips | GNU Ghostscript, not Aladdin |
| Images | ImageMagick | |
| Search | ht://Dig 3.1 | |
| Mail | Postfix | |
| Version control | CVS 1.10 | |

## 7. The Iterator libraries

Each is a separate CVS module, written for this project because nothing
equivalent existed.

| Library | Purpose |
|---|---|
| `iterator-commons` | Logging, I/O, string and type conversion, configuration |
| `iterator-bind` | Binds text to JavaBeans by dotted property path (`author.1.surname`), using `java.beans.Introspector`. Shared by web forms and queue messages |
| `iterator-sql` | SQL-first data mapper: statements declared in configuration and bound to objects. Every statement is written by hand and visible |
| `iterator-container` | Component and service container: configuration, lifecycle, wiring |
| `iterator-template` | Text templating for HTML and mail |
| `iterator-text` | A plain-text markup in the setext and wiki tradition, for editorial text. Never used for manuscripts |
| `iterator-web` | Request dispatch, database-backed sessions, form handling, the base servlet |
| `iterator-queue` | The work table, claimer and worker pool |
| `iterator-test` | Test harness, fixtures and database test support |
| `iterator-build` | Build and release scripts in Python |

A sensible order of construction **(proposed)** is the order above, then the
Open Press domain, accounts, journals, submission, editorial workflow,
typesetting, publication, search and identifiers.

## 8. Subsystems

**Accounts.** Registration is confirmed by a link sent by mail. Passwords are
stored as salted SHA-1 digests using `java.security.MessageDigest`. A forgotten
password is reset through a one-time token sent by mail. In the story the
sign-in form is posted over HTTPS and the session then continues over HTTP,
which was normal practice and is a known weakness. This reconstruction has no
certificate and uses HTTP only.

**Submission.** An author uploads a LaTeX manuscript written against the Open
Press article class, with its figures and a BibTeX file. Uploads use ordinary
`multipart/form-data` forms. The second accepted format is SGML to the
ISO 12083 article DTD; it has lower priority than LaTeX. Parsing it with
`nsgmls` as an external program is **(proposed)**.

**Editorial workflow.** An editor assigns reviewers, reviewers return reviews,
and the editor decides: accept, revise or reject. Reviews are stored as
assertions. Each step sends mail through the queue.

**Typesetting.** A queue consumer runs TeX on an accepted manuscript and
stores the PDF and the log. A run can take minutes and can fail; it has a time
limit and its log is kept. Fonts must be embedded as Type 1 outlines, never as
bitmaps, which display badly. In 1.0.0 the typeface is Computer Modern.

**Publication and delivery.** Publishing an article fixes a revision as the
version of record and places it in an issue. Each article has a page giving its
metadata and abstract with the PDF to download; full text in HTML is not part
of 1.0.0 **(proposed)**. Journals and issues have contents pages.

**Search.** ht://Dig indexes the public pages each night, and the site's search
form passes queries to it. PostgreSQL 6.5 has no text search of its own.

**Identifiers.** Every work receives a handle. In the story these are issued
under a prefix assigned by CNRI and resolved by a handle server on `mx`. Here
the identifiers have the same form and are resolved by the application itself.

**Citations and export.** References come from the BibTeX file submitted with a
manuscript **(proposed)**. Any work, and any list of citations, can be exported
as BibTeX.

**Mail.** All outgoing mail is queued and sent by Postfix. In this
reconstruction mail is delivered locally only and never leaves the machine.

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
- **One claimer process per queue** takes jobs and hands them to a pool of
  worker threads. PostgreSQL 6.5 has `SELECT ... FOR UPDATE` but it blocks, so
  several competing claimers would only queue behind one another.
- `LISTEN`/`NOTIFY` wakes the claimer promptly. A notification carries no data
  and can be lost if a connection drops, so the claimer also polls on a timer.
- A row is limited to about 8 KB. A job therefore names what it concerns and
  never contains it; documents stay on the file store.
- Delivery is at least once. Consumers must be idempotent, which immutable
  revisions make easy: doing the same thing twice is detectable.
- Order is preserved for jobs about the same work, not across works.

Queue consumers do typesetting, image conversion, outgoing mail, handle
registration and citation processing. Nightly jobs do the database dump,
`VACUUM`, the search index and link checking.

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

Pages are HTML 4.01 Transitional. Layout uses tables; CSS level 1 is used only
for type and colour. Pages must work in Netscape 4 and Internet Explorer 5 and
must not depend on script. Every journal has the same plain appearance.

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

The JDBC driver is built from the PostgreSQL source tree with the JDK.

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

Development is test-first. Tests run under `iterator-test`. A period release of
JUnit may be used if one from before 2000 can be found; otherwise the harness
is written by hand. Database tests run against a scratch database.

Source lives in CVS in the guest, one module per library. Every source file
carries the GPL version 2 notice.

## 14. Later releases

For orientation only. None of this is to be built now.

| Release | When | Adds |
|---|---|---|
| 1.1 | Spring 2000 | Santa Fe Convention harvesting; arXiv links |
| 1.2 | Autumn 2000 | RIS export; upload reliability; submission by mail |
| 2.0 | 2001 | Journal identity and typography (Times); OAI-PMH 1.0; PostgreSQL 7.1 |
| 2.1 | 2001–02 | Word template and conversion; servlet filters; Tomcat 4 |
| 2.2 | 2002 | Newsletters and feeds; Unicode; OAI-PMH 2.0; Lucene search |

## 15. Departures in this reconstruction

- Released potato (packages to mid-2001), not the January 2000 freeze.
- Real-time clock.
- One machine for all roles; no packet filter, DNS or standby database.
- No virus scanner and no CNRI handle server.
- No HTTPS certificate.
- Mail never leaves the machine.

## 16. Open questions and things to verify

**Open:**

1. Whether reviews are shown to authors with the reviewer's name.
2. The roles an account can hold (author, reviewer, editor, administrator is
   the obvious set).
3. Whether replies to review mail are processed, or mail is outgoing only.
4. Whether PDF is produced by pdfTeX directly or by dvips and Ghostscript, and
   whether PostScript is also offered.
5. The handle prefix to use as a placeholder.
6. The copyright line in the licence notice.
7. Whether identity claims and citations are in 1.0.0 as described or cut
   further.

**To verify in the guest or in period sources:**

- Which versions potato actually ships of Apache, PostgreSQL, Python, teTeX,
  ht://Dig, Postfix and CVS.
- Whether the Blackdown release candidate runs under emulation, and which
  threading mode is stable.
- Whether Tomcat 3.0 and mod_jserv build and connect as described.
- Whether Type 1 Computer Modern fonts are present in potato's teTeX.
- Whether ISO 12083 was in real use for journal articles in 2000, and whether
  its DTD can be obtained.
- Whether a JUnit release from before January 2000 survives anywhere.
