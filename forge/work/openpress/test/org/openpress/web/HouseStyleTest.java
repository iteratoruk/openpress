/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 Open Press
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 */
package org.openpress.web;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Dispatcher;
import com.iterator.web.Request;
import com.iterator.web.Response;
import com.iterator.web.Route;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.account.Registration;
import org.openpress.account.Resets;
import org.openpress.account.SignIns;
import org.openpress.files.FileStore;
import org.openpress.journal.Decisions;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Reviews;
import org.openpress.journal.Revisions;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Every page Open Press has, held against the house style (note
 * doc/style.txt, whose section numbers these are).  The pages are
 * made as a reader would meet them, then read by the programs our
 * readers and the W3C use: nsgmls and Lynx, which must be installed.
 */
public class HouseStyleTest extends TestCase {

    private static final String DOCTYPE =
        "<!DOCTYPE HTML PUBLIC \"-//W3C//DTD HTML 4.01//EN\"\n"
        + "        \"http://www.w3.org/TR/html4/strict.dtd\">\n";

    private Scratch scratch;

    /** The pages by a name for each, in the order they were made. */
    private List names = new ArrayList();
    private Map pages = new HashMap();

    public HouseStyleTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            makePages();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private void page(String name, Response response) {
        page(name, response.getText());
    }

    private void page(String name, String text) {
        names.add(name);
        pages.put(name, text);
    }

    /** The pages nobody designed (8). */
    private void noticePages(Templates templates) throws Exception {
        HouseNotice notice = new HouseNotice(templates);
        Dispatcher dispatcher = new Dispatcher(new Route[] {
            new Route("GET", "/elsewhere", new Action() {
                public Response answer(Request request) {
                    return Response.redirect("/works?a=1&b=2");
                }
            }),
            new Route("GET", "/fault", new Action() {
                public Response answer(Request request) throws Exception {
                    throw new Exception("for the test");
                }
            }),
        }, new Log("web", Level.ERROR, new Destination[0]), null, notice);
        page("notice, not found", dispatcher.dispatch(
                new Request("a1-7", "GET", "/nowhere", null)));
        page("notice, wrong method", dispatcher.dispatch(
                new Request("a1-7", "POST", "/elsewhere", null)));
        page("notice, elsewhere", dispatcher.dispatch(
                new Request("a1-7", "GET", "/elsewhere", null)));
        page("notice, fault", dispatcher.dispatch(
                new Request("a1-7", "GET", "/fault", null)));
        // What the dispatcher says of a body it refused.
        page("notice, too much", notice.page(413, "Too Much Was Sent",
                "What was sent is more than this address will take."));
        page("notice, unreadable", notice.page(400, "Bad Request",
                "What was sent could not be read.  If you were"
                + " sending a file, please send it again."));
        File directory = new File(scratch.root(), "errors");
        directory.mkdirs();
        notice.write(directory);
        String[] servers = { "403", "404", "500" };
        for (int i = 0; i < servers.length; i++) {
            File file = new File(directory, servers[i] + ".html");
            char[] read = new char[(int) file.length()];
            FileReader reader = new FileReader(file);
            int length = reader.read(read);
            reader.close();
            page("apache, " + servers[i], new String(read, 0, length));
        }
    }

    private static String token(Response page) {
        String mark = "name=\"token\" value=\"";
        int at = page.getText().indexOf(mark);
        return page.getText().substring(at + mark.length(),
                                        at + mark.length() + 32);
    }

