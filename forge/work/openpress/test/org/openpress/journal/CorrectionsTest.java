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
 * Corrections of articles, against the scratch database.  The
 * section numbers are those of the note doc/correction.txt
 * (CORRECT-1).
 */
public class CorrectionsTest extends TestCase {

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
    private Journal stubbs;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public CorrectionsTest(String name) {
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

    /** 3.1 */
    public void testACorrectionIsMadeOfAPublishedWorkByAuthorOrEditors()
            throws Exception {
        passed(his, miles);
        assert("before publication", !corrections.mayPropose(miles, his));
        assert("before publication", !corrections.mayPublish(helen, his));
        assert(corrections.propose(miles, his, CORRECTION) == null);
        assert(corrections.correct(helen, his, CORRECTION) == null);
        assertEquals(0, rows("op_correction"));
        issues.open(helen, stubbs, null, "2000");
        publications.publish(helen, now(his));
        assert("not by its author", corrections.mayPropose(miles, his));
        assert("by an editor", !corrections.mayPropose(helen, his));
        assert("by a stranger", !corrections.mayPropose(frank, his));
        assert("by nobody", !corrections.mayPropose(null, his));
        assert("not by an editor of the work",
               corrections.mayPublish(helen, his));
        assert("by an editor who wrote it",
               !corrections.mayPublish(miles, his));
        assert("by an author", !corrections.mayPublish(eileen, his));
        assert("by nobody", !corrections.mayPublish(null, his));
        assert(corrections.propose(helen, his, CORRECTION) == null);
        assert(corrections.propose(null, his, CORRECTION) == null);
        assert(corrections.correct(miles, his, CORRECTION) == null);
        assert(corrections.correct(null, his, CORRECTION) == null);
        assertEquals(0, rows("op_correction"));
    }

    /** 3.2 */
    public void testTheWordsMustBeGivenAndNotTooLong() throws Exception {
        published(his, miles);
        assert(corrections.objections(CORRECTION).isEmpty());
        assert(corrections.objections(text(10000)).isEmpty());
        assert(corrections.objections("").containsKey("words"));
        assert(corrections.objections(" \r\n ").containsKey("words"));
        assert(corrections.objections(null).containsKey("words"));
        String words = (String) corrections.objections(text(10001))
                                           .get("words");
        assert(words, words != null && words.indexOf("10000") >= 0
                      && words.indexOf("10001") >= 0);
        try {
            corrections.propose(miles, his, " ");
            fail("taken");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_correction"));
        }
        try {
            corrections.correct(helen, his, text(10001));
            fail("taken");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_correction"));
        }
    }

    /** 3.5, 6 */
    public void testAProposalIsItsAuthorsSignedStatement() throws Exception {
        published(his, miles);
        Correction proposed = corrections.propose(miles, his, CORRECTION);
        assert("not taken", proposed != null);
        assertEquals(his.getWorkNo(), proposed.getWorkNo());
        assertEquals(Correction.PROPOSED, proposed.getStanding());
        assert(proposed.getOutcome() == null);
        assert(proposed.getNumber() == null);
        assertEquals("Miles McCarthy", proposed.getSignedAs());
        assertEquals(miles.getPersonNo(), proposed.getPersonNo());
        assert("an editor's", !proposed.isFromEditor());
        assert(proposed.getAssertedAt() != null);
        // It is about the revision that was published.
        assertEquals(publications.ofWork(his.getWorkNo()).getRevisionNo(),
                     proposed.getRevisionNo());
        assertEquals("correction", scratch.found("select kind from"
                + " op_assertion where assertion_no = "
                + proposed.getAssertionNo()));
        assertEquals(CORRECTION_KEPT, corrections.read(miles, his,
                proposed.getAssertionNo()).getWords());
        assertEquals(1, rows("op_correction"));
        assertEquals(0, rows("op_correction_outcome"));
        // No event of the work.
        assertEquals(Work.PUBLISHED, now(his).getState());
        assertEquals("published", lastEvent(his));
    }

    /** 3.5 */
    public void testTheEditorsOfTheWorkAreToldOfAProposal()
            throws Exception {
        published(his, miles);
        int number = proposed();
        List told = letters();
        // Helen Cam, and not Miles, who is no editor of his own paper.
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("correction-proposed", letter.get("message"));
        assertEquals("Helen.Cam@example.ac.uk", letter.get("to"));
        assertEquals("Helen Cam", letter.get("name"));
        assertEquals("Miles McCarthy", letter.get("author"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals(String.valueOf(number),
                     String.valueOf(letter.get("number")));
    }

    /** 3.4 */
    public void testOneProposalWaitsAtATime() throws Exception {
        published(his, miles);
        assert("one already", corrections.pending(his) == null);
        int number = proposed();
        assertEquals(number, corrections.pending(his).getAssertionNo());
        assert("a second taken",
               corrections.propose(miles, his, "Another.") == null);
        assertEquals(1, rows("op_correction"));
        corrections.decline(helen, his, number, REASON);
        assert("still waiting", corrections.pending(his) == null);
        assert("not taken after the answer",
               corrections.propose(miles, his, "Another.") != null);
    }

    /** 4.4 */
    public void testAnEditorOfTheWorkPublishesAProposal() throws Exception {
        published(his, miles);
        int number = proposed();
        scratch.run("delete from job");
        assert("by its author",
               corrections.publish(miles, his, number) == null);
        assert("by a stranger",
               corrections.publish(eileen, his, number) == null);
        assert("by nobody", corrections.publish(null, his, number) == null);
        assert("one that is none",
               corrections.publish(helen, his, number + 1) == null);
        assert("of another work",
               corrections.publish(helen, hers, number) == null);
        assertEquals(0, rows("op_correction_outcome"));
        Correction published = corrections.publish(helen, his, number);
        assert("not published", published != null);
        assertEquals(Correction.PUBLISHED, published.getStanding());
        assertEquals(new Integer(1), published.getNumber());
        assert(published.getReason() == null);
        assertEquals(new Integer(helen.getPersonNo()),
                     published.getAnsweredBy());
        assertEquals("Helen Cam", published.getAnsweredAs());
        assert(published.getAnsweredAt() != null);
        assertEquals("Miles McCarthy", published.getSignedAs());
        // An event of the work, whose state remains.
        assertEquals(Work.PUBLISHED, now(his).getState());
        assertEquals("corrected", lastEvent(his));
        assertEquals(String.valueOf(helen.getPersonNo()), scratch.found(
                "select person_no from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event)"));
        assert(works.disagreements().isEmpty());
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("correction-published", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("author", letter.get("by"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals("1", String.valueOf(letter.get("number")));
    }

    /** 4.2, 4.5 */
    public void testAProposalIsDeclinedWithWordsToItsAuthor()
            throws Exception {
        published(his, miles);
        int number = proposed();
        scratch.run("delete from job");
        assert(corrections.answerObjections("publish", "").isEmpty());
        assert(corrections.answerObjections("publish", null).isEmpty());
        assert(corrections.answerObjections("decline", REASON).isEmpty());
        assert(corrections.answerObjections("decline", text(2000))
                          .isEmpty());
        assert(corrections.answerObjections("decline", " ")
                          .containsKey("reason"));
        assert(corrections.answerObjections("decline", text(2001))
                          .containsKey("reason"));
        assert(corrections.answerObjections(null, REASON)
                          .containsKey("answer"));
        assert(corrections.answerObjections("perhaps", REASON)
                          .containsKey("answer"));
        try {
            corrections.decline(helen, his, number, "");
            fail("declined without a word");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_correction_outcome"));
        }
        assert("by its author",
               corrections.decline(miles, his, number, REASON) == null);
        Correction declined = corrections.decline(helen, his, number, REASON);
        assert("not declined", declined != null);
        assertEquals(Correction.DECLINED, declined.getStanding());
        assert(declined.getNumber() == null);
        assertEquals("This changes the argument of section 3.\nPlease say"
                     + " only what was misprinted.", declined.getReason());
        assertEquals("Helen Cam", declined.getAnsweredAs());
        // No event of the work.
        assertEquals("published", lastEvent(his));
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("correction-declined", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals(String.valueOf(number),
                     String.valueOf(letter.get("number")));
        // The words are read on the page, not in the letter.
        assert("the words are in the letter", !letter.containsKey("reason"));
    }

    /** 4.6 */
    public void testACorrectionIsAnsweredOnceAndNeverChanged()
            throws Exception {
        published(his, miles);
        int number = proposed();
        assert(corrections.publish(helen, his, number) != null);
        assert("published twice",
               corrections.publish(helen, his, number) == null);
        assert("declined after it was published",
               corrections.decline(helen, his, number, REASON) == null);
        assertEquals(1, rows("op_correction_outcome"));
        String[] changes = {
            "update op_correction set work_no = 99",
            "delete from op_correction",
            "update op_correction_outcome set number = 2",
            "delete from op_correction_outcome",
            // Published without a number, and declined without a word.
            "insert into op_correction_outcome values (99, 99,"
            + " 'published', null, null, 1, 'now')",
            "insert into op_correction_outcome values (99, 99,"
            + " 'declined', null, null, 1, 'now')",
            // A number used twice of one article.
            "insert into op_correction_outcome values (99, "
            + his.getWorkNo() + ", 'published', 1, null, 1, 'now')",
        };
        for (int i = 0; i < changes.length; i++) {
            try {
                scratch.run(changes[i]);
                fail("done: " + changes[i]);
            } catch (SQLException e) {
                assertEquals(1, rows("op_correction"));
                assertEquals(1, rows("op_correction_outcome"));
            }
        }
    }

    /** 3.6 */
    public void testAnEditorsOwnCorrectionIsPublishedAsItIsSigned()
            throws Exception {
        published(his, miles);
        // It does not wait on one the author has proposed.
        int waiting = proposed();
        scratch.run("delete from job");
        Correction own = corrections.correct(helen, his, CORRECTION);
        assert("not taken", own != null);
        assertEquals(Correction.PUBLISHED, own.getStanding());
        assertEquals(new Integer(1), own.getNumber());
        assertEquals("Helen Cam", own.getSignedAs());
        assert("the author's", own.isFromEditor());
        assertEquals(new Integer(helen.getPersonNo()), own.getAnsweredBy());
        assertEquals("corrected", lastEvent(his));
        assertEquals(waiting, corrections.pending(his).getAssertionNo());
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("correction-published", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("editor", letter.get("by"));
        assertEquals("Helen Cam", letter.get("editor"));
        assertEquals("1", String.valueOf(letter.get("number")));
    }

    /** 2, 4.4, 5.3 */
    public void testPublishedCorrectionsAreNumberedAsTheyArePublished()
            throws Exception {
        published(his, miles);
        published(hers, eileen);
        int first = proposed();
        Correction own = corrections.correct(helen, his, "The editors'.");
        assertEquals(new Integer(1), own.getNumber());
        assertEquals(new Integer(2),
                     corrections.publish(helen, his, first).getNumber());
        List beside = corrections.published(his.getWorkNo());
        assertEquals(2, beside.size());
        assertEquals("The editors'.",
                     ((Correction) beside.get(0)).getWords());
        assertEquals(new Integer(1), ((Correction) beside.get(0)).getNumber());
        assertEquals(CORRECTION_KEPT,
                     ((Correction) beside.get(1)).getWords());
        assertEquals(first, ((Correction) beside.get(1)).getAssertionNo());
        // The numbers are those of the article, not of the journal.
        assertEquals(new Integer(1),
                     corrections.correct(helen, hers, "Hers.").getNumber());
        assertEquals(1, corrections.published(hers.getWorkNo()).size());
    }

    /** 4.1, 5.1, 5.7 */
    public void testAPublishedCorrectionIsAnybodysAndAnotherIsNot()
            throws Exception {
        published(his, miles);
        int number = proposed();
        assert("by nobody", corrections.read(null, his, number) == null);
        assert("by a stranger", corrections.read(frank, his, number) == null);
        assert("by another author",
               corrections.read(eileen, his, number) == null);
        assert("not by its author",
               corrections.read(miles, his, number) != null);
        assertEquals(CORRECTION_KEPT,
                     corrections.read(helen, his, number).getWords());
        assert(corrections.read(helen, his, number + 1) == null);
        assert("of another work",
               corrections.read(helen, hers, number) == null);
        assert(corrections.published(his.getWorkNo()).isEmpty());
        assertEquals(1, corrections.ofWork(miles, his).size());
        assertEquals(1, corrections.ofWork(helen, his).size());
        assert(corrections.ofWork(frank, his).isEmpty());
        assert(corrections.ofWork(null, his).isEmpty());
        corrections.decline(helen, his, number, REASON);
        assert("declined, by nobody",
               corrections.read(null, his, number) == null);
        assert("declined, by a stranger",
               corrections.read(frank, his, number) == null);
        assert(corrections.read(miles, his, number).getReason() != null);
        int second = proposed();
        corrections.publish(helen, his, second);
        Correction open = corrections.read(null, his, second);
        assert("not by anybody", open != null);
        assertEquals(CORRECTION_KEPT, open.getWords());
        assert(corrections.read(frank, his, second) != null);
        assertEquals(1, corrections.published(his.getWorkNo()).size());
        List all = corrections.ofWork(miles, his);
        assertEquals(2, all.size());
        assertEquals(Correction.DECLINED,
                     ((Correction) all.get(0)).getStanding());
        assertEquals(Correction.PUBLISHED,
                     ((Correction) all.get(1)).getStanding());
    }

    /** 5.5 */
    public void testAnArticleKnowsHowOftenItHasBeenCorrected()
            throws Exception {
        published(his, miles);
        assertEquals(0, publications.ofWork(his.getWorkNo())
                                    .getCorrections());
        int number = proposed();
        assertEquals(0, publications.ofWork(his.getWorkNo())
                                    .getCorrections());
        corrections.decline(helen, his, number, REASON);
        corrections.correct(helen, his, CORRECTION);
        assertEquals(1, publications.ofWork(his.getWorkNo())
                                    .getCorrections());
        Article listed = (Article) publications.ofIssue(issues.current(
                stubbs.getJournalNo()).getIssueNo()).get(0);
        assertEquals(1, listed.getCorrections());
    }
}
