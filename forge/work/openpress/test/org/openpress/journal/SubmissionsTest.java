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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.WorkEvent;
import org.openpress.work.Works;

/**
 * Submitting a paper to a journal, against the scratch database.  The
 * section numbers are those of the note doc/submission.txt
 * (SUBMIT-1).
 */
public class SubmissionsTest extends TestCase {

    private Scratch scratch;
    private Journals journals;
    private Works works;
    private Submissions submissions;
    private Account miles;
    private Account eileen;
    private Account stranger;

    public SubmissionsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            Accounts accounts = new Accounts(scratch.database(), 259200);
            journals = new Journals(scratch.database());
            works = new Works(scratch.database(),
                                    new FileStore(scratch.root()), "1999.1");
            submissions = new Submissions(scratch.database(), works);
            journals.found("stubbs", "The Stubbs Review");
            journals.found("logic", "Oxford Logic Papers");
            miles = JournalsTest.open(scratch, accounts, "Miles McCarthy",
                                      "Miles.McCarthy@example.ac.uk");
            eileen = JournalsTest.open(scratch, accounts, "Eileen Power",
                                       "Eileen.Power@example.ac.uk");
            stranger = JournalsTest.open(scratch, accounts, "A. Stranger",
                                         "Stranger@example.invalid");
            journals.appoint("stubbs", "Miles.McCarthy@example.ac.uk");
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

    private Manuscript paper(String title) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle(title);
        manuscript.setAbstract("Who bought railway shares in 1845.");
        manuscript.addAuthor("Eileen Power", null);
        manuscript.addFile("medieval.tex", scratch.written("medieval.tex",
                "\\documentclass{article}\n\\begin{document}\n"
                + "\\end{document}\n"));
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

    private int rows(String table) throws Exception {
        return Integer.parseInt(scratch.found("select count(*) from " + table));
    }

    /** 4.6, 7 */
    public void testSubmittingStoresTheWorkAndWhoSentItWhere()
            throws Exception {
        Work work = submissions.submit(eileen, "stubbs",
                                       paper("Medieval People"));
        assertEquals("1999.1/0001", work.getHandle());
        assertEquals(Work.SUBMITTED, work.getState());
        assertEquals(1, work.getRevisions().size());
        WorkEvent submitted = (WorkEvent) work.getHistory().get(0);
        assertEquals(WorkEvent.SUBMITTED, submitted.getEvent());
        assertEquals(new Integer(eileen.getPersonNo()),
                     submitted.getPersonNo());
        Submission submission = submissions.ofWork(work.getWorkNo());
        assertEquals("stubbs", submission.getJournalCode());
        assertEquals("The Stubbs Review", submission.getJournalTitle());
        assertEquals(eileen.getPersonNo(), submission.getPersonNo());
        assertEquals("Eileen Power", submission.getSubmitter());
        assertEquals("Medieval People", submission.getTitle());
        assertEquals("1999.1/0001", submission.getHandle());
        assert("no time", submission.getSubmittedAt() != null);
    }

    /** 5.1, 5.2 */
    public void testTheSubmitterAndEachEditorAreWritten() throws Exception {
        journals.appoint("stubbs", "Stranger@example.invalid");
        submissions.submit(eileen, "stubbs", paper("Medieval People"));
        List letters = letters();
        assertEquals(3, letters.size());
        Map received = (Map) letters.get(0);
        assertEquals("submission-received", received.get("message"));
        assertEquals("Eileen.Power@example.ac.uk", received.get("to"));
        assertEquals("Eileen Power", received.get("name"));
        assertEquals("Medieval People", received.get("title"));
        assertEquals("The Stubbs Review", received.get("journal"));
        assertEquals("1999.1/0001", received.get("handle"));
        // The editors in order of name.
        assertEquals("Stranger@example.invalid",
                     ((Map) letters.get(1)).get("to"));
        Map arrived = (Map) letters.get(2);
        assertEquals("submission-arrived", arrived.get("message"));
        assertEquals("Miles.McCarthy@example.ac.uk", arrived.get("to"));
        assertEquals("Miles McCarthy", arrived.get("name"));
        assertEquals("Eileen Power", arrived.get("submitter"));
        assertEquals("Medieval People", arrived.get("title"));
        assertEquals("1999.1/0001", arrived.get("handle"));
    }