    private static Map fields(String[] pairs) {
        Map fields = new HashMap();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put(pairs[i], pairs[i + 1]);
        }
        return fields;
    }

    private void makePages() throws Exception {
        Binder binder = new Binder(PostgresConverters.registry());
        Templates templates = new Templates(new File(
                System.getProperty("module.directory"),
                "web/WEB-INF/templates"), binder);
        noticePages(templates);
        Accounts accounts = new Accounts(scratch.database(), 259200);
        Works works = new Works(scratch.database(),
                                new FileStore(scratch.root()), "1999.1");
        Register register = new Register(accounts, templates, binder);
        SignIn signIn = new SignIn(new SignIns(scratch.database(), 5, 900),
                                   templates);

        // Before any journal is founded (PUBLISH-1, 6.1).
        page("home", new ShowHome(new Journals(scratch.database()),
                                  templates).answer(
                new Request("r", "GET", "/", null)));

        Request browser = new Request("r", "POST", "/", null);
        Response shown = register.answer(
                new Request("r", "GET", "/register", null));
        page("register", shown);
        page("register, refused", register.answer(browser.with(fields(
                new String[] { "token", token(register.answer(browser)),
                               "name", "", "address", "not one",
                               "password", "short", "passwordAgain", "" }))));
        page("register, sent", new ShowPage(templates,
                "account/sent.html").answer(browser));

        Registration asked = new Registration();
        asked.setName("Ada <Lovelace> & Co");
        asked.setAddress("ada@example.ac.uk");
        asked.setPassword("analytical engine");
        accounts.register(asked);
        Map sent = fields(new String[] { "token",
                (String) ObjectLiteral.read(scratch.found(
                        "select body from job where sequence ="
                        + " (select max(sequence) from job)")).get("token") });
        Confirm confirm = new Confirm(accounts, templates);
        page("confirmed", confirm.answer(
                new Request("r", "GET", "/confirm", sent)));
        page("unconfirmed", confirm.answer(
                new Request("r", "GET", "/confirm", sent)));

        page("sign in", signIn.answer(
                new Request("r", "GET", "/sign-in", null)));
        page("sign in, refused", signIn.answer(browser.with(fields(
                new String[] { "token", token(signIn.answer(browser)),
                               "address", "ada@example.ac.uk",
                               "password", "difference engine" }))));
        signIn.answer(browser.with(fields(
                new String[] { "token", token(signIn.answer(browser)),
                               "address", "ada@example.ac.uk",
                               "password", "analytical engine" })));
        Journals journals = new Journals(scratch.database());
        journals.found("stubbs", "The Stubbs Review & <Notes>");
        Submissions submissions = new Submissions(scratch.database(), works);
        Account ada = accounts.find("ada@example.ac.uk");
        submissions.submit(ada, "stubbs", paper());
        journals.appoint("stubbs", "ada@example.ac.uk");
        journals.found("logic", "Oxford Logic Papers");
        journals.appoint("logic", "ada@example.ac.uk");
        Reviews reviews = new Reviews(scratch.database(), 2592000);
        ShowAccount showAccount = new ShowAccount(accounts, submissions,
                journals, reviews, templates);
        page("account", showAccount.answer(browser));

        Resets resets = new Resets(scratch.database(), 86400, 3, 86400);
        Forgotten forgotten = new Forgotten(resets, templates);
        Reset reset = new Reset(resets, templates);
        Request stranger = new Request("r", "POST", "/", null);
        page("forgotten", forgotten.answer(
                new Request("r", "GET", "/forgotten", null)));
        page("forgotten, refused", forgotten.answer(stranger.with(fields(
                new String[] { "token", token(forgotten.answer(stranger)),
                               "address", "" }))));
        page("forgotten, sent", new ShowPage(templates,
                "account/forgotten-sent.html").answer(stranger));
        resets.ask("ada@example.ac.uk");
        String link = (String) ObjectLiteral.read(scratch.found(
                "select body from job where sequence ="
                + " (select max(sequence) from job)")).get("token");
        page("reset", reset.answer(new Request("r", "GET", "/reset/" + link,
                fields(new String[] { "reset", link }))));
        page("reset, refused", reset.answer(stranger.with(fields(
                new String[] { "reset", link, "token",
                               token(forgotten.answer(stranger)),
                               "password", "short",
                               "passwordAgain", "short" }))));
        page("reset, unusable", reset.answer(new Request("r", "GET",
                "/reset/none", fields(new String[] { "reset", "none" }))));
        page("reset, done", new ShowPage(templates,
                "account/reset-done.html").answer(stranger));

        Map named = fields(new String[] { "prefix", "1999.1",
                                          "number", "0001" });
        Typesettings typesettings = new Typesettings(scratch.database(),
                                                     works);
        ShowWork showWork = new ShowWork(works, submissions, reviews,
                new org.openpress.journal.Decisions(scratch.database()),
                new org.openpress.journal.Revisions(scratch.database(), works),
                    new org.openpress.journal.Rounds(scratch.database()),
                    new org.openpress.journal.Publications(scratch.database()), new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    new org.openpress.journal.Retractions(scratch.database()),
                    new org.openpress.journal.Withholdings(scratch.database()),
                    new org.openpress.citation.Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts,
                typesettings, templates);
        page("work", showWork.answer(browser.with(named)));
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(1);
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("paper.pdf");
        typesetting.setPages(new Integer(12));
        typesettings.record(typesetting);
        page("work, typeset", showWork.answer(browser.with(named)));
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setOutcome(Typesetting.FAILED);
        typesetting.setReason("TeX stopped at an error: ! Undefined control"
                              + " sequence. (l.3 \\foo <&>)");
        typesetting.setProof(null);
        typesetting.setPages(null);
        typesettings.record(typesetting);
        page("work, not typeset", showWork.answer(browser.with(named)));

        ShowSubmissions showSubmissions = new ShowSubmissions(journals,
                new org.openpress.journal.Listings(scratch.database()),
                accounts, templates);
        page("submissions", showSubmissions.answer(browser.with(fields(
                new String[] { "journal", "stubbs" }))));
        page("submissions, none", showSubmissions.answer(browser.with(fields(
                new String[] { "journal", "logic" }))));

        reviewPages(templates, accounts, journals, works, submissions,
                    reviews, showWork, showAccount, named);

        Submit submit = new Submit(submissions, journals, accounts,
                                   templates);
        Request reader = new Request("r", "GET", "/submit", null);
        SignedIn.signIn(reader.beginSession(), ada);
        page("submit", submit.answer(reader));
        page("submit, refused", submit.answer(browser.with(fields(
                new String[] { "token", token(submit.answer(browser)),
                               "journal", "none", "title", "",
                               "byline", "" }))));
    }

    /**
     * The pages of review (REVIEW-1).  The paper is Ada's, so another
     * editor asks, and a third person answers.
     */
    private void reviewPages(Templates templates, Accounts accounts,
            Journals journals, Works works, Submissions submissions,
            Reviews reviews, ShowWork showWork, ShowAccount showAccount,
            Map named) throws Exception {
        Account grace = JournalsTest.open(scratch, accounts, "Grace Hopper",
                                          "grace@example.ac.uk");
        Account charles = JournalsTest.open(scratch, accounts,
                "Charles <Babbage> & Son", "charles@example.ac.uk");
        journals.appoint("stubbs", "grace@example.ac.uk");
        Work work = works.find("1999.1/0001");
        Decisions decisions = new Decisions(scratch.database());
        AskReviewers askReviewers = new AskReviewers(works, reviews,
                decisions, accounts, templates);
        AnswerRequest answerRequest = new AnswerRequest(reviews, works,
                submissions, accounts, templates);

        Request editor = new Request("r", "POST", "/", named);
        SignedIn.signIn(editor.beginSession(), grace);
        page("work, for an editor", showWork.answer(editor));
        Request looking = new Request("r", "GET", "/", named);
        SignedIn.signIn(looking.beginSession(), grace);
        page("reviewers", askReviewers.answer(looking));
        page("reviewers, refused", askReviewers.answer(editor.with(fields(
                new String[] { "token", token(askReviewers.answer(editor)),
                               "name", "", "address", "<nowhere>" }))));

        String[] tokens = new String[3];
        String[] asked = { "Charles <Babbage>", "c.babbage@example.org",
                           "Mary Somerville & Co", "mary@example.org",
                           "George Boole", "boole@example.org" };
        for (int i = 0; i < tokens.length; i++) {
            reviews.ask(grace, work, asked[2 * i], asked[2 * i + 1]);
            tokens[i] = (String) ObjectLiteral.read(scratch.found(
                    "select body from job where sequence ="
                    + " (select max(sequence) from job)")).get("token");
        }
        Request reviewer = new Request("r", "POST", "/", fields(
                new String[] { "request", tokens[0] }));
        SignedIn.signIn(reviewer.beginSession(), charles);
        Request reading = new Request("r", "GET", "/", fields(
                new String[] { "request", tokens[0] }));
        SignedIn.signIn(reading.beginSession(), charles);
        page("review", answerRequest.answer(reading));
        page("review, refused", answerRequest.answer(reviewer.with(fields(
                new String[] { "token",
                               token(answerRequest.answer(reviewer)) }))));
        reviews.answer(tokens[0], charles, true);
        reviews.answer(tokens[1], charles, false);
        page("reviewers, asked", askReviewers.answer(looking));
        page("review, unusable", answerRequest.answer(reading));
        page("review, declined", new ShowPage(templates,
                "review/declined.html").answer(reading));
        page("account, reviewing", showAccount.answer(reading));

        // Returning a review (REVIEW-2).
        WriteReview writeReview = new WriteReview(works, reviews,
                new org.openpress.journal.Rounds(scratch.database()), accounts,
                                                  templates);
        Request asking = new Request("r", "GET", "/", named);
        SignedIn.signIn(asking.beginSession(), charles);
        Request writing = new Request("r", "POST", "/", named);
        SignedIn.signIn(writing.beginSession(), charles);
        page("work, for a reviewer", showWork.answer(asking));
        page("write review", writeReview.answer(asking));
        page("write review, refused", writeReview.answer(writing.with(fields(
                new String[] { "token", token(writeReview.answer(writing)),
                               "show", "pressed", "report", "" }))));
        String report = "A <careful> paper & a *good* one.\n\n"
                        + "The second table\n----------------\n\n"
                        + "> does not\n> add up\n\n* one\n* two\n\n"
                        + "    10 + 10 = 30\n\nSee http://example.org/a?b&c";
        String note = "I know <him> & his work.";
        page("write review, shown", writeReview.answer(writing.with(fields(
                new String[] { "token", token(writeReview.answer(writing)),
                               "show", "pressed", "recommendation", "revise",
                               "report", report, "note", note }))));
        page("write review, changed", writeReview.answer(writing.with(fields(
                new String[] { "token", token(writeReview.answer(writing)),
                               "sign", "pressed", "shown", "0123",
                               "recommendation", "revise",
                               "report", report, "note", note }))));
        int number = reviews.sign(charles, work, "revise", report,
                                  note).getAssertionNo();
        Map numbered = new HashMap(named);
        numbered.put("review", String.valueOf(number));
        Request readingIt = new Request("r", "GET", "/", numbered);
        SignedIn.signIn(readingIt.beginSession(), grace);
        page("review returned", new ShowReview(works, reviews, accounts,
                templates).answer(readingIt));
        page("work, reviewed", showWork.answer(asking));
        page("reviewers, reviewed", askReviewers.answer(looking));

        // The decision (DECISION-1).
        Revisions revisions = new Revisions(scratch.database(), works);
        DecideWork decideWork = new DecideWork(works, submissions, reviews,
                decisions, revisions, accounts, templates);
        page("decide", decideWork.answer(looking));
        page("decide, refused", decideWork.answer(editor.with(fields(
                new String[] { "token", token(decideWork.answer(editor)),
                               "show", "pressed", "words", "" }))));
        String words = "Dear <Ada> & Co,\n\nWe *should* like to publish"
                       + " this.\n\n> the second table\n\nmust add up.";
        page("decide, shown", decideWork.answer(editor.with(fields(
                new String[] { "token", token(decideWork.answer(editor)),
                               "show", "pressed", "decision", "revise",
                               "words", words }))));
        page("decide, changed", decideWork.answer(editor.with(fields(
                new String[] { "token", token(decideWork.answer(editor)),
                               "sign", "pressed", "shown", "0123",
                               "decision", "revise", "words", words }))));
        int decided = decisions.decide(grace, work, "revise",
                                       words).getAssertionNo();
        Map numberedDecision = new HashMap(named);
        numberedDecision.put("decision", String.valueOf(decided));
        Request readingDecision = new Request("r", "GET", "/",
                                              numberedDecision);
        SignedIn.signIn(readingDecision.beginSession(), grace);
        page("decision", new ShowDecision(works, decisions, revisions,
                accounts, templates).answer(readingDecision));
        page("work, decided", showWork.answer(looking));
        page("reviewers, decided", askReviewers.answer(looking));

        // The revised paper (REVISE-1).  Ada Lovelace submitted it.
        Account ada = accounts.find("ada@example.ac.uk");
        ReviseWork reviseWork = new ReviseWork(works, submissions, decisions,
                revisions, accounts, templates);
        Request author = new Request("r", "POST", "/", named);
        SignedIn.signIn(author.beginSession(), ada);
        Request authorLooking = new Request("r", "GET", "/", named);
        SignedIn.signIn(authorLooking.beginSession(), ada);
        page("work, awaiting revision", showWork.answer(authorLooking));
        Request authorReading = new Request("r", "GET", "/",
                                            numberedDecision);
        SignedIn.signIn(authorReading.beginSession(), ada);
        page("decision, for its author", new ShowDecision(works, decisions,
                revisions, accounts, templates).answer(authorReading));
        page("revise", reviseWork.answer(authorLooking));
        page("revise, refused", reviseWork.answer(author.with(fields(
                new String[] { "token", token(reviseWork.answer(author)),
                               "show", "pressed", "title", "",
                               "byline", "", "reply", "" }))));
        String reply = "Dear <Grace> & Co,\n\nThe second table *now*"
                       + " adds up.\n\n> must add up\n\nIt does.";
        String[] revised = { "show", "pressed",
                "title", "On the <Motion> of Particles & Waves, Revised",
                "abstract", "We find that they are <small>.",
                "byline", "A. N. Fenwick\nSiobhan O'Brien\n",
                "reply", reply };
        Map shown = fields(revised);
        shown.put("token", token(reviseWork.answer(author)));
        page("revise, shown", reviseWork.answer(author.with(shown)));
        Map changed = fields(revised);
        changed.remove("show");
        changed.put("send", "pressed");
        changed.put("shown", "0123");
        changed.put("token", token(reviseWork.answer(author)));
        page("revise, changed", reviseWork.answer(author.with(changed)));
        revisions.revise(ada, work, paper(), reply);
        Map numberedReply = new HashMap(named);
        numberedReply.put("reply", scratch.found(
                "select assertion_no from op_reply"));
        Request readingReply = new Request("r", "GET", "/", numberedReply);
        SignedIn.signIn(readingReply.beginSession(), grace);
        page("reply", new ShowReply(works, revisions, accounts,
                templates).answer(readingReply));
        page("work, revised", showWork.answer(looking));
        page("decide, revised", decideWork.answer(looking));
        // Revision 2 would not typeset, and may be mended.
        Typesettings typesettings = new Typesettings(scratch.database(),
                                                     works);
        Typesetting failed = new Typesetting();
        failed.setTypesettingNo(typesettings.next());
        failed.setWorkNo(work.getWorkNo());
        failed.setRevisionNo(2);
        failed.setOutcome(Typesetting.FAILED);
        failed.setReason("TeX stopped at an error.");
        typesettings.record(failed);
        page("revise, to mend a proof", reviseWork.answer(authorLooking));

        // The second round (ROUND-1): Charles Babbage reviewed the
        // first version and may be asked again.
        page("reviewers, second round", askReviewers.answer(looking));
        page("rounds", new ShowRounds(works,
                new org.openpress.journal.Rounds(scratch.database()),
                accounts, templates).answer(looking));

        // Passing for press (PRESS-1).  The paper is accepted while
        // its latest revision has no proof; then it has one.
        org.openpress.journal.Passings passings =
                new org.openpress.journal.Passings(scratch.database());
        PassForPress passForPress = new PassForPress(works, passings,
                                                     accounts, templates);
        decisions.decide(grace, works.find("1999.1/0001"), "accept",
                         "We shall be <glad> to publish it.");
        page("revise, final copy", reviseWork.answer(authorLooking));
        page("work, accepted", showWork.answer(authorLooking));
        page("press, no proof", passForPress.answer(authorLooking));
        Typesetting proof = new Typesetting();
        proof.setTypesettingNo(typesettings.next());
        proof.setWorkNo(work.getWorkNo());
        proof.setRevisionNo(2);
        proof.setOutcome(Typesetting.TYPESET);
        proof.setProof("paper.pdf");
        proof.setPages(new Integer(12));
        typesettings.record(proof);
        page("press", passForPress.answer(authorLooking));
        page("press, refused", passForPress.answer(author.with(fields(
                new String[] { "token", token(passForPress.answer(author)),
                               "shown", "0123" }))));
        passings.pass(ada, works.find("1999.1/0001"),
                      proof.getTypesettingNo());
        page("passed", passForPress.answer(looking));
        page("work, passed", showWork.answer(authorLooking));

        // Publication (PUBLISH-1).  Grace Hopper opens the first issue
        // of the journal and publishes the paper in it; then anybody
        // reads.
        org.openpress.journal.Issues issues =
                new org.openpress.journal.Issues(scratch.database());
        org.openpress.journal.Publications publications =
                new org.openpress.journal.Publications(scratch.database());
        OpenIssue openIssue = new OpenIssue(journals, issues, accounts,
                                            templates);
        ShowJournal showJournal = new ShowJournal(journals, issues, accounts,
                                                  templates);
        ShowIssue showIssue = new ShowIssue(issues, publications, templates);
        PublishWork publishWork = new PublishWork(works, submissions,
                publications, passings, new org.openpress.journal.Withdrawals(scratch.database()),
                    accounts, templates);
        Map atJournal = fields(new String[] { "journal", "stubbs" });
        Map atIssue = fields(new String[] { "journal", "stubbs",
                                            "volume", "1", "issue", "1" });
        Request anybody = new Request("r", "GET", "/", atJournal);
        Request opening = new Request("r", "POST", "/", atJournal);
        SignedIn.signIn(opening.beginSession(), grace);
        Request openingLooking = new Request("r", "GET", "/", atJournal);
        SignedIn.signIn(openingLooking.beginSession(), grace);
        page("journal, no issue", showJournal.answer(anybody));
        page("publish, no issue", publishWork.answer(looking));
        page("issues, first", openIssue.answer(openingLooking));
        page("issues, refused", openIssue.answer(opening.with(fields(
                new String[] { "token", token(openIssue.answer(opening)),
                               "year", "<MM>" }))));
        issues.open(grace, journals.named("stubbs"), null, "2000");
        page("issues", openIssue.answer(openingLooking));
        page("issue, empty", showIssue.answer(
                new Request("r", "GET", "/", atIssue)));
        page("publish", publishWork.answer(looking));
        publications.publish(grace, works.find("1999.1/0001"));
        page("work, published", showWork.answer(
                new Request("r", "GET", "/", named)));
        // The entries the article cites, beside its proof (CITE-2).
        works.getStore().store("typeset/" + publications.ofWork(
                works.find("1999.1/0001").getWorkNo()).getTypesettingNo()
                + "/references.bib", scratch.written("references.bib",
                "@book{francis1851, author = {John Francis},\n"
                + "  title = {A History of the English Railway:"
                + " 1820--1845},\n"
                + "  publisher = {Longman, Brown, Green \\& Longmans},\n"
                + "  address = {London}, year = 1851}\n"
                + "@article{reed1975, author = {Reed, M. C. and others},\n"
                + "  title = {Investment in Railways},\n"
                + "  journal = {Economic History Review}, volume = 28,\n"
                + "  number = 2, pages = {1--20}, year = 1975}\n"));
        page("work, published, with references", showWork.answer(
                new Request("r", "GET", "/", named)));
        page("work, published, for its author",
             showWork.answer(authorLooking));

        // Who its authors are (IDENT-1): Grace Hopper says, for the
        // editors.
        org.openpress.identity.Identities identities =
            new org.openpress.identity.Identities(scratch.database(),
                                                  "1999.2");
        IdentifyAuthors identifyAuthors = new IdentifyAuthors(works,
                submissions, identities, accounts, templates);
        Request identifyingLooking = new Request("r", "GET", "/", named);
        SignedIn.signIn(identifyingLooking.beginSession(), grace);
        Request identifying = new Request("r", "POST", "/", named);
        SignedIn.signIn(identifying.beginSession(), grace);
        // What its submitter proposes, and what a reader claims
        // (IDENT-2).
        Request proposing = new Request("r", "GET", "/", named);
        SignedIn.signIn(proposing.beginSession(), ada);
        page("authors, proposing", identifyAuthors.answer(proposing));
        identities.propose(ada, works.find("1999.1/0001"), "1",
                org.openpress.identity.Identities.NEW, null,
                "O'Brien & <Sons>");
        page("authors, proposed", identifyAuthors.answer(proposing));
        ClaimAuthorship claimAuthorship = new ClaimAuthorship(works,
                identities, accounts, templates);
        page("claim", claimAuthorship.answer(identifyingLooking));
        identities.claim(grace, works.find("1999.1/0001"), "2");
        page("claim, made", claimAuthorship.answer(identifyingLooking));
        page("authors", identifyAuthors.answer(identifyingLooking));
        page("authors, refused", identifyAuthors.answer(identifying.with(
                fields(new String[] {
                    "token", token(identifyAuthors.answer(identifying)),
                    "place", "2", "who", "handle",
                    "handle", "1999.2/<9>", "name", "O'Brien & <Sons>" }))));
        identities.identify(grace, works.find("1999.1/0001"), "1",
                org.openpress.identity.Identities.SUBMITTER, null, null);
        identities.identify(grace, works.find("1999.1/0001"), "2",
                org.openpress.identity.Identities.NEW, null,
                "Siobhan O'Brien & <Daughters>");
        page("authors, identified",
             identifyAuthors.answer(identifyingLooking));
        // The person objects, and an editor upholds it (IDENT-2, 5).
        Map firstName = new HashMap(named);
        firstName.put("place", "1");
        Request objecting = new Request("r", "GET", "/", firstName);
        SignedIn.signIn(objecting.beginSession(), ada);
        ObjectToAuthorship objectToAuthorship = new ObjectToAuthorship(
                works, identities, accounts, templates);
        page("objection", objectToAuthorship.answer(objecting));
        identities.object(ada, works.find("1999.1/0001"), "1",
                          "Not <me> & never was.");
        page("objection, made", objectToAuthorship.answer(objecting));
        page("authors, objected",
             identifyAuthors.answer(identifyingLooking));
        page("claim, objected", claimAuthorship.answer(proposing));
        identities.uphold(grace, works.find("1999.1/0001"), "1",
                          "It <is> you & nobody else.");
        page("objection, upheld", objectToAuthorship.answer(objecting));
        page("person", new ShowPerson(identities, templates).answer(
                new Request("r", "GET", "/", fields(new String[] {
                    "prefix", "1999.2", "number", "0002" }))));
        // What is stated of the records of a person (IDENT-3, 8):
        // nothing yet, and the editor may join another to it.
        SamePerson samePerson = new SamePerson(identities, accounts,
                                               templates);
        Request statements = new Request("r", "GET", "/",
                fields(new String[] {
                    "prefix", "1999.2", "number", "0002" }));
        SignedIn.signIn(statements.beginSession(), grace);
        page("same, none", samePerson.answer(statements));
        // The record the editor made is claimed by its person
        // (IDENT-2, 6).
        Account siobhan = JournalsTest.open(scratch, accounts,
                "Siobhan <O'Brien>", "siobhan@example.ac.uk");
        ClaimRecord claimRecord = new ClaimRecord(identities, accounts,
                                                  templates);
        Map ofRecord = fields(new String[] {
                "prefix", "1999.2", "number", "0002" });
        Request claimingRecord = new Request("r", "GET", "/", ofRecord);
        SignedIn.signIn(claimingRecord.beginSession(), siobhan);
        Request answeringRecord = new Request("r", "GET", "/", ofRecord);
        SignedIn.signIn(answeringRecord.beginSession(), grace);
        page("record claim", claimRecord.answer(claimingRecord));
        identities.claimRecord(siobhan, identities.record("1999.2/0002"));
        page("record claim, made", claimRecord.answer(claimingRecord));
        page("record claim, for an editor",
             claimRecord.answer(answeringRecord));
        identities.answerRecordClaim(grace,
                identities.record("1999.2/0002"), true);
        page("person, joined", new ShowPerson(identities, templates).answer(
                new Request("r", "GET", "/", ofRecord)));
        page("same", samePerson.answer(statements));
        // The holder of a second account says that the record of
        // the first author is theirs too, and its holder is asked
        // (IDENT-3, 5).
        Account again = JournalsTest.open(scratch, accounts,
                "A. A. <Lovelace>", "aal@example.ac.uk");
        Map ofHolder = fields(new String[] {
                "prefix", "1999.2", "number", "0001" });
        Request claimingHeld = new Request("r", "GET", "/", ofHolder);
        SignedIn.signIn(claimingHeld.beginSession(), again);
        page("record claim, of an account",
             claimRecord.answer(claimingHeld));
        identities.claimRecord(again, identities.record("1999.2/0001"));
        Request answeringHeld = new Request("r", "GET", "/", ofHolder);
        SignedIn.signIn(answeringHeld.beginSession(), ada);
        page("record claim, for its holder",
             claimRecord.answer(answeringHeld));
        page("work, published, authors identified", showWork.answer(
                new Request("r", "GET", "/", named)));
        page("issue", showIssue.answer(new Request("r", "GET", "/", atIssue)));
        page("journal", showJournal.answer(anybody));
        page("journal, for an editor", showJournal.answer(openingLooking));
        page("passed, published", passForPress.answer(
                new Request("r", "GET", "/", named)));
        page("home, with journals", new ShowHome(journals, templates).answer(
                new Request("r", "GET", "/", null)));

        // Corrections (CORRECT-1).  Ada Lovelace proposes one, which
        // Grace Hopper declines; then another, which she publishes;
        // and Grace Hopper signs one of the editors' own.
        org.openpress.journal.Corrections corrections =
                new org.openpress.journal.Corrections(scratch.database());
        ProposeCorrection proposeCorrection = new ProposeCorrection(works,
                corrections, publications, accounts, templates);
        ShowCorrection showCorrection = new ShowCorrection(works,
                corrections, publications, accounts, templates);
        page("correct", proposeCorrection.answer(authorLooking));
        page("correct, for an editor", proposeCorrection.answer(looking));
        page("correct, refused", proposeCorrection.answer(author.with(fields(
                new String[] { "token",
                               token(proposeCorrection.answer(author)),
                               "show", "pressed", "words", "" }))));
        String wrong = "In <Table 2> the figure is 412 & not *421*.\n\n>"
                       + " must add up\n\nIt does now.";
        page("correct, shown", proposeCorrection.answer(author.with(fields(
                new String[] { "token",
                               token(proposeCorrection.answer(author)),
                               "show", "pressed", "words", wrong }))));
        page("correct, changed", proposeCorrection.answer(author.with(fields(
                new String[] { "token",
                               token(proposeCorrection.answer(author)),
                               "sign", "pressed", "shown", "0123",
                               "words", wrong }))));
        Work article = works.find("1999.1/0001");
        int first = corrections.propose(ada, article, wrong)
                               .getAssertionNo();
        page("correct, waiting", proposeCorrection.answer(authorLooking));
        Map numberedCorrection = new HashMap(named);
        numberedCorrection.put("correction", String.valueOf(first));
        Request answering = new Request("r", "POST", "/", numberedCorrection);
        SignedIn.signIn(answering.beginSession(), grace);
        Request answeringLooking = new Request("r", "GET", "/",
                                               numberedCorrection);
        SignedIn.signIn(answeringLooking.beginSession(), grace);
        Request proposer = new Request("r", "GET", "/", numberedCorrection);
        SignedIn.signIn(proposer.beginSession(), ada);
        page("correction, for an editor",
             showCorrection.answer(answeringLooking));
        page("correction, for its author", showCorrection.answer(proposer));
        page("correction, refused", showCorrection.answer(answering.with(
                fields(new String[] { "token",
                        token(showCorrection.answer(answering)),
                        "answer", "decline", "reason", "" }))));
        page("work, correction proposed", showWork.answer(authorLooking));
        corrections.decline(grace, article, first,
                            "This <changes> the *argument* & more.");
        page("correction, declined", showCorrection.answer(proposer));
        int second = corrections.propose(ada, article, wrong)
                                .getAssertionNo();
        corrections.publish(grace, article, second);
        corrections.correct(grace, article, "The <running> head was wrong.");
        Map publishedCorrection = new HashMap(named);
        publishedCorrection.put("correction", String.valueOf(second));
        page("correction, published", showCorrection.answer(
                new Request("r", "GET", "/", publishedCorrection)));
        page("work, corrected", showWork.answer(
                new Request("r", "GET", "/", named)));
        page("work, corrected, for its author",
             showWork.answer(authorLooking));
        page("work, corrected, for an editor", showWork.answer(looking));
        page("issue, corrected", showIssue.answer(
                new Request("r", "GET", "/", atIssue)));

        // Withdrawal (WITHDRAW-1).  Ada Lovelace submits a second
        // paper and withdraws it, and a third, which she asks the
        // editors to release once she has passed its proof for press.
        org.openpress.journal.Withdrawals withdrawals =
                new org.openpress.journal.Withdrawals(scratch.database());
        WithdrawWork withdrawWork = new WithdrawWork(works, submissions,
                withdrawals, accounts, templates);
        Work secondPaper = submissions.submit(ada, "stubbs", paper());
        Map namedSecond = fields(new String[] { "prefix", "1999.1",
                                                "number", "0002" });
        Request withdrawer = new Request("r", "POST", "/", namedSecond);
        SignedIn.signIn(withdrawer.beginSession(), ada);
        Request withdrawerLooking = new Request("r", "GET", "/",
                                                namedSecond);
        SignedIn.signIn(withdrawerLooking.beginSession(), ada);
        page("work, that may be withdrawn",
             showWork.answer(withdrawerLooking));
        page("withdraw", withdrawWork.answer(withdrawerLooking));
        page("withdraw, refused", withdrawWork.answer(withdrawer.with(fields(
                new String[] { "token",
                               token(withdrawWork.answer(withdrawer)),
                               "words", "It is <not> ready & *never*"
                                        + " was." }))));
        withdrawals.withdraw(ada, secondPaper,
                             "It is <not> ready & *never* was.");
        page("withdrawn", withdrawWork.answer(withdrawerLooking));
        page("work, withdrawn", showWork.answer(withdrawerLooking));

        Work thirdPaper = submissions.submit(ada, "stubbs", paper());
        Typesetting thirdProof = new Typesetting();
        thirdProof.setTypesettingNo(typesettings.next());
        thirdProof.setWorkNo(thirdPaper.getWorkNo());
        thirdProof.setRevisionNo(1);
        thirdProof.setOutcome(Typesetting.TYPESET);
        thirdProof.setProof("paper.pdf");
        thirdProof.setPages(new Integer(12));
        typesettings.record(thirdProof);
        decisions.decide(grace, thirdPaper, "accept", "We shall publish it.");
        passings.pass(ada, works.find("1999.1/0003"),
                      thirdProof.getTypesettingNo());
        Map namedThird = fields(new String[] { "prefix", "1999.1",
                                               "number", "0003" });
        Request asker = new Request("r", "POST", "/", namedThird);
        SignedIn.signIn(asker.beginSession(), ada);
        Request askerLooking = new Request("r", "GET", "/", namedThird);
        SignedIn.signIn(askerLooking.beginSession(), ada);
        Request releaser = new Request("r", "GET", "/", namedThird);
        SignedIn.signIn(releaser.beginSession(), grace);
        page("withdraw, to ask", withdrawWork.answer(askerLooking));
        page("withdraw, to ask, refused", withdrawWork.answer(asker.with(
                fields(new String[] { "token",
                        token(withdrawWork.answer(asker)),
                        "agreed", "yes", "words", "" }))));
        withdrawals.withdraw(ada, works.find("1999.1/0003"),
                             "A <better> offer & no more.");
        page("withdrawn, asked", withdrawWork.answer(askerLooking));
        page("withdrawn, asked, for an editor",
             withdrawWork.answer(releaser));
        page("work, withdrawal asked", showWork.answer(releaser));
        page("publish, withdrawal asked", publishWork.answer(releaser));
        withdrawals.release(grace, works.find("1999.1/0003"));
        page("withdrawn, released", withdrawWork.answer(askerLooking));

        // Retraction (RETRACT-1).  Grace Hopper retracts the first
        // article for the editors.
        org.openpress.journal.Retractions retractions =
                new org.openpress.journal.Retractions(scratch.database());
        RetractArticle retractArticle = new RetractArticle(works,
                retractions, publications, accounts, templates);
        Request retractor = new Request("r", "POST", "/", named);
        SignedIn.signIn(retractor.beginSession(), grace);
        String notice = "Its <second> table was *not* the authors' & they"
                        + " said so.\n\n> must be their own";
        page("retract", retractArticle.answer(looking));
        page("retract, refused", retractArticle.answer(retractor.with(fields(
                new String[] { "token",
                               token(retractArticle.answer(retractor)),
                               "show", "pressed", "words", "" }))));
        page("retract, shown", retractArticle.answer(retractor.with(fields(
                new String[] { "token",
                               token(retractArticle.answer(retractor)),
                               "show", "pressed", "words", notice }))));
        page("retract, changed", retractArticle.answer(retractor.with(fields(
                new String[] { "token",
                               token(retractArticle.answer(retractor)),
                               "sign", "pressed", "shown", "0123",
                               "words", notice }))));
        retractions.retract(grace, works.find("1999.1/0001"), notice);
        page("retraction", retractArticle.answer(
                new Request("r", "GET", "/", named)));
        page("work, retracted", showWork.answer(
                new Request("r", "GET", "/", named)));
        page("work, retracted, for an editor", showWork.answer(looking));
        page("issue, retracted", showIssue.answer(
                new Request("r", "GET", "/", atIssue)));

        // Withholding (WITHHOLD-1).  The press withholds the text of
        // the first article.
        new org.openpress.journal.Withholdings(scratch.database()).withhold(
                "1999.1/0001", "Withheld on <legal> advice & *not*"
                               + " retracted.\n\nNothing is deleted.");
        page("work, withheld", showWork.answer(
                new Request("r", "GET", "/", named)));
        page("work, withheld, for its author",
             showWork.answer(authorLooking));
        page("issue, withheld", showIssue.answer(
                new Request("r", "GET", "/", atIssue)));

        // The editors' list in its parts (EDITOR-2), with three more
        // papers: for Grace Hopper, and for Ada, whose own the first
        // three are.
        Work unread = submissions.submit(charles, "stubbs", paper());
        Work underReview = submissions.submit(charles, "stubbs", paper());
        Work sentBack = submissions.submit(charles, "stubbs", paper());
        reviews.ask(grace, underReview, "A <Reader>",
                    "reader@example.invalid");
        decisions.decide(grace, sentBack, "revise", "Shorten <it> & send.");
        ShowSubmissions divided = new ShowSubmissions(journals,
                new org.openpress.journal.Listings(scratch.database()),
                accounts, templates);
        Map atList = fields(new String[] { "journal", "stubbs" });
        Request listReader = new Request("r", "GET", "/", atList);
        SignedIn.signIn(listReader.beginSession(), grace);
        page("submissions, divided", divided.answer(listReader));
        Request ownReader = new Request("r", "GET", "/", atList);
        SignedIn.signIn(ownReader.beginSession(), ada);
        page("submissions, with one's own", divided.answer(ownReader));

        // The search (SEARCH-1), with a script in the place of htsearch.
        Search search = new Search(new org.openpress.search.Finder(
                org.openpress.search.FinderTest.program(), 20), templates,
                new com.iterator.commons.log.Log("web",
                        com.iterator.commons.log.Level.INFO,
                        new com.iterator.commons.log.Destination[0]));
        page("search", search.answer(new Request("r", "GET", "/search",
                fields(new String[] {}))));
        page("search, found", search.answer(new Request("r", "GET",
                "/search", fields(new String[] { "words", "railway" }))));
        page("search, a later page", search.answer(new Request("r", "GET",
                "/search", fields(new String[] { "words", "railway",
                                                 "page", "2" }))));
        page("search, nothing found", search.answer(new Request("r", "GET",
                "/search", fields(new String[] { "words",
                                                 "turnips <b> & \"so\"" }))));
        page("search, out of order", search.answer(new Request("r", "GET",
                "/search", fields(new String[] { "words", "anything" }))));

        // A citation between two articles (CITE-3): a paper of Ada's
        // whose references name the first article is published.
        Work citing = submissions.submit(ada, "stubbs", paper());
        Typesetting citingProof = new Typesetting();
        citingProof.setTypesettingNo(typesettings.next());
        citingProof.setWorkNo(citing.getWorkNo());
        citingProof.setRevisionNo(1);
        citingProof.setOutcome(Typesetting.TYPESET);
        citingProof.setProof("paper.pdf");
        citingProof.setPages(new Integer(2));
        works.getStore().store("typeset/" + citingProof.getTypesettingNo()
                + "/references.bib", scratch.written("citing.bib",
                "@article{1999.1/0001, author = {A. N. Fenwick},\n"
                + "  title = {{On the Motion of Particles \\& Waves}},\n"
                + "  handle = {1999.1/0001}}\n"
                + "@book{newton1687, author = {Isaac Newton},\n"
                + "  title = {Principia}, year = 1687}\n"));
        typesettings.record(citingProof);
        decisions.decide(grace, works.find(citing.getHandle()), "accept",
                         "Gladly.");
        passings.pass(ada, works.find(citing.getHandle()),
                      citingProof.getTypesettingNo());
        publications.publish(grace, works.find(citing.getHandle()));
        page("work, published, citing", showWork.answer(
                new Request("r", "GET", "/", fields(new String[] {
                    "prefix", "1999.1",
                    "number", citing.getHandle().substring(7) }))));
        page("work, withheld, cited", showWork.answer(
                new Request("r", "GET", "/", named)));
    }

    private Manuscript paper() {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle("On the <Motion> of Particles & Waves");
        manuscript.setAbstract("We find that they are <small>.");
        manuscript.addAuthor("A. N. Fenwick", "University of Oxford");
        manuscript.addAuthor("Siobhan O'Brien", null);
        manuscript.addFile("paper.tex",
                           scratch.written("upload1", "\\title{Particles}\n"));
        return manuscript;
    }

    private String text(String name) {
        return (String) pages.get(name);
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0;
                at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }

    /** Runs a command of the shell; gives what it printed and its status. */
    private static String[] run(String command) throws Exception {
        Process process = Runtime.getRuntime().exec(
                new String[] { "/bin/sh", "-c", command + " 2>&1" });
        BufferedReader printed = new BufferedReader(
                new InputStreamReader(process.getInputStream()));
        StringBuffer all = new StringBuffer();
        for (String line = printed.readLine(); line != null;
                line = printed.readLine()) {
            all.append(line).append('\n');
        }
        return new String[] { all.toString(),
                              String.valueOf(process.waitFor()) };
    }

    private File written(String name) throws Exception {
        File file = new File(scratch.root(), "page.html");
        FileWriter writer = new FileWriter(file);
        writer.write(text(name));
        writer.close();
        return file;
    }

    public void testThereAreAllThePages() {
        assertEquals(160, names.size());
    }

    /** 8: the pages are the ones meant. */
    public void testThePagesNobodyDesignedShowIt() {
        assert(text("notice, not found").indexOf("<h1>Not Found</h1>") > 0);
        assert(text("notice, not found").indexOf(
                "<p>There is nothing at this address.</p>") > 0);
        assert(text("notice, wrong method").indexOf(
                "<h1>Method Not Allowed</h1>") > 0);
        // 8.1: the sentence is HTML already and is not escaped again.
        assert(text("notice, elsewhere").indexOf("<p>The page you want is"
                + " <a href=\"/works?a=1&amp;b=2\">here</a>.</p>") > 0);
        assert(text("notice, fault").indexOf("please quote a1-7.</p>") > 0);
        assert(text("notice, fault").indexOf("for the test") < 0);
        assert(text("notice, too much").indexOf(
                "<h1>Too Much Was Sent</h1>") > 0);
        assert(text("notice, unreadable").indexOf("<h1>Bad Request</h1>")
               > 0);
        // 8.3
        String more = "<a href=\"/sign-in\">sign in</a>";
        assert(text("notice, not found").indexOf(more) > 0);
        assert(text("apache, 404").indexOf(more) > 0);
        assert(text("notice, fault").indexOf(more) < 0);
        assert(text("apache, 403").indexOf(more) < 0);
        // 8.4
        assert(text("apache, 403").indexOf("<h1>Not Open to Readers</h1>")
               > 0);
        assert(text("apache, 404").indexOf("<h1>Not Found</h1>") > 0);
        assert(text("apache, 500").indexOf("<h1>Not Answering Just Now</h1>")
               > 0);
        assert(text("apache, 500").indexOf("try again in a few minutes")
               > 0);
        // 8.2, 8.5
        String meta = "<meta name=\"robots\" content=\"noindex\">";
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            if (name.startsWith("notice, ") || name.startsWith("apache, ")) {
                assert(name, text(name).indexOf(meta) > 0);
                assert(name + " is " + text(name).length() + " long",
                       text(name).length() > 512);
            }
        }
    }

    /** IDENT-1, 5.1, 6.1, 7: the pages are the ones meant. */
    public void testThePagesOfIdentityShowIt() {
        assert(text("authors, refused").indexOf(
                "No person here has that handle.") >= 0);
        assert(text("authors, proposed").indexOf("to be written O&#39;Brien"
                + " &amp; &lt;Sons&gt;.") >= 0);
        assert(text("authors").indexOf("Its submitter proposes a person")
               >= 0);
        assert(text("authors").indexOf("says that this author is them")
               >= 0);
        assert(text("claim").indexOf("value=\"Author 2 is me\"") >= 0);
        assert(text("claim, made").indexOf("You have said so already")
               >= 0);
        assert(text("objection").indexOf("value=\"This author is not me\"")
               >= 0);
        assert(text("objection, made").indexOf("have yet to answer") >= 0);
        assert(text("authors, objected").indexOf("<blockquote><p>Not"
                + " &lt;me&gt; &amp; never was.</p></blockquote>") >= 0);
        assert(text("claim, objected").indexOf("say that it is not you")
               >= 0);
        assert(text("person").indexOf("/people/1999.2/0002/claim") >= 0);
        assert(text("same, none").indexOf("name=\"handle\"") >= 0);
        assert(text("same").indexOf("value=\"They are two people\"") >= 0);
        assert(text("person, joined").indexOf("<p>Also recorded as Siobhan"
               + " O&#39;Brien &amp; &lt;Daughters&gt;.</p>") >= 0);
        assert(text("record claim, of an account").indexOf(
                "The holder of that account is written to") >= 0);
        assert(text("record claim, for its holder").indexOf(
                "A. A. &lt;Lovelace&gt; says that this record, which is"
                + " yours,") >= 0);
        assert(text("record claim").indexOf("value=\"This record is me\"")
               >= 0);
        assert(text("record claim, made").indexOf("have yet to answer")
               >= 0);
        assert(text("record claim, for an editor").indexOf(
                "Siobhan &lt;O&#39;Brien&gt; says that this record is them")
               >= 0);
        assert(text("person, joined").indexOf("<h1>Siobhan &lt;O&#39;Brien"
                                              + "&gt;</h1>") >= 0);
        assert(text("objection, upheld").indexOf("<blockquote><p>It"
                + " &lt;is&gt; you &amp; nobody else.</p></blockquote>") >= 0);
        assert(text("authors, identified").indexOf(
                "<a href=\"/people/1999.2/0002\">") >= 0);
        assert(text("person").indexOf("<h1>Siobhan O&#39;Brien &amp;"
                                      + " &lt;Daughters&gt;</h1>") >= 0);
        assert(text("work, published, authors identified").indexOf(
                "<a href=\"/people/1999.2/0002\">Siobhan O&#39;Brien"
                + "</a>\n</p>") >= 0);
    }

    /** CITE-3, 5.1, 5.4: the two pages are the ones meant. */
    public void testTheTwoPagesOfACitationShowIt() {
        assert(text("work, withheld, cited").indexOf(
                "<a name=\"cited-by\">Cited by</a>") >= 0);
        assert(text("work, published, citing").indexOf(
                "Published here as 1999.1/0001</a>") >= 0);
    }

    /** SEARCH-1, 3.5, 4.1 */
    public void testBannerAndFootAreMarkedAsNotToBeIndexed() {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            // The list "Cited by" is marked too (CITE-3, 5.5).
            int marks = text.indexOf("<a name=\"cited-by\">") >= 0 ? 3 : 2;
            assertEquals(name, marks, count(text, "<!--htdig_noindex-->"));
            assertEquals(name, marks, count(text, "<!--/htdig_noindex-->"));
            int banner = text.indexOf("<div class=\"banner\">");
            int search = text.indexOf("<a href=\"/search\">Search</a> |");
            int foot = text.indexOf("<address>");
            assert(name + ": the banner", text.indexOf("<!--htdig_noindex-->")
                   < banner && banner < search
                   && search < text.indexOf("<!--/htdig_noindex-->"));
            assert(name + ": the foot",
                   text.lastIndexOf("<!--htdig_noindex-->") < foot
                   && foot < text.lastIndexOf("<!--/htdig_noindex-->"));
        }
    }

    /** SEARCH-1, 3.4 */
    public void testThreePagesOfAnArticleAskNotToBeIndexed() {
        String meta = "<meta name=\"robots\" content=\"noindex\">";
        String[] unindexed = { "passed, published", "correction, published",
                               "retraction" };
        for (int i = 0; i < unindexed.length; i++) {
            assert(unindexed[i], text(unindexed[i]).indexOf(meta) > 0
                   && text(unindexed[i]).indexOf(meta)
                      < text(unindexed[i]).indexOf("</head>"));
        }
        String[] indexed = { "home", "work, published", "work, retracted",
                             "issue, retracted", "search, found" };
        for (int i = 0; i < indexed.length; i++) {
            assert(indexed[i], text(indexed[i]).indexOf(meta) < 0);
        }
    }

    /** 3.1 */
    public void testEveryPageSaysItIsHtml401StrictAndInEnglish() {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            assert(name + " begins:\n" + text(name).substring(0,
                           Math.min(160, text(name).length())),
                   text(name).startsWith(DOCTYPE + "<html lang=\"en\">\n"));
        }
    }

    /** 3.1: WCAG 3.2.  The parser the W3C's own service uses agrees. */
    public void testEveryPageIsValidHtml() throws Exception {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String[] said = run("nsgmls -s " + written(name).getPath());
            assert(name + ": nsgmls says:\n" + said[0],
                   "0".equals(said[1]) && said[0].length() == 0);
        }
    }

    /** 3.2: WCAG 11.2, 3.3, 5.3, 6.3 */
    public void testNoPageHasMarkupForAppearance() {
        String[] unwanted = {
            "<font", "<center", "<b>", "<i>", "<u>", "<basefont", " align=",
            " bgcolor=", " color=", " border=", " width=", "<script",
            " style=", "<frame", "<blink", "<marquee", "http-equiv=\"refresh\""
        };
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String lower = text(name).toLowerCase();
            for (int u = 0; u < unwanted.length; u++) {
                assert(name + " has " + unwanted[u],
                       lower.indexOf(unwanted[u]) < 0);
            }
        }
    }

    /** 3.3, 3.4: WCAG 13.2, 3.5 */
    public void testEveryPageHasItsOwnTitleAndOneHeadingOfTheSameWords() {
        Map titles = new HashMap();
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            int at = text.indexOf("<title>");
            int end = text.indexOf("</title>");
            assert(name + " has no title", at >= 0 && end > at);
            String title = text.substring(at + 7, end);
            assert(name + " is titled " + title,
                   title.endsWith(" - Open Press") || "Open Press".equals(title));
            assertEquals(name + ": h1", 1, count(text, "<h1>"));
            String heading = text.substring(text.indexOf("<h1>") + 4,
                                            text.indexOf("</h1>"));
            if (!"Open Press".equals(title)) {
                assertEquals(name, heading + " - Open Press", title);
            }
            if (name.indexOf(',') < 0) {
                assert(name + " has the title of " + titles.get(title),
                       !titles.containsKey(title));
                titles.put(title, name);
            }
        }
    }

    /** 3.5, 4: WCAG 13.4 */
    public void testEveryPageHasTheStyleSheetAndTheSameWayAbout() {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            assert(name + " has no style sheet", text.indexOf("<link"
                    + " rel=\"stylesheet\" type=\"text/css\""
                    + " href=\"/style/openpress.css\">") > 0);
            assert(name + " has no way home",
                   text.indexOf("<a href=\"/\">Open Press</a>") > 0);
            assert(name + " has no way to the account",
                   text.indexOf("<a href=\"/account\">") > 0);
        }
    }

    /** 4: WCAG 10.5.  The banner is one line, its links parted. */
    public void testTheBannerIsOneLineWithItsLinksParted() {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            int begins = text.indexOf("<div class=\"banner\">");
            String banner = text.substring(begins,
                                           text.indexOf("</div>", begins));
            assert(name + ": the banner is a list", banner.indexOf("<li>") < 0);
            int links = 0;
            for (int at = banner.indexOf("</a>"); at >= 0;
                    at = banner.indexOf("</a>", at + 1)) {
                links++;
                int next = banner.indexOf("<a ", at);
                if (next < 0) {
                    continue;
                }
                assert(name + ": two links side by side in the banner",
                       banner.substring(at, next).indexOf(" |\n") >= 0);
            }
            assertEquals(name, 6, links);
        }
    }

    /** 5.1: WCAG 12.4, 10.2 */
    public void testEveryFieldAReaderFillsInHasItsLabel() {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            int fields = 0;
            for (int at = text.indexOf('<'); at >= 0;
                    at = text.indexOf('<', at + 1)) {
                String input = text.substring(at, text.indexOf('>', at));
                boolean typed = input.startsWith("<input")
                        && (input.indexOf("type=\"text\"") > 0
                            || input.indexOf("type=\"password\"") > 0
                            || input.indexOf("type=\"file\"") > 0);
                // One of a choice: its label comes after it.
                boolean chosen = input.startsWith("<input")
                        && (input.indexOf("type=\"radio\"") > 0
                            || input.indexOf("type=\"checkbox\"") > 0);
                if (!typed && !chosen && !input.startsWith("<select")
                        && !input.startsWith("<textarea")) {
                    continue;
                }
                fields++;
                int id = input.indexOf(" id=\"");
                assert(name + ": no id in " + input, id > 0);
                String field = input.substring(id + 5,
                                               input.indexOf('"', id + 5));
                int label = text.indexOf("<label for=\"" + field + "\">");
                assert(name + ": no label for " + field, label > 0);
                assert(name + ": the label for " + field + " is on the"
                       + " wrong side of it", chosen == (label > at));
            }
            assertEquals(name + ": labels", fields, count(text, "<label for="));
        }
    }

    /** 5.3: WCAG 2.1.  A refusal is marked by more than its colour. */
    public void testARefusalIsStrongAndNotOnlyColoured() {
        String[] refused = { "register, refused", "sign in, refused",
                             "forgotten, refused", "reset, refused",
                             "work, not typeset", "reviewers, refused",
                             "review, refused", "write review, refused",
                             "write review, changed", "decide, refused",
                             "decide, changed", "revise, refused",
                             "revise, changed", "press, no proof",
                             "press, refused", "publish, no issue",
                             "issues, refused", "correct, refused",
                             "correct, changed", "correction, refused",
                             "withdraw, refused",
                             "withdraw, to ask, refused",
                             "retract, refused", "retract, changed" };
        for (int i = 0; i < refused.length; i++) {
            String text = text(refused[i]);
            assert(refused[i] + " shows no refusal",
                   text.indexOf("<strong class=\"refusal\">") > 0);
            assertEquals(refused[i], count(text, "class=\"refusal\""),
                         count(text, "<strong class=\"refusal\">"));
        }
    }

    /** 6.2: WCAG 5.1 */
    public void testATableOfFactsNamesItsColumns() {
        String text = text("work");
        assert(text.indexOf("<table summary=\"") > 0);
        assert(text.indexOf("<th scope=\"col\">") > 0);
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            if (!name.startsWith("work")) {
                assert(name + " has a table", text(name).indexOf("<table") < 0);
            }
        }
    }

    private String styleSheet() throws Exception {
        BufferedReader in = new BufferedReader(new java.io.FileReader(
                new File(System.getProperty("module.directory"),
                         "static/style/openpress.css")));
        StringBuffer all = new StringBuffer();
        for (String line = in.readLine(); line != null;
                line = in.readLine()) {
            all.append(line).append('\n');
        }
        in.close();
        return all.toString();
    }

    /** 7.2: every colour is one of the 216 that a 256-colour screen has. */
    public void testTheStyleSheetKeepsToTheBrowserSafeColours()
            throws Exception {
        String sheet = styleSheet();
        String safe = "0369CF";
        int colours = 0;
        for (int at = sheet.indexOf('#'); at >= 0;
                at = sheet.indexOf('#', at + 1)) {
            String colour = sheet.substring(at + 1, at + 7).toUpperCase();
            colours++;
            for (int i = 0; i < 6; i += 2) {
                assert("#" + colour + " is not one of the 216",
                       colour.charAt(i) == colour.charAt(i + 1)
                       && safe.indexOf(colour.charAt(i)) >= 0);
            }
        }
        assert("no colours at all", colours > 0);
        String[] palette = { "#FFFFFF", "#333333", "#0066CC", "#663399",
                             "#990000", "#999999", "#CCCCCC" };
        for (int i = 0; i < palette.length; i++) {
            assert("no " + palette[i], sheet.indexOf(palette[i]) >= 0);
        }
    }

    /** 7.3: WCAG 3.4.  No size is in points or pixels. */
    public void testTheStyleSheetFixesNoSize() throws Exception {
        String sheet = styleSheet();
        String[] units = { "px", "pt", "pc", "cm", "mm", "in;" };
        for (int at = 0; at < sheet.length(); at++) {
            if (!Character.isDigit(sheet.charAt(at))) {
                continue;
            }
            for (int u = 0; u < units.length; u++) {
                assert("a size in " + units[u] + " at character " + at,
                       !sheet.startsWith(units[u], at + 1));
            }
        }
    }

    /** 7.5 */
    public void testTheStyleSheetNamesItsType() throws Exception {
        String sheet = styleSheet();
        assert(sheet.indexOf("font-family: Georgia, Times, serif") >= 0);
        assert(sheet.indexOf("font-family: Verdana, \"Lucida Sans\","
                             + " sans-serif") >= 0);
        assert(sheet.indexOf("line-height: 1.5") >= 0);
    }

    /** 2.2: what Lynx makes of each page says what the page says. */
    public void testEveryPageReadsInLynx() throws Exception {
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            String text = text(name);
            String[] said = run("TERM=vt100 lynx -dump -force_html "
                                + written(name).getPath());
            assertEquals(name + ": lynx says:\n" + said[0], "0", said[1]);
            String read = said[0];
            String heading = text.substring(text.indexOf("<h1>") + 4,
                                            text.indexOf("</h1>"));
            if (heading.indexOf('&') < 0) {
                assert(name + ": no \"" + heading + "\" in:\n" + read,
                       read.indexOf(heading) >= 0);
            }
            assert(name + ": no way about in:\n" + read,
                   read.indexOf("Open Press") >= 0
                   && read.indexOf("Your account") >= 0);
            for (int at = text.indexOf("<label for="); at >= 0;
                    at = text.indexOf("<label for=", at + 1)) {
                String label = text.substring(text.indexOf('>', at) + 1,
                                              text.indexOf("</label>", at));
                assert(name + ": no \"" + label + "\" in:\n" + read,
                       read.indexOf(label) >= 0);
            }
        }
    }
}
