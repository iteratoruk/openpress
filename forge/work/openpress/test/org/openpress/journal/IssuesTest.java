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
 * Issues and publication, against the scratch database.  The section
 * numbers are those of the note doc/publication.txt (PUBLISH-1).
 */
public class IssuesTest extends TestCase {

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
    private Journal stubbs;
    private Accounts accounts;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Account frank;
    private Work his;
    private Work hers;

    public IssuesTest(String name) {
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

    /** 3.1 */
    public void testAnEditorOfTheJournalOpensItsIssues() throws Exception {
        assert("not by an editor", issues.mayOpen(helen, stubbs));
        assert("not by an editor who writes for it",
               issues.mayOpen(miles, stubbs));
        assert("by an author", !issues.mayOpen(eileen, stubbs));
        assert("by nobody", !issues.mayOpen(null, stubbs));
        assert("by an editor of another journal",
               !issues.mayOpen(helen, journals.named("logic")));
        assert(issues.open(eileen, stubbs, null, "2000") == null);
        assert(issues.open(null, stubbs, null, "2000") == null);
        assertEquals(0, rows("op_issue"));
    }

    /** 3.2 */
    public void testTheFirstIssueIsIssueOneOfVolumeOne() throws Exception {
        assert("an issue already", issues.current(stubbs.getJournalNo())
                                   == null);
        assert(issues.ofJournal(stubbs.getJournalNo()).isEmpty());
        assert(issues.objections(stubbs, null, "2000").isEmpty());
        Issue first = issues.open(helen, stubbs, null, "2000");
        assert("not opened", first != null);
        assertEquals(1, first.getVolume());
        assertEquals(1, first.getIssue());
        assertEquals(2000, first.getYear());
        assertEquals(helen.getPersonNo(), first.getOpenedBy());
        assertEquals("stubbs", first.getJournalCode());
        assertEquals("The Stubbs Review", first.getJournalTitle());
        assert(first.getOpenedAt() != null);
        Issue current = issues.current(stubbs.getJournalNo());
        assertEquals(first.getIssueNo(), current.getIssueNo());
        assert("closed", current.isOpen());
        assertEquals(0, current.getArticles());
    }

    /** 3.2, 3.4 */
    public void testTheNextIsTheNextIssueOrTheNextVolume() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        assert("which is not said",
               issues.objections(stubbs, null, "2000").containsKey("next"));
        assert(issues.objections(stubbs, "both", "2000").containsKey("next"));
        Issue second = issues.open(helen, stubbs, Issues.NEXT_ISSUE, "2000");
        assertEquals(1, second.getVolume());
        assertEquals(2, second.getIssue());
        Issue third = issues.open(miles, stubbs, Issues.NEXT_VOLUME, "2001");
        assertEquals(2, third.getVolume());
        assertEquals(1, third.getIssue());
        Issue fourth = issues.open(helen, stubbs, Issues.NEXT_ISSUE, "2001");
        assertEquals(2, fourth.getVolume());
        assertEquals(2, fourth.getIssue());
        List all = issues.ofJournal(stubbs.getJournalNo());
        assertEquals(4, all.size());
        assertEquals(fourth.getIssueNo(), ((Issue) all.get(0)).getIssueNo());
        assert("the latest is closed", ((Issue) all.get(0)).isOpen());
        for (int i = 1; i < all.size(); i++) {
            assert("an earlier one is open", !((Issue) all.get(i)).isOpen());
        }
        assertEquals(1, ((Issue) all.get(3)).getVolume());
        assertEquals(1, ((Issue) all.get(3)).getIssue());
        // Another journal has its own.
        journals.appoint("logic", "Helen.Cam@example.ac.uk");
        Issue other = issues.open(helen, journals.named("logic"), null,
                                  "2000");
        assertEquals(1, other.getVolume());
        assertEquals(1, other.getIssue());
    }

    /** 3.3 */
    public void testAnIssueBearsAYearNotBeforeTheLast() throws Exception {
        String[] wrong = { null, "", "MM", "200", "20000", "-200", "20.0" };
        for (int i = 0; i < wrong.length; i++) {
            assert(String.valueOf(wrong[i]), issues.objections(stubbs, null,
                    wrong[i]).containsKey("year"));
        }
        try {
            issues.open(helen, stubbs, null, "MM");
            fail("opened");
        } catch (IllegalArgumentException e) {
            assertEquals(0, rows("op_issue"));
        }
        issues.open(helen, stubbs, null, " 2000 ");
        assert(issues.objections(stubbs, Issues.NEXT_ISSUE, "1999")
               .containsKey("year"));
        assert(issues.objections(stubbs, Issues.NEXT_ISSUE, "2000")
               .isEmpty());
        assert(issues.objections(stubbs, Issues.NEXT_VOLUME, "2001")
               .isEmpty());
    }

