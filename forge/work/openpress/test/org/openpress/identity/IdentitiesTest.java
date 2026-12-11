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
package org.openpress.identity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Article;
import org.openpress.journal.Decisions;
import org.openpress.journal.Issues;
import org.openpress.journal.Journal;
import org.openpress.journal.Journals;
import org.openpress.journal.JournalsTest;
import org.openpress.journal.Passings;
import org.openpress.journal.Publications;
import org.openpress.journal.Submissions;
import org.openpress.typeset.Typesetting;
import org.openpress.typeset.Typesettings;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Persons and the authors of published articles (note
 * doc/identity.txt, IDENT-1, 3 and 4).
 */
public class IdentitiesTest extends TestCase {

    private Scratch scratch;
    private Works works;
    private Submissions submissions;
    private Decisions decisions;
    private Typesettings typesettings;
    private Passings passings;
    private Issues issues;
    private Publications publications;
    private Identities identities;
    private Journal stubbs;
    private Account miles;
    private Account helen;
    private Account eileen;
    private Work his;
    private Work hers;

    public IdentitiesTest(String name) {
        super(name);
    }

    /**
     * The Stubbs Review, edited by Miles McCarthy and Helen Cam, with
     * a paper of his, 1999.1/0001, and a paper of Eileen Power's,
     * 1999.1/0002; each names A. N. Other as its second author.
     */
    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            Journals journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            decisions = new Decisions(scratch.database());
            typesettings = new Typesettings(scratch.database(), works);
            passings = new Passings(scratch.database());
            issues = new Issues(scratch.database());
            publications = new Publications(scratch.database());
            identities = new Identities(scratch.database(), "1999.2");
            journals.found("stubbs", "The Stubbs Review");
            stubbs = journals.named("stubbs");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            helen = JournalsTest.open(scratch, accounts, "Helen Cam",
                                      "Helen.Cam@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
            journals.appoint("stubbs", "Helen.Cam@example.ac.uk");
            his = submissions.submit(miles, "stubbs",
                    paper("The Speculative Public", "M. McCarthy"));
            hers = submissions.submit(eileen, "stubbs",
                    paper("Medieval People", "Eileen Power"));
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
        manuscript.setAbstract("What it says.");
        manuscript.addAuthor(author, null);
        manuscript.addAuthor("A. N. Other", "Oxford");
        manuscript.addFile("paper.tex", scratch.written("paper.tex",
                "\\documentclass{article}\n"));
        return manuscript;
    }

    private Work now(Work work) {
        return works.find(work.getHandle());
    }

    /** Typeset, accepted, passed and published by Helen Cam. */
    private void published(Work work, Account author) throws Exception {
        if (issues.current(stubbs.getJournalNo()) == null) {
            issues.open(helen, stubbs, null, "2000");
        }
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(Typesetting.TYPESET);
        typesetting.setProof("paper.pdf");
        typesetting.setPages(new Integer(3));
        typesettings.record(typesetting);
        decisions.decide(helen, now(work), "accept", "Gladly.");
        passings.pass(author, now(work), typesetting.getTypesettingNo());
        if (publications.publish(helen, now(work)) == null) {
            throw new IllegalStateException("not published");
        }
        scratch.run("delete from job");
    }

