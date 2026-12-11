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
 * With whom each paper of a journal lies, against the scratch
 * database.  The section numbers are those of the note
 * doc/editors-2.txt (EDITOR-2).
 */
public class ListingsTest extends TestCase {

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
    private Withdrawals withdrawals;
    private Withholdings withholdings;
    private Listings listings;
    private Journal stubbs;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public ListingsTest(String name) {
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
            withdrawals = new Withdrawals(scratch.database());
            withholdings = new Withholdings(scratch.database());
            listings = new Listings(scratch.database());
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

    private static final String WHY =
        "Dear Dr Cam,\r\n\r\nI have been offered a place for it in a"
        + " volume of essays.\r\n";

    /** The line of the work in the list as the reader is given it. */
    private Listing line(Account reader, Work work) {
        List all = listings.ofJournal(reader, stubbs.getJournalNo());
        for (int i = 0; all != null && i < all.size(); i++) {
            Listing listing = (Listing) all.get(i);
            if (listing.getSubmission().getWorkNo() == work.getWorkNo()) {
                return listing;
            }
        }
        throw new IllegalStateException(work.getHandle() + " is not listed");
    }

    private static boolean same(String one, String other) {
        return one == null ? other == null : one.equals(other);
    }

    private void assertLies(String with, String owed, Listing listing) {
        assert("with " + listing.getLiesWith() + ", not " + with,
               same(with, listing.getLiesWith()));
        assert("owed " + listing.getOwed() + ", not " + owed,
               same(owed, listing.getOwed()));
    }

    private void assertCounts(int yetToAnswer, int agreed, int returned,
                              Listing listing) {
        assertEquals("yet to answer", yetToAnswer, listing.getYetToAnswer());
        assertEquals("agreed", agreed, listing.getAgreed());
        assertEquals("returned", returned, listing.getReturned());
    }

    /** 3.5; 4.3 */
    public void testOnlyAnEditorOfTheJournalIsGivenTheList()
            throws Exception {
        int journal = stubbs.getJournalNo();
        assert("an author", listings.ofJournal(eileen, journal) == null);
        assert("a stranger", listings.ofJournal(frank, journal) == null);
        assert("nobody", listings.ofJournal(null, journal) == null);
        assert("an editor, of another journal", listings.ofJournal(helen,
                journals.named("logic").getJournalNo()) == null);
        List given = listings.ofJournal(helen, journal);
        assertEquals(2, given.size());
        // The latest submitted first (EDITOR-1, 3.3).
        assertEquals("Medieval People",
                ((Listing) given.get(0)).getSubmission().getTitle());
        assertEquals("The Speculative Public",
                ((Listing) given.get(1)).getSubmission().getTitle());
    }

    /** 3.2, 3.3 */
    public void testAPaperNobodyReviewsLiesWithItsEditors()
            throws Exception {
        Listing listed = line(helen, hers);
        assertEquals("submitted", listed.getState());
        assert(!listed.isOwn());
        assertLies(Listing.WITH_EDITORS, Listing.OWED_REVIEWERS, listed);
        assertCounts(0, 0, 0, listed);
        assert("no proof yet", listed.getTypesetting() == null);
        // One who declines, and one who lets the time pass.
        reviews.ask(helen, hers, "F. M. Stenton", "F.Stenton@example.org");
        assert(reviews.answer((String) letter().get("token"), frank, false)
               != null);
        new Reviews(scratch.database(), 0).ask(helen, hers, "A. N. Other",
                                               "Other@example.invalid");
        listed = line(helen, hers);
        assertLies(Listing.WITH_EDITORS, Listing.OWED_REVIEWERS, listed);
        assertCounts(0, 0, 0, listed);
    }

    /** 3.2, 3.3 */
    public void testAPaperAskedOfReviewersLiesWithThem() throws Exception {
        reviews.ask(helen, hers, "A. N. Other", "Other@example.invalid");
        Listing listed = line(helen, hers);
        assertLies(Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS, listed);
        assertCounts(1, 0, 0, listed);
        agreed(frank, hers, "F.Stenton@example.org");
        assertCounts(1, 1, 0, line(helen, hers));
        assert(reviews.sign(frank, now(hers), "revise", REPORT, null)
               != null);
        // One has still to answer.
        listed = line(helen, hers);
        assertLies(Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS, listed);
        assertCounts(1, 0, 1, listed);
    }

    /** 3.2 */
    public void testAPaperWhoseReviewsAreInLiesWithItsEditors()
            throws Exception {
        agreed(frank, hers, "F.Stenton@example.org");
        assertLies(Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS,
                   line(helen, hers));
        assert(reviews.sign(frank, now(hers), "revise", REPORT, null)
               != null);
        Listing listed = line(helen, hers);
        assertLies(Listing.WITH_EDITORS, Listing.OWED_DECISION, listed);
        assertCounts(0, 0, 1, listed);
    }

    /** 3.2; REVISE-1, 3.3 */
    public void testAPaperWhoseProofFailedLiesWithItsAuthor()
            throws Exception {
        agreed(frank, hers, "F.Stenton@example.org");
        typeset(hers, Typesetting.FAILED);
        Listing listed = line(helen, hers);
        assertLies(Listing.WITH_AUTHOR, Listing.OWED_PROOF, listed);
        assertEquals(Typesetting.FAILED,
                     listed.getTypesetting().getOutcome());
        typeset(hers, Typesetting.TYPESET);
        listed = line(helen, hers);
        assertLies(Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS, listed);
        assertEquals(Typesetting.TYPESET,
                     listed.getTypesetting().getOutcome());
    }

    /** 3.2, 3.3 */
    public void testADecisionMovesThePaper() throws Exception {
        agreed(frank, hers, "F.Stenton@example.org");
        assert(reviews.sign(frank, now(hers), "revise", REPORT, null)
               != null);
        decided(hers, Decision.REVISE);
        Listing listed = line(helen, hers);
        assertEquals("awaiting revision", listed.getState());
        assertLies(Listing.WITH_AUTHOR, Listing.OWED_REVISION, listed);
        assert(revisions.revise(eileen, now(hers),
                paper("Medieval People, Revised", "Eileen Power"), REPLY)
               != null);
        listed = line(helen, hers);
        assertEquals("revised", listed.getState());
        assertEquals("Medieval People, Revised",
                     listed.getSubmission().getTitle());
        // The requests of the first round are closed, and not counted.
        assertLies(Listing.WITH_EDITORS, Listing.OWED_REVIEWERS, listed);
        assertCounts(0, 0, 0, listed);
        decided(hers, Decision.ACCEPT);
        listed = line(helen, hers);
        assertEquals("accepted", listed.getState());
        assertLies(Listing.WITH_AUTHOR, Listing.OWED_PASSING, listed);
        typeset(hers, Typesetting.FAILED);
        assertLies(Listing.WITH_AUTHOR, Listing.OWED_PROOF,
                   line(helen, hers));
        decided(his, Decision.REJECT);
        listed = line(helen, his);
        assertEquals("rejected", listed.getState());
        assertLies(Listing.WITH_NOBODY, null, listed);
    }

    /** 3.2; WITHDRAW-1, 5 */
    public void testAPaperPassedForPressLiesWithItsEditors()
            throws Exception {
        passed(hers, eileen);
        Listing listed = line(helen, hers);
        assertEquals("passed for press", listed.getState());
        assertLies(Listing.WITH_EDITORS, Listing.OWED_PUBLICATION, listed);
        assert(withdrawals.withdraw(eileen, now(hers), WHY) != null);
        assertLies(Listing.WITH_EDITORS, Listing.OWED_RELEASE,
                   line(helen, hers));
        assert(withdrawals.release(helen, now(hers)) != null);
        listed = line(helen, hers);
        assertEquals("withdrawn", listed.getState());
        assertLies(Listing.WITH_NOBODY, null, listed);
    }

    /** 3.2, 4.4; CORRECT-1, 3.4 */
    public void testAnArticleLiesWithNobodyUnlessACorrectionWaits()
            throws Exception {
        published(hers, eileen);
        Listing listed = line(helen, hers);
        assertEquals("published", listed.getState());
        assertLies(Listing.WITH_NOBODY, null, listed);
        assert(!listed.isRetracted());
        assert(!listed.isWithheld());
        Correction proposed = corrections.propose(eileen, now(hers),
                                                  CORRECTION);
        assertLies(Listing.WITH_EDITORS, Listing.OWED_CORRECTION,
                   line(helen, hers));
        assert(corrections.publish(helen, now(hers),
                                   proposed.getAssertionNo()) != null);
        assertLies(Listing.WITH_NOBODY, null, line(helen, hers));
        assert(retractions.retract(helen, now(hers), NOTICE) != null);
        withholdings.withhold(hers.getHandle(),
                              "Withheld by the order of a court.");
        listed = line(helen, hers);
        assertEquals("published", listed.getState());
        assert(listed.isRetracted());
        assert(listed.isWithheld());
    }

    /** 3.4; REVIEW-1, 6.3 */
    public void testAPaperOfTheReadersOwnIsNotPlaced() throws Exception {
        // Helen Cam asks Frank Stenton about Miles's paper; he agrees.
        agreed();
        Listing own = line(miles, his);
        assert(own.isOwn());
        assertEquals("submitted", own.getState());
        assertLies(null, null, own);
        assertCounts(0, 0, 0, own);
        Listing asEditor = line(helen, his);
        assert(!asEditor.isOwn());
        assertLies(Listing.WITH_REVIEWERS, Listing.OWED_REVIEWS, asEditor);
        assertCounts(0, 1, 0, asEditor);
        // Of Eileen Power's paper he is one of the editors.
        Listing other = line(miles, hers);
        assert(!other.isOwn());
        assertLies(Listing.WITH_EDITORS, Listing.OWED_REVIEWERS, other);
    }
}
