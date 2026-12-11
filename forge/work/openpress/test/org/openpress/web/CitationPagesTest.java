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
package org.openpress.web;

import java.io.File;

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Decisions;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.citation.Citations;
import org.openpress.journal.Retractions;
import org.openpress.journal.Withholdings;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Citations between works held here, on the pages of the two
 * articles (note doc/citation-3.txt, CITE-3).
 */
public class CitationPagesTest extends TestCase {

    private static final String PUBLIC = "/works/1999.1/0001";
    private static final String COUNTING = "/works/1999.1/0002";

    /** The references of the second paper, which names the first. */
    private static final String CITING =
        "@book{francis1851,\n"
        + "  author = {John Francis},\n"
        + "  title  = {A History of the English Railway}\n"
        + "}\n"
        + "\n"
        + "@article{1999.1/0001,\n"
        + "  author = {Miles McCarthy},\n"
        + "  title  = {{The Speculative Public}},\n"
        + "  handle = { 1999.1/0001 }\n"
        + "}\n";

    /** References that name no work of this press, and its own. */
    private static final String ELSEWHERE =
        "@article{a, title = {Elsewhere}, handle = {10.1000/182}}\n"
        + "\n"
        + "@article{b, title = {Itself}, handle = {1999.1/0002}}\n"
        + "\n"
        + "@article{c, title = {Nothing}, handle = {}}\n"
        + "\n"
        + "@article{d, title = {No Such}, handle = {1999.1/0099}}\n";

    private Scratch scratch;
    private Works works;
    private Submissions submissions;
    private Decisions decisions;
    private Typesettings typesettings;
    private Passings passings;
    private Publications publications;
    private Retractions retractions;
    private Withholdings withholdings;
    private FileStore store;
    private ShowWork showWork;
    private Account miles;
    private Account helen;
    private Work his;
    private Work hers;

    public CitationPagesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * an issue open; a paper of his, 1999.1/0001, and one of hers,
     * 1999.1/0002.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            Journals journals = new Journals(scratch.database());
            store = new FileStore(scratch.root());
            works = new Works(scratch.database(), store, "1999.1");
            submissions = new Submissions(scratch.database(), works);
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            passings = new Passings(scratch.database());
            Issues issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            retractions = new Retractions(scratch.database());
            withholdings = new Withholdings(scratch.database());
            Templates templates = new Templates(new File(
                    System.getProperty("module.directory"),
                    "web/WEB-INF/templates"),
                    new Binder(PostgresConverters.registry()));
            showWork = new ShowWork(works, submissions,
                    new org.openpress.journal.Reviews(scratch.database(),
                                                      2592000),
                    decisions,
                    new org.openpress.journal.Revisions(scratch.database(),
                                                        works),
                    new org.openpress.journal.Rounds(scratch.database()),
                    publications,
                    new org.openpress.journal.Corrections(scratch.database()),
                    new org.openpress.journal.Withdrawals(scratch.database()),
                    retractions, withholdings,
                    new Citations(scratch.database()),
                    new org.openpress.identity.Identities(scratch.database(),
                            "1999.2"),
                    accounts, typesettings, templates);
            journals.found("stubbs", "The Stubbs Review");
            Journal stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            issues.open(helen, stubbs, null, "2000");
            his = paper(miles, "The Speculative Public", "Miles McCarthy");
            hers = paper(helen, "Counting the Subscribers", "Helen Cam");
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