    private List letters() throws Exception {
        String bodies = scratch.found("select body from job"
                + " where queue = 'mail' order by sequence");
        List letters = new ArrayList();
        StringTokenizer lines = new StringTokenizer(bodies, "\n");
        while (lines.hasMoreTokens()) {
            letters.add(ObjectLiteral.read(lines.nextToken()));
        }
        return letters;
    }

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from "
                                              + table));
    }

    private Attribution attribution(Work work, int place) {
        return (Attribution) identities.attributions(now(work))
                .get(place - 1);
    }

    /** 4.1, 4.2 */
    public void testTheEditorsOfAPublishedWorkMayIdentifyItsAuthors()
            throws Exception {
        assert(!identities.mayIdentify(helen, now(his)));
        assertEquals(0, identities.attributions(now(his)).size());
        published(his, miles);
        assert(identities.mayIdentify(helen, now(his)));
        // Its submitter is not one of its editors, though he edits
        // the journal.
        assert(!identities.mayIdentify(miles, now(his)));
        assert(!identities.mayIdentify(eileen, now(his)));
        assert(!identities.mayIdentify(null, now(his)));
        List attributions = identities.attributions(now(his));
        assertEquals(2, attributions.size());
        Attribution first = (Attribution) attributions.get(0);
        assertEquals(1, first.getPlace());
        assertEquals("M. McCarthy", first.getName());
        assert(first.getPersonNo() == null);
        assert(first.getHandle() == null);
        Attribution second = (Attribution) attributions.get(1);
        assertEquals(2, second.getPlace());
        assertEquals("A. N. Other", second.getName());
        assertEquals("Oxford", second.getAffiliation());
    }

    /** 3.1, 3.4, 4.3 */
    public void testTheSubmitterIsIdentifiedAndGivenAHandle()
            throws Exception {
        published(his, miles);
        assertEquals(0, rows("op_person_handle"));
        Identification made = identities.identify(helen, now(his), "1",
                Identities.SUBMITTER, null, null);
        assertNotNull(made);
        assertEquals(new Integer(miles.getPersonNo()), made.getPersonNo());
        assertEquals(helen.getPersonNo(), made.getMadeBy());
        Attribution first = attribution(his, 1);
        assertEquals(new Integer(miles.getPersonNo()), first.getPersonNo());
        // The person's name is the press's; the byline is as written.
        assertEquals("Miles McCarthy", first.getPersonName());
        assertEquals("M. McCarthy", first.getName());
        assertEquals("1999.2/0001", first.getHandle());
        assert(attribution(his, 2).getPersonNo() == null);
        // Helen Cam and Eileen Power have accounts and no handle.
        assertEquals(1, rows("op_person_handle"));
        PersonRecord person = identities.person("1999.2/0001");
        assertEquals(miles.getPersonNo(), person.getPersonNo());
        assertEquals("Miles McCarthy", person.getName());
        assertEquals("1999.2/0001", person.getHandle());
        assert(identities.person("1999.2/0002") == null);
        assert(identities.person("1999.1/0001") == null);
        assert(identities.person("nonsense") == null);
        assert(identities.person(null) == null);
    }

    /** 4.3 */
    public void testANewPersonIsMadeWithTheNameAsThePressWritesIt()
            throws Exception {
        published(his, miles);
        int persons = rows("op_person");
        assertNotNull(identities.identify(helen, now(his), "2",
                Identities.NEW, null, "  Alan N. Other "));
        assertEquals(persons + 1, rows("op_person"));
        Attribution second = attribution(his, 2);
        assertEquals("Alan N. Other", second.getPersonName());
        assertEquals("A. N. Other", second.getName());
        assertEquals("1999.2/0001", second.getHandle());
        // A person, and no account.
        assertEquals("0", scratch.found("select count(*) from op_account"
                + " where person_no = " + second.getPersonNo()));
    }

    /** 3.3, 4.3, 6.1 */
    public void testAPersonOfAHandleIsIdentifiedOnAnotherArticle()
            throws Exception {
        published(his, miles);
        published(hers, eileen);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        assertNotNull(identities.identify(miles, now(hers), "2",
                Identities.HANDLE, " 1999.2/0001 ", null));
        assertEquals(attribution(his, 2).getPersonNo(),
                     attribution(hers, 2).getPersonNo());
        assertEquals("1999.2/0001", attribution(hers, 2).getHandle());
        // The handle is given once.
        assertEquals(1, rows("op_person_handle"));
        identities.identify(miles, now(hers), "1", Identities.SUBMITTER,
                            null, null);
        assertEquals("1999.2/0002", attribution(hers, 1).getHandle());
        // The latest published first.
        List articles = identities.articlesOf(
                identities.person("1999.2/0001"));
        assertEquals(2, articles.size());
        assertEquals("1999.1/0002",
                     ((Article) articles.get(0)).getHandle());
        assertEquals("Medieval People",
                     ((Article) articles.get(0)).getTitle());
        assertEquals("1999.1/0001",
                     ((Article) articles.get(1)).getHandle());
        assertEquals(1, identities.articlesOf(
                identities.person("1999.2/0002")).size());
    }

    /** 4.4 */
    public void testWhatIsRefused() throws Exception {
        published(his, miles);
        Work work = now(his);
        assert(identities.objections(work, "1", Identities.SUBMITTER, null,
                                     null).isEmpty());
        assert(identities.objections(work, "2", Identities.NEW, null,
                                     "Alan N. Other").isEmpty());
        assertNotNull(identities.objections(work, "3", Identities.SUBMITTER,
                                            null, null).get("place"));
        assertNotNull(identities.objections(work, "one",
                Identities.SUBMITTER, null, null).get("place"));
        assertNotNull(identities.objections(work, null, Identities.SUBMITTER,
                                            null, null).get("place"));
        assertNotNull(identities.objections(work, "1", "somebody", null,
                                            null).get("who"));
        assertNotNull(identities.objections(work, "1", null, null,
                                            null).get("who"));
        assertEquals("No person here has that handle.",
                     identities.objections(work, "1", Identities.HANDLE,
                             "1999.2/0001", null).get("handle"));
        assertNotNull(identities.objections(work, "1", Identities.HANDLE,
                                            " ", null).get("handle"));
        assertNotNull(identities.objections(work, "1", Identities.NEW, null,
                                            "  ").get("name"));
        StringBuffer longName = new StringBuffer();
        while (longName.length() < 201) {
            longName.append('a');
        }
        assertNotNull(identities.objections(work, "1", Identities.NEW, null,
                longName.toString()).get("name"));
        assert(identities.objections(work, "1", Identities.NEW, null,
                longName.toString().substring(1)).isEmpty());
        // Nobody is set aside where nobody is identified.
        assertNotNull(identities.objections(work, "1", Identities.NOBODY,
                                            null, null).get("who"));
        identities.identify(helen, work, "1", Identities.SUBMITTER, null,
                            null);
        // Already so.
        assertNotNull(identities.objections(work, "1", Identities.SUBMITTER,
                                            null, null).get("who"));
        assertNotNull(identities.objections(work, "1", Identities.HANDLE,
                                            "1999.2/0001", null).get("who"));
        // The same person twice in one byline.
        assertNotNull(identities.objections(work, "2", Identities.SUBMITTER,
                                            null, null).get("who"));
        assertNotNull(identities.objections(work, "2", Identities.HANDLE,
                                            "1999.2/0001", null).get("who"));
        assert(identities.objections(work, "1", Identities.NOBODY, null,
                                     null).isEmpty());
        int stored = rows("op_identification");
        try {
            identities.identify(helen, work, "2", Identities.SUBMITTER, null,
                                null);
            fail("identified twice");
        } catch (IllegalArgumentException e) {
            assertEquals(stored, rows("op_identification"));
        }
    }

    /** 4.2 */
    public void testNobodyElseIdentifies() throws Exception {
        assert(identities.identify(helen, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        published(his, miles);
        assert(identities.identify(miles, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        assert(identities.identify(eileen, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        assert(identities.identify(null, now(his), "1",
                Identities.SUBMITTER, null, null) == null);
        assertEquals(0, rows("op_identification"));
        assertEquals(0, rows("op_person_handle"));
    }

    /** 4.5, 6.2, 3.3 */
    public void testALaterIdentificationTakesThePlaceOfAnEarlier()
            throws Exception {
        published(his, miles);
        identities.identify(helen, now(his), "1", Identities.NEW, null,
                            "Michael McCarthy");
        assertEquals("1999.2/0001", attribution(his, 1).getHandle());
        identities.identify(helen, now(his), "1", Identities.SUBMITTER, null,
                            null);
        assertEquals("Miles McCarthy", attribution(his, 1).getPersonName());
        assertEquals("1999.2/0002", attribution(his, 1).getHandle());
        assertEquals(2, rows("op_identification"));
        // The first person keeps the handle and has no article.
        PersonRecord first = identities.person("1999.2/0001");
        assertEquals("Michael McCarthy", first.getName());
        assertEquals(0, identities.articlesOf(first).size());
        assertEquals(1, identities.articlesOf(
                identities.person("1999.2/0002")).size());
        Identification none = identities.identify(helen, now(his), "1",
                Identities.NOBODY, null, null);
        assert(none.getPersonNo() == null);
        assert(attribution(his, 1).getPersonNo() == null);
        assert(attribution(his, 1).getHandle() == null);
        assertEquals(3, rows("op_identification"));
        assertEquals(0, identities.articlesOf(
                identities.person("1999.2/0002")).size());
        String[] attempts = {
            "update op_identification set person_no = 1",
            "delete from op_identification",
            "update op_person_handle set handle = '1999.2/0009'",
            "delete from op_person_handle",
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

    /** 4.7 */
    public void testAPersonWithAnAccountIsToldAndNobodyElse()
            throws Exception {
        published(his, miles);
        identities.identify(helen, now(his), "2", Identities.NEW, null,
                            "Alan N. Other");
        assertEquals(0, letters().size());
        identities.identify(helen, now(his), "1", Identities.SUBMITTER, null,
                            null);
        List letters = letters();
        assertEquals(1, letters.size());
        Map letter = (Map) letters.get(0);
        assertEquals("person-identified", letter.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", letter.get("to"));
        assertEquals("Miles McCarthy", letter.get("name"));
        assertEquals("M. McCarthy", letter.get("written"));
        assertEquals("The Speculative Public", letter.get("title"));
        assertEquals("The Stubbs Review", letter.get("journal"));
        assertEquals("1999.1/0001", letter.get("handle"));
        assertEquals("1999.2/0002", letter.get("person"));
        assertEquals("Helen Cam", letter.get("editor"));
        // Setting it aside sends nothing.
        identities.identify(helen, now(his), "1", Identities.NOBODY, null,
                            null);
        assertEquals(1, letters().size());
    }

    /** 4.7: an editor who names themself needs no letter. */
    public void testAnEditorIsNotToldOfWhatTheyDidThemselves()
            throws Exception {
        published(his, miles);
        // Helen Cam has a handle from an article elsewhere, and says
        // that she is the second author of his.
        scratch.run("insert into op_person_handle values ("
                    + helen.getPersonNo() + ", '1999.2/0099', 'now')");
        identities.identify(helen, now(his), "2", Identities.HANDLE,
                            "1999.2/0099", null);
        assertEquals(new Integer(helen.getPersonNo()),
                     attribution(his, 2).getPersonNo());
        assertEquals(0, letters().size());
    }
}
