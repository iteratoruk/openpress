/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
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
package org.openpress.journal;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.commons.secret.Secret;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Retractions of articles, against the scratch database.  The
 * section numbers are those of the note doc/retraction.txt
 * (RETRACT-1).
 */
public class RetractionsTest extends TestCase {

    private static final String LONG_ABSTRACT =
        "The railway mania of 1845 is usually told as a story of folly: of"
        + " clergymen, widows and servants drawn by the promise of easy wealth"
        + " into schemes they did not understand.\r\n\r\nThis paper asks who"
        + " the investors of 1845 actually were.";

    private Scratch scratch;
    private Journals journals;
    private Works works;
    private Submissions submissions;
    private Reviews reviews;
    private Decisions decisions;
    private Typesettings typesettings;
    private Revisions revisions;
    private Passings passings;
    private Issues issues;
    private Publications publications;
    private Corrections corrections;
    private Retractions retractions;
    private Journal stubbs;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public RetractionsTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * a paper of his and a paper of Eileen Power's; and Frank
     * Stenton, who has an account and nothing to do with either.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            reviews = new Reviews(scratch.database(), 2592000);
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            revisions = new Revisions(scratch.database(), works);
            passings = new Passings(scratch.database());
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            corrections = new Corrections(scratch.database());
            retractions = new Retractions(scratch.database());
            journals.found("stubbs", "The Stubbs Review");
            journals.found("logic", "Oxford Logic Papers");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            frank = JournalsTest.open(scratch, accounts, "Frank Stenton",
                                      "F.M.Stenton@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            his = submissions.submit(miles, "stubbs",
                    paper("The Speculative Public", "Miles McCarthy"));
            hers = submissions.submit(eileen, "stubbs",
                    paper("Medieval People", "Eileen Power"));
            stubbs = journals.named("stubbs");
            scratch.run("delete from job");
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