    private Work paper(Account author, String title, String name) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract("What it says.");
        manuscript.addAuthor(name, null);
        manuscript.addFile("paper.tex", scratch.written("paper.tex",
                "\\documentclass{article}\n"));
        return submissions.submit(author, "stubbs", manuscript);
    }

    private Work now(Work work) {
        return works.find(work.getHandle());
    }

    /**
     * A proof of the latest revision of a paper, with these
     * references kept beside it, or none.
     */
    private void typeset(Work work, String references) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(now(work).getRevisions().size());
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("paper.pdf");
        typesetting.setPages(new Integer(3));
        String kept = "typeset/" + typesetting.getTypesettingNo() + "/";
        store.store(kept + "paper.pdf",
                    scratch.written("paper.pdf", "%PDF-1.2"));
        if (references != null) {
            store.store(kept + "references.bib",
                        scratch.written("references.bib", references));
        }
        typesettings.record(typesetting);
    }

    /** Accepted by the other editor and passed for press. */
    private void passed(Work work) {
        Account author = work == his ? miles : helen;
        Account editor = work == his ? helen : miles;
        if (decisions.decide(editor, now(work), "accept", "Gladly.")
                == null) {
            throw new IllegalStateException("not decided");
        }
        if (passings.pass(author, now(work), passings.typesetting(
                now(work)).getTypesettingNo()) == null) {
            throw new IllegalStateException("not passed");
        }
    }

    private void published(Work work) {
        if (publications.publish(work == his ? helen : miles, now(work))
                == null) {
            throw new IllegalStateException("not published");
        }
    }

    /** The page of a work, for anybody. */
    private String page(Work work) {
        Request browser = new Request("r", "GET",
                                      "/works/" + work.getHandle(), null);
        Map named = new HashMap();
        named.put("prefix", "1999.1");
        named.put("number", work.getHandle().substring(7));
        Response page = showWork.answer(browser.with(named));
        assertEquals(200, page.getStatus());
        return page.getText();
    }

    private void assertShows(String page, String text) {
        assert("no \"" + text + "\" in:\n" + page, page.indexOf(text) >= 0);
    }

    private void assertHides(String page, String text) {
        assert("\"" + text + "\" in:\n" + page, page.indexOf(text) < 0);
    }

    /** Both published, his first; hers cites his. */
    private void hersCitesHis() {
        typeset(his, null);
        passed(his);
        published(his);
        typeset(hers, CITING);
        passed(hers);
        published(hers);
    }

    /** 3, 4.1, 5.1 */
    public void testAnArticleSaysWhichArticlesCiteIt() {
        hersCitesHis();
        String page = page(his);
        assertShows(page, "<h2><a name=\"cited-by\">Cited by</a></h2>");
        assertShows(page, "<li>Helen Cam, <cite><a href=\"" + COUNTING
                          + "\">Counting the Subscribers</a></cite>,"
                          + " The Stubbs Review 1 (2000), no. 2.</li>");
        // After its own text and before what is said about it.
        assert(page.indexOf("<h2>Abstract</h2>") < page.indexOf("Cited by"));
        assert(page.indexOf("Cited by")
               < page.indexOf("<h2>About this article</h2>"));
        // Hers is cited by nothing.
        assertHides(page(hers), "Cited by");
    }

    /** 5.4 */
    public void testAReferenceLeadsToTheArticleItNames() {
        hersCitesHis();
        String page = page(hers);
        assertShows(page, "<li>Miles McCarthy, <cite>The Speculative Public"
                          + "</cite>.\n<a href=\"" + PUBLIC + "\">Published"
                          + " here as 1999.1/0001</a>.</li>");
        assertShows(page, "<li>John Francis, <cite>A History of the English"
                          + " Railway</cite>.</li>");
    }

    /** 5.5 */
    public void testTheListIsKeptOutOfTheIndexOfTheSearch() {
        hersCitesHis();
        String page = page(his);
        int heading = page.indexOf("Cited by");
        int before = page.lastIndexOf("<!--htdig_noindex-->", heading);
        int after = page.indexOf("<!--/htdig_noindex-->", heading);
        assert("not marked", before >= 0 && after >= 0);
        assert("the marks are not about it",
               page.lastIndexOf("<!--/htdig_noindex-->", heading) < before);
        assert(page.indexOf("Counting the Subscribers", heading) < after);
        assert(after < page.indexOf("<h2>About this article</h2>"));
    }

    /** 4.1, 5.1, 5.4 */
    public void testAPaperNotYetPublishedCitesNothingAndIsNotLedTo() {
        typeset(his, null);
        passed(his);
        published(his);
        typeset(hers, CITING);
        passed(hers);
        // Hers is passed for press and no more.
        assertHides(page(his), "Cited by");
        published(hers);
        assertShows(page(his), "Counting the Subscribers");
    }

    /** 3.3, 4.3, 5.4 */
    public void testTheCitedPaperMayBePublishedAfterTheOneThatCitesIt() {
        typeset(hers, CITING);
        passed(hers);
        published(hers);
        // His is held and not published: the reader is led nowhere.
        assertShows(page(hers), "<cite>The Speculative Public</cite>.</li>");
        assertHides(page(hers), "Published here");
        typeset(his, null);
        passed(his);
        published(his);
        assertShows(page(hers), "Published here as 1999.1/0001</a>");
        assertShows(page(his), "<cite><a href=\"" + COUNTING + "\">Counting"
                               + " the Subscribers</a></cite>, The Stubbs"
                               + " Review 1 (2000), no. 1.</li>");
    }

    /** 4.1 */
    public void testOnlyTheProofThatWasPassedCounts() {
        typeset(his, null);
        passed(his);
        published(his);
        // Her first proof cites his paper; the one she passes does not.
        typeset(hers, CITING);
        typeset(hers, "@book{francis1851, title = {A History}}\n");
        passed(hers);
        published(hers);
        assertHides(page(his), "Cited by");
        assertHides(page(hers), "Published here");
    }

    /** 3.2, 3.3, 4.2, 5.4 */
    public void testAHandleOfNoOtherArticleHereIsNoCitation() {
        typeset(his, null);
        passed(his);
        published(his);
        typeset(hers, ELSEWHERE);
        passed(hers);
        published(hers);
        String page = page(hers);
        assertShows(page, "<cite>Elsewhere</cite>.</li>");
        assertShows(page, "<cite>Itself</cite>.</li>");
        assertShows(page, "<cite>No Such</cite>.</li>");
        assertHides(page, "Published here");
        assertHides(page, "Cited by");
        assertHides(page(his), "Cited by");
    }

    /** 5.1 */
    public void testARetractedArticleThatCitesIsListedAndMarked() {
        hersCitesHis();
        retractions.retract(miles, now(hers), "It cannot stand.");
        assertShows(page(his), "The Stubbs Review 1 (2000), no. 2."
                               + " <strong>Retracted.</strong></li>");
    }

    /** 5.2, 5.3 */
    public void testAWithheldArticleIsNotListedButAWithheldOneHasItsList() {
        hersCitesHis();
        withholdings.withhold("1999.1/0001", "By order of the court.");
        assertShows(page(his), "Counting the Subscribers");
        withholdings.withhold("1999.1/0002", "By order of the court.");
        assertHides(page(his), "Cited by");
    }

    /** 3.4 */
    public void testWhatIsRecordedIsNeverChanged() throws Exception {
        hersCitesHis();
        String[] attempts = {
            "update op_cited_handle set handle = '1999.1/0002'",
            "delete from op_cited_handle",
        };
        for (int i = 0; i < attempts.length; i++) {
            try {
                scratch.run(attempts[i]);
                fail("done: " + attempts[i]);
            } catch (java.sql.SQLException e) {
                assert(e.getMessage(), e.getMessage().indexOf(
                        "nothing_stored_is_ever_changed") >= 0);
            }
        }
    }
}