    /** 4.6: all or nothing. */
    public void testToNoJournalNothingIsStored() throws Exception {
        try {
            submissions.submit(eileen, "bodleian", paper("Medieval People"));
            fail("submitted to no journal");
        } catch (IllegalArgumentException e) {
            assert(e.getMessage(), e.getMessage().indexOf("bodleian") >= 0);
        }
        assertEquals(0, rows("op_work"));
        assertEquals(0, rows("op_submission"));
        assertEquals(0, rows("job"));
    }

    /** 4.6: all or nothing. */
    public void testAManuscriptUnfitToStoreLeavesNothing() throws Exception {
        try {
            submissions.submit(eileen, "stubbs", paper("  "));
            fail("submitted without a title");
        } catch (IllegalArgumentException e) {
        }
        assertEquals(0, rows("op_work"));
        assertEquals(0, rows("job"));
    }

    /** 6.1 */
    public void testWhoMaySeeAWork() throws Exception {
        Work work = submissions.submit(eileen, "stubbs",
                                       paper("Medieval People"));
        assert("the submitter", submissions.maySee(eileen, work));
        assert("the editor", submissions.maySee(miles, work));
        assert("a stranger", !submissions.maySee(stranger, work));
        assert("nobody", !submissions.maySee(null, work));
        journals.appoint("logic", "Stranger@example.invalid");
        assert("another journal's editor",
               !submissions.maySee(stranger, work));
    }

    /** 6.3 */
    public void testAPersonsSubmissionsLatestFirst() throws Exception {
        submissions.submit(eileen, "stubbs", paper("Medieval People"));
        submissions.submit(miles, "stubbs", paper("Railway Mania"));
        submissions.submit(eileen, "logic", paper("The Wool Trade"));
        List hers = submissions.ofPerson(eileen.getPersonNo());
        assertEquals(2, hers.size());
        assertEquals("The Wool Trade", ((Submission) hers.get(0)).getTitle());
        assertEquals("Oxford Logic Papers",
                     ((Submission) hers.get(0)).getJournalTitle());
        assertEquals("Medieval People", ((Submission) hers.get(1)).getTitle());
        assertEquals(0, submissions.ofPerson(stranger.getPersonNo()).size());
    }

    /** EDITOR-1, 3.3 */
    public void testAJournalsSubmissionsLatestFirst() throws Exception {
        submissions.submit(eileen, "stubbs", paper("Medieval People"));
        submissions.submit(eileen, "logic", paper("The Wool Trade"));
        submissions.submit(stranger, "stubbs", paper("Railway Mania"));
        int stubbs = journals.named("stubbs").getJournalNo();
        List to = submissions.toJournal(stubbs);
        assertEquals(2, to.size());
        Submission latest = (Submission) to.get(0);
        assertEquals("Railway Mania", latest.getTitle());
        assertEquals("1999.1/0003", latest.getHandle());
        assertEquals("A. Stranger", latest.getSubmitter());
        assert("no time", latest.getSubmittedAt() != null);
        assertEquals("Medieval People", ((Submission) to.get(1)).getTitle());
        journals.found("bodleian", "The Bodleian Record");
        assertEquals(0, submissions.toJournal(
                journals.named("bodleian").getJournalNo()).size());
    }

    /** EDITOR-1, 3.3: the title and number of the latest revision. */
    public void testAJournalsSubmissionsByTheirLatestRevision()
            throws Exception {
        Work work = submissions.submit(eileen, "stubbs",
                                       paper("Medieval People"));
        works.revise(work.getHandle(), paper("Medieval People, revised"));
        Submission listed = (Submission) submissions.toJournal(
                journals.named("stubbs").getJournalNo()).get(0);
        assertEquals("Medieval People, revised", listed.getTitle());
        assertEquals(2, listed.getRevisionNo());
    }

    /** TYPESET-1, 3.1 */
    public void testTheRevisionIsQueuedForTypesetting() throws Exception {
        Work work = submissions.submit(eileen, "stubbs",
                                       paper("Medieval People"));
        String bodies = scratch.found("select body from job"
                                      + " where queue = 'typeset'");
        Map job = ObjectLiteral.read(bodies);
        assertEquals(work.getHandle(), job.get("work"));
        assertEquals(new Long(1), job.get("revision"));
        assertEquals(2, job.size());
    }
}