    /** 3.4, 6.3 */
    public void testAnIssueIsFoundByItsPlaceAndNeverChanged()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        Issue found = issues.numbered("stubbs", 1, 1);
        assertEquals(2000, found.getYear());
        assertEquals("The Stubbs Review", found.getJournalTitle());
        assert("closed", found.isOpen());
        assert(issues.numbered("stubbs", 1, 2) == null);
        assert(issues.numbered("stubbs", 2, 1) == null);
        assert(issues.numbered("nosuch", 1, 1) == null);
        try {
            scratch.run("update op_issue set year = 1999");
            fail("changed");
        } catch (SQLException e) {
            // As it should be.
        }
        try {
            scratch.run("delete from op_issue");
            fail("removed");
        } catch (SQLException e) {
            assertEquals(1, rows("op_issue"));
        }
    }

    /** 4.1 */
    public void testAnEditorOfTheWorkPublishesItOncePassedForPress()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        typeset(his, Typesetting.TYPESET);
        decided(his, Decision.ACCEPT);
        assert("before it is passed",
               !publications.mayPublish(helen, now(his)));
        assert(publications.publish(helen, now(his)) == null);
        passings.pass(miles, now(his),
                      passings.typesetting(now(his)).getTypesettingNo());
        assert("not by an editor", publications.mayPublish(helen, now(his)));
        assert("by its author, though an editor",
               !publications.mayPublish(miles, now(his)));
        assert("by a stranger", !publications.mayPublish(frank, now(his)));
        assert("by nobody", !publications.mayPublish(null, now(his)));
        assert(publications.publish(miles, now(his)) == null);
        assert(publications.publish(null, now(his)) == null);
        assert(publications.ofWork(his.getWorkNo()) == null);
        assertEquals(0, rows("op_article"));
    }

    /** 4.3 */
    public void testNothingIsPublishedWhileNoIssueIsOpen() throws Exception {
        passed(his, miles);
        assert("an issue", publications.destination(now(his)) == null);
        assert(publications.publish(helen, now(his)) == null);
        assertEquals(Work.PASSED, now(his).getState());
        assertEquals(0, rows("op_article"));
        Issue opened = issues.open(helen, stubbs, null, "2000");
        assertEquals(opened.getIssueNo(),
                     publications.destination(now(his)).getIssueNo());
    }

    /** 2, 4.4 */
    public void testPublishingMakesAnArticleInTheOpenIssue()
            throws Exception {
        Issue issue = issues.open(helen, stubbs, null, "2000");
        passed(his, miles);
        int proof = passings.ofWork(his.getWorkNo()).getTypesettingNo();
        scratch.run("delete from job");
        Article article = publications.publish(helen, now(his));
        assert("not published", article != null);
        assertEquals(his.getWorkNo(), article.getWorkNo());
        assertEquals("1999.1/0001", article.getHandle());
        assertEquals(issue.getIssueNo(), article.getIssueNo());
        assertEquals("stubbs", article.getJournalCode());
        assertEquals("The Stubbs Review", article.getJournalTitle());
        assertEquals(1, article.getVolume());
        assertEquals(1, article.getIssue());
        assertEquals(2000, article.getYear());
        assertEquals(1, article.getArticle());
        assertEquals(1, article.getRevisionNo());
        assertEquals(proof, article.getTypesettingNo());
        assertEquals("paper.pdf", article.getProof());
        assertEquals(new Integer(3), article.getPages());
        assertEquals("The Speculative Public", article.getTitle());
        assertEquals("Miles McCarthy and A. N. Other", article.getAuthors());
        assertEquals(helen.getPersonNo(), article.getPublishedBy());
        assert(article.getPublishedAt() != null);
        assertEquals("The Stubbs Review 1 (2000), no. 1",
                     article.getCitation());
        assertEquals(Work.PUBLISHED, now(his).getState());
        assertEquals("published", lastEvent(his));
        assertEquals(String.valueOf(helen.getPersonNo()), scratch.found(
                "select person_no from op_work_event where sequence ="
                + " (select max(sequence) from op_work_event)"));
        assert(works.disagreements().isEmpty());
        Article found = publications.ofWork(his.getWorkNo());
        assertEquals(1, found.getArticle());
        assertEquals("Miles McCarthy and A. N. Other", found.getAuthors());
        assertEquals(1, issues.current(stubbs.getJournalNo()).getArticles());
    }

    /** 4.4 */
    public void testItsAuthorIsToldWithTheCitation() throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passed(his, miles);
        scratch.run("delete from job");
        publications.publish(helen, now(his));
        List told = letters();
        assertEquals(1, told.size());
        Map letter = (Map) told.get(0);
        assertEquals("article-published", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals("The Stubbs Review 1 (2000), no. 1",
                     letter.get("citation"));
    }

    /** 2, 3.4, 4.4 */
    public void testArticlesAreNumberedThroughTheVolume() throws Exception {
        Work third = submissions.submit(frank, "stubbs",
                paper("Anglo-Saxon England", "Frank Stenton"));
        Issue first = issues.open(helen, stubbs, null, "2000");
        passed(his, miles);
        passed(hers, eileen);
        passed(third, frank);
        assertEquals(1, publications.publish(helen, now(his)).getArticle());
        // The next issue of the volume: the numbers run on.
        Issue second = issues.open(helen, stubbs, Issues.NEXT_ISSUE, "2000");
        Article next = publications.publish(helen, now(hers));
        assertEquals(2, next.getArticle());
        assertEquals(1, next.getVolume());
        assertEquals(2, next.getIssue());
        assertEquals("The Stubbs Review 1 (2000), no. 2", next.getCitation());
        // The next volume: they begin again.
        issues.open(helen, stubbs, Issues.NEXT_VOLUME, "2001");
        Article last = publications.publish(helen, now(third));
        assertEquals(1, last.getArticle());
        assertEquals(2, last.getVolume());
        assertEquals("The Stubbs Review 2 (2001), no. 1", last.getCitation());
        // Each issue has its own, and a closed one takes no more.
        List inFirst = publications.ofIssue(first.getIssueNo());
        assertEquals(1, inFirst.size());
        assertEquals("1999.1/0001", ((Article) inFirst.get(0)).getHandle());
        assertEquals("Miles McCarthy and A. N. Other",
                     ((Article) inFirst.get(0)).getAuthors());
        List inSecond = publications.ofIssue(second.getIssueNo());
        assertEquals(1, inSecond.size());
        assertEquals("Medieval People",
                     ((Article) inSecond.get(0)).getTitle());
        List all = issues.ofJournal(stubbs.getJournalNo());
        assertEquals(1, ((Issue) all.get(0)).getArticles());
        assertEquals(1, ((Issue) all.get(1)).getArticles());
        assertEquals(1, ((Issue) all.get(2)).getArticles());
    }

    /** 4.5 */
    public void testAWorkIsPublishedOnceAndThatIsTheEndOfIt()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passed(his, miles);
        assert(publications.publish(helen, now(his)) != null);
        assert("twice", publications.publish(helen, now(his)) == null);
        assertEquals(1, rows("op_article"));
        assert(!publications.mayPublish(helen, now(his)));
        assert("open", !decisions.isOpen(now(his)));
        assert(decisions.decide(helen, now(his), Decision.REJECT, WORDS)
               == null);
        assert(revisions.occasion(miles, now(his)) == null);
        assert(!passings.awaited(miles, now(his)));
        try {
            scratch.run("update op_article set article = 2");
            fail("changed");
        } catch (SQLException e) {
            // As it should be.
        }
        try {
            scratch.run("delete from op_article");
            fail("removed");
        } catch (SQLException e) {
            assertEquals(1, rows("op_article"));
        }
    }

    /** 5.5 */
    public void testThePassingOfAPublishedWorkIsReadByAnybody()
            throws Exception {
        issues.open(helen, stubbs, null, "2000");
        passed(his, miles);
        assert("before it is published",
               passings.read(null, now(his)) == null);
        assert(passings.read(frank, now(his)) == null);
        publications.publish(helen, now(his));
        Passing read = passings.read(null, now(his));
        assert("not for anybody", read != null);
        assertEquals(Passings.terms(), read.getWords());
        assert(passings.read(frank, now(his)) != null);
    }
}