    private Manuscript paper(String title, String author) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract(LONG_ABSTRACT);
        manuscript.addAuthor(author, null);
        manuscript.addAuthor("A. N. Other", "Oxford");
        manuscript.addFile("paper.tex", scratch.written("paper.tex",
                "\\documentclass{article}\n"));
        return manuscript;
    }

    private List letters() throws Exception {
        String bodies = scratch.found("select body from job"
                + " where queue = 'mail' order by sequence");
        List letters = new ArrayList();
        if (bodies.length() == 0) {
            return letters;
        }
        StringTokenizer lines = new StringTokenizer(bodies, "\n");
        while (lines.hasMoreTokens()) {
            letters.add(ObjectLiteral.read(lines.nextToken()));
        }
        return letters;
    }

    /** The latest letter queued. */
    private Map letter() throws Exception {
        List letters = letters();
        return (Map) letters.get(letters.size() - 1);
    }

    /** Helen asks Frank Stenton to review Miles's paper; the token. */
    private String asked() throws Exception {
        return asked(reviews, "Frank Stenton", "F.Stenton@example.org");
    }

    private String asked(Reviews with, String name,
                         String address) throws Exception {
        with.ask(helen, his, name, address);
        return (String) letter().get("token");
    }

    private ReviewRequest only(Work work) {
        List requests = reviews.ofWork(work.getWorkNo());
        assertEquals(1, requests.size());
        return (ReviewRequest) requests.get(0);
    }

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from " + table));
    }

    private static final String REPORT =
        "This is a careful paper.\n\nIts second table does not add up.";

    /** Helen asks somebody at an address, and that account agrees. */
    private void agreed(Account who, Work work, String address)
            throws Exception {
        reviews.ask(helen, work, "F. M. Stenton", address);
        assert(reviews.answer((String) letter().get("token"), who, true)
               != null);
    }

    /** Frank Stenton agrees to review Miles's paper. */
    private void agreed() throws Exception {
        agreed(frank, his, "F.Stenton@example.org");
    }

    private static final String WORDS =
        "Dear Mr McCarthy,\n\nWe should like to publish this, once its"
        + " second table adds up.";

    private static String text(int length) {
        StringBuffer text = new StringBuffer();
        while (text.length() < length) {
            text.append("All work and no play. ");
        }
        text.setLength(length - 1);
        return text.append('.').toString();
    }

    /** The work as it now is. */
    private Work now(Work work) {
        return works.find(work.getHandle());
    }

    private String lastEvent(Work work) throws Exception {
        return scratch.found("select event from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event where work_no = "
                + work.getWorkNo() + ")");
    }

    /** The letters queued of one kind. */
    private List letters(String kind) throws Exception {
        List all = letters();
        List some = new ArrayList();
        for (int i = 0; i < all.size(); i++) {
            if (kind.equals(((Map) all.get(i)).get("message"))) {
                some.add(all.get(i));
            }
        }
        return some;
    }


    private static final String REPLY =
        "Dear Dr Cam,\r\n\r\nThe second table now adds up.\r\n\r\nI have"
        + " _not_ cut the third section, for these reasons.\r\n";

    private static final String REPLY_KEPT =
        "Dear Dr Cam,\n\nThe second table now adds up.\n\nI have"
        + " _not_ cut the third section, for these reasons.";

    /** A typesetting of the latest revision of the work. */
    private void typeset(Work work, String outcome) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(now(work).getRevisions().size());
        typesetting.setOutcome(outcome);
        if (Typesetting.TYPESET.equals(outcome)) {
            typesetting.setProof("paper.pdf");
            typesetting.setPages(new Integer(3));
        } else {
            typesetting.setReason("TeX stopped at an error.");
        }
        typesettings.record(typesetting);
    }

    /** Helen Cam's decision on a work; its number. */
    private int decided(Work work, String decision) {
        return decisions.decide(helen, work, decision,
                                WORDS).getAssertionNo();
    }

    /** Miles's paper as he has revised it. */
    private Manuscript revised() {
        return paper("The Speculative Public, Revised", "Miles McCarthy");
    }

    private int revisionsOf(Work work) {
        return now(work).getRevisions().size();
    }

    /** Typeset, accepted by Helen Cam and passed for press by its author. */
    private void passed(Work work, Account author) {
        typeset(work, Typesetting.TYPESET);
        decided(work, Decision.ACCEPT);
        if (passings.pass(author, now(work), passings.typesetting(
                now(work)).getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    private static final String CORRECTION =
        "In Table 2 the subscribers of Leeds are given as 412.\r\n\r\nThe"
        + " figure is *421*, and the total of the column is right as it"
        + " stands.\r\n";

    private static final String CORRECTION_KEPT =
        "In Table 2 the subscribers of Leeds are given as 412.\n\nThe"
        + " figure is *421*, and the total of the column is right as it"
        + " stands.";

    private static final String REASON =
        "This changes the argument of section 3.\r\nPlease say only what"
        + " was misprinted.";

    /** The work published by Helen Cam in the open issue of the journal. */
    private void published(Work work, Account author) {
        if (issues.current(stubbs.getJournalNo()) == null) {
            issues.open(helen, stubbs, null, "2000");
        }
        passed(work, author);
        if (publications.publish(helen, now(work)) == null) {
            throw new IllegalStateException("not published");
        }
        try {
            scratch.run("delete from job");
        } catch (Exception e) {
            throw new IllegalStateException(e.toString());
        }
    }

    /** Miles proposes a correction of his article; its number. */
    private int proposed() {
        Correction correction = corrections.propose(miles, now(his),
                                                    CORRECTION);
        if (correction == null) {
            throw new IllegalStateException("not proposed");
        }
        return correction.getAssertionNo();
    }

    private static final String NOTICE =
        "The editors retract this article.\r\n\r\nIts second table was"
        + " taken from *another* paper, without saying so.\r\n";

    private static final String NOTICE_KEPT =
        "The editors retract this article.\n\nIts second table was"
        + " taken from *another* paper, without saying so.";

    /** 3.1 */
    public void testAnEditorOfTheWorkMayRetractAPublishedArticle()
            throws Exception {
        passed(his, miles);
        assert("before publication", !retractions.mayRetract(helen, his));
        issues.open(helen, stubbs, null, "2000");
        assert(publications.publish(helen, now(his)) != null);
        assert(retractions.mayRetract(helen, his));
        assert("its author", !retractions.mayRetract(miles, his));
        assert("a stranger", !retractions.mayRetract(frank, his));
        assert("nobody", !retractions.mayRetract(null, his));
        // Miles McCarthy is an editor of Eileen Power's paper.
        published(hers, eileen);
        assert(retractions.mayRetract(miles, hers));
        assert(!retractions.mayRetract(eileen, hers));
    }

    /** 3.2 */
    public void testANoticeMustBeWrittenAndNotTooLong() throws Exception {
        assert(retractions.objections(NOTICE).isEmpty());
        assertEquals("Please write the notice here.",
                     retractions.objections(" \r\n ").get("words"));
        assert(retractions.objections(text(10000)).isEmpty());
        String words = (String) retractions.objections(text(10001))
                                           .get("words");
        assert(words, words != null
               && words.indexOf("10000 characters is the most") >= 0);
        published(his, miles);
        try {
            retractions.retract(helen, now(his), "");
            fail("retracted without a word");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_retraction"));
        }
    }

    /** 3.5, 4.5 */
    public void testSigningStoresTheNoticeAndLeavesTheArticlePublished()
            throws Exception {
        published(his, miles);
        String citation = publications.ofWork(his.getWorkNo())
                                      .getCitation();
        Retraction retraction = retractions.retract(helen, now(his), NOTICE);
        assert("not retracted", retraction != null);
        assertEquals(1, rows("op_retraction"));
        assertEquals("retraction", scratch.found("select kind from"
                + " op_assertion where assertion_no = "
                + retraction.getAssertionNo()));
        assertEquals(Work.PUBLISHED, now(his).getState());
        assertEquals("retracted", lastEvent(his));
        Retraction read = retractions.ofWork(his.getWorkNo());
        assertEquals(NOTICE_KEPT, read.getWords());
        assertEquals("Helen Cam", read.getSignedAs());
        assertEquals(helen.getPersonNo(), read.getPersonNo());
        assertEquals(revisionsOf(his), read.getRevisionNo());
        assert(read.getAssertedAt() != null);
        Article article = publications.ofWork(his.getWorkNo());
        assert("not marked", article.isRetracted());
        assertEquals(citation, article.getCitation());
    }

    /** 4.4 */
    public void testOnlyTheRetractedArticleOfAnIssueIsMarked()
            throws Exception {
        published(his, miles);
        published(hers, eileen);
        retractions.retract(helen, now(his), NOTICE);
        assert(retractions.ofWork(hers.getWorkNo()) == null);
        assert(!publications.ofWork(hers.getWorkNo()).isRetracted());
        List articles = publications.ofIssue(
                issues.current(stubbs.getJournalNo()).getIssueNo());
        assertEquals(2, articles.size());
        assert("his", ((Article) articles.get(0)).isRetracted());
        assert("hers", !((Article) articles.get(1)).isRetracted());
    }

    /** 3.4 */
    public void testAnArticleIsRetractedOnce() throws Exception {
        published(his, miles);
        assert(retractions.retract(helen, now(his), NOTICE) != null);
        assert("twice",
               retractions.retract(helen, now(his), "Again.") == null);
        assertEquals(1, rows("op_retraction"));
        assert(!retractions.mayRetract(helen, his));
        assertEquals(NOTICE_KEPT,
                     retractions.ofWork(his.getWorkNo()).getWords());
    }

    /** 3.1 */
    public void testNobodyElseRetractsAndNothingUnpublishedIsRetracted()
            throws Exception {
        published(his, miles);
        assert("its author",
               retractions.retract(miles, now(his), NOTICE) == null);
        assert("a stranger",
               retractions.retract(frank, now(his), NOTICE) == null);
        assert("nobody",
               retractions.retract(null, now(his), NOTICE) == null);
        passed(hers, eileen);
        assert("unpublished",
               retractions.retract(helen, now(hers), NOTICE) == null);
        assertEquals(0, rows("op_retraction"));
        assert(retractions.ofWork(his.getWorkNo()) == null);
        assert(!publications.ofWork(his.getWorkNo()).isRetracted());
    }

    /** 3.6 */
    public void testTheAuthorAndTheOtherEditorsAreTold() throws Exception {
        published(hers, eileen);
        retractions.retract(helen, now(hers), NOTICE);
        List told = letters("article-retracted");
        assertEquals(2, told.size());
        Map author = (Map) told.get(0);
        assertEquals("Eileen.Power@example.ac.uk", author.get("to"));
        assertEquals("Eileen Power", author.get("name"));
        assertEquals("yes", author.get("yours"));
        assertEquals("Helen Cam", author.get("editor"));
        assertEquals("The Stubbs Review", author.get("journal"));
        assertEquals("Medieval People", author.get("title"));
        assertEquals(hers.getHandle(), author.get("handle"));
        assert("the words are not sent", author.get("words") == null);
        Map other = (Map) told.get(1);
        assertEquals("Miles.McCarthy@example.ac.uk", other.get("to"));
        assertEquals("Miles McCarthy", other.get("name"));
        assertEquals("no", other.get("yours"));
        assertEquals("Helen Cam", other.get("editor"));
        assertEquals(hers.getHandle(), other.get("handle"));
    }

    /** 3.6 */
    public void testAnAuthorWhoIsAnEditorOfTheJournalIsToldOnce()
            throws Exception {
        published(his, miles);
        retractions.retract(helen, now(his), NOTICE);
        List told = letters("article-retracted");
        assertEquals(1, told.size());
        assertEquals("Miles.McCarthy@example.ac.uk",
                     ((Map) told.get(0)).get("to"));
        assertEquals("yes", ((Map) told.get(0)).get("yours"));
    }

    /** 5.2 */
    public void testARetractedArticleCanStillBeCorrected() throws Exception {
        published(his, miles);
        retractions.retract(helen, now(his), NOTICE);
        assert(corrections.mayPropose(miles, his));
        assert(corrections.correct(helen, now(his), CORRECTION) != null);
        assertEquals(Work.PUBLISHED, now(his).getState());
        assert(publications.ofWork(his.getWorkNo()).isRetracted());
    }

    /** 6.1 */
    public void testARetractionIsNeverChanged() throws Exception {
        published(his, miles);
        assert(retractions.retract(helen, now(his), NOTICE) != null);
        String[] changes = {
            "update op_retraction set work_no = 99",
            "delete from op_retraction",
            // A second of the same article.
            "insert into op_retraction values (99, " + his.getWorkNo() + ")",
        };
        for (int i = 0; i < changes.length; i++) {
            try {
                scratch.run(changes[i]);
                fail("done: " + changes[i]);
            } catch (SQLException e) {
                assertEquals(1, rows("op_retraction"));
            }
        }
    }
}
