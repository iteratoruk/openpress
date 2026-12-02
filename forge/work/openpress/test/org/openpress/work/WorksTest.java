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
package org.openpress.work;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.List;

import junit.framework.TestCase;

import org.openpress.files.FileStore;
import org.openpress.files.FileStoreException;

/**
 * Section numbers are those of the note doc/works.txt.
 */
public class WorksTest extends TestCase {

    private Scratch scratch;
    private Works works;

    public WorksTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        works = new Works(scratch.database(), new FileStore(scratch.root()),
                          "1999.1");
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Manuscript manuscript() {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle("On Small Particles");
        manuscript.setAbstract("We find that they are small.");
        manuscript.addAuthor("A. N. Fenwick", "University of Oxford");
        manuscript.addAuthor("Siobhan O'Brien", null);
        manuscript.addFile("paper.tex",
                           scratch.written("upload1", "\\title{Particles}\n"));
        manuscript.addFile("figures/one.eps", scratch.written("upload2", "abc"));
        return manuscript;
    }

    private String inStore(String path) throws IOException {
        Reader in = new FileReader(new File(scratch.root(), path));
        StringBuffer text = new StringBuffer();
        for (int c = in.read(); c >= 0; c = in.read()) {
            text.append((char) c);
        }
        in.close();
        return text.toString();
    }

    /** How many rows a table has. */
    private String rows(String table) throws Exception {
        return scratch.found("select count(*) from " + table);
    }

    private static Revision revision(Work work, int number) {
        return (Revision) work.getRevisions().get(number - 1);
    }

    // How a work is known

    /** 3.1, 7.4 */
    public void testAWorkIsGivenAHandleWhenFirstStored() throws Exception {
        Work first = works.submit(manuscript());
        Work second = works.submit(manuscript());

        assertEquals("1999.1/0001", first.getHandle());
        assertEquals("1999.1/0002", second.getHandle());
        assertEquals("submitted", first.getState());
        assertEquals("1|1999.1/0001|submitted\n2|1999.1/0002|submitted",
                scratch.found("select work_no, handle, state from op_work"
                              + " order by work_no"));
    }

    /** 3.1 */
    public void testANumberOfMoreThanFourDigitsIsWrittenInFull()
            throws Exception {
        scratch.found("select setval('op_work_number', 12344)");

        assertEquals("1999.1/12345", works.submit(manuscript()).getHandle());
    }

    /** 3.3 */
    public void testAWorkIsFoundByItsHandle() {
        works.submit(manuscript());
        Manuscript other = manuscript();
        other.setTitle("On Large Particles");
        works.submit(other);

        Work found = works.find("1999.1/0002");

        assertEquals(2, found.getWorkNo());
        assertEquals("1999.1/0002", found.getHandle());
        assertEquals("On Large Particles", revision(found, 1).getTitle());
        assertEquals(null, works.find("1999.1/0003"));
        assertEquals(null, works.find("nonsense"));
    }

    // Revisions

    /** 4.1, 4.2, 4.3 */
    public void testAManuscriptSubmittedIsRevisionOne() throws Exception {
        Work work = works.submit(manuscript());

        assertEquals(1, work.getRevisions().size());
        Revision revision = revision(work, 1);
        assertEquals(1, revision.getRevisionNo());
        assertEquals("On Small Particles", revision.getTitle());
        assertEquals("We find that they are small.", revision.getAbstract());
        assert(revision.getStoredAt() != null);
        assertEquals(2, revision.getByline().size());
        BylineEntry first = (BylineEntry) revision.getByline().get(0);
        BylineEntry second = (BylineEntry) revision.getByline().get(1);
        assertEquals("A. N. Fenwick", first.getName());
        assertEquals("University of Oxford", first.getAffiliation());
        assertEquals(1, first.getPlace());
        assertEquals("Siobhan O'Brien", second.getName());
        assertEquals(null, second.getAffiliation());
        assertEquals(2, second.getPlace());
        assertEquals("1|1|On Small Particles|We find that they are small.",
                scratch.found("select work_no, revision_no, title, abstract"
                              + " from op_revision"));
    }

    /** 5.1, 5.3 */
    public void testTheFilesOfARevisionAreKeptInTheFileStore()
            throws Exception {
        Work work = works.submit(manuscript());

        List files = revision(work, 1).getFiles();
        assertEquals(2, files.size());
        RevisionFile figure = (RevisionFile) files.get(0);
        RevisionFile paper = (RevisionFile) files.get(1);
        assertEquals("figures/one.eps", figure.getName());
        assertEquals("works/0001/1/figures/one.eps", figure.getPath());
        assertEquals(3, figure.getLength());
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d",
                     figure.getSha1());
        assertEquals("paper.tex", paper.getName());
        assertEquals("works/0001/1/paper.tex", paper.getPath());
        assertEquals(18, paper.getLength());
        assertEquals("\\title{Particles}\n",
                     inStore("works/0001/1/paper.tex"));
        assertEquals("abc", inStore("works/0001/1/figures/one.eps"));
    }

    /** 4.1, 4.2, 6.1 */
    public void testARevisedWorkKeepsItsEarlierRevisions() throws Exception {
        works.submit(manuscript());
        Manuscript better = new Manuscript();
        better.setTitle("On Very Small Particles");
        better.addAuthor("A. N. Fenwick", "University of Oxford");
        better.addFile("paper.tex", scratch.written("upload3", "better"));

        Work work = works.revise("1999.1/0001", better);

        assertEquals("1999.1/0001", work.getHandle());
        assertEquals(2, work.getRevisions().size());
        Revision first = revision(work, 1);
        Revision second = revision(work, 2);
        assertEquals("On Small Particles", first.getTitle());
        assertEquals(2, first.getByline().size());
        assertEquals(2, first.getFiles().size());
        assertEquals(2, second.getRevisionNo());
        assertEquals("On Very Small Particles", second.getTitle());
        assertEquals(null, second.getAbstract());
        assertEquals(1, second.getByline().size());
        assertEquals(1, second.getFiles().size());
        assertEquals("works/0001/2/paper.tex",
                     ((RevisionFile) second.getFiles().get(0)).getPath());
        assert(!second.getStoredAt().before(first.getStoredAt()));
        assertEquals("\\title{Particles}\n",
                     inStore("works/0001/1/paper.tex"));
        assertEquals("better", inStore("works/0001/2/paper.tex"));
        assertEquals("submitted", work.getState());
    }

    /** 4.2 */
    public void testOnlyAWorkThatIsThereCanBeRevised() throws Exception {
        try {
            works.revise("1999.1/0007", manuscript());
            fail("revised");
        } catch (IllegalArgumentException e) {
            assertEquals("there is no work 1999.1/0007", e.getMessage());
        }
        assertEquals("0", rows("op_revision"));
    }

    // What is refused

    private void assertRefused(String why, Manuscript manuscript)
            throws Exception {
        try {
            works.submit(manuscript);
            fail("stored");
        } catch (IllegalArgumentException e) {
            assertEquals(why, e.getMessage());
        }
        assertEquals("0|0", rows("op_work") + "|" + rows("op_revision"));
        assert(!new File(scratch.root(), "works").exists());
    }

    /** 4.4 */
    public void testAManuscriptMustHaveATitleAnAuthorAndAFile()
            throws Exception {
        Manuscript untitled = manuscript();
        untitled.setTitle("  ");
        assertRefused("a manuscript must have a title", untitled);

        Manuscript anonymous = new Manuscript();
        anonymous.setTitle("On Small Particles");
        anonymous.addFile("paper.tex", scratch.written("upload", "abc"));
        assertRefused("a manuscript must have an author", anonymous);

        Manuscript nameless = manuscript();
        nameless.addAuthor(" ", "University of Oxford");
        assertRefused("author 3 has no name", nameless);

        Manuscript empty = new Manuscript();
        empty.setTitle("On Small Particles");
        empty.addAuthor("A. N. Fenwick", null);
        assertRefused("a manuscript must have a file", empty);
    }

    /** 4.4 */
    public void testATitleOrAbstractTooLongForARowIsRefused()
            throws Exception {
        StringBuffer m = new StringBuffer();
        for (int i = 0; i < 4001; i++) {
            m.append('m');
        }
        Manuscript wordy = manuscript();
        wordy.setAbstract(m.toString());
        assertRefused("the abstract has 4001 characters; 4000 is the most",
                      wordy);

        Manuscript titled = manuscript();
        titled.setTitle(m.toString().substring(0, 501));
        assertRefused("the title has 501 characters; 500 is the most",
                      titled);
    }

    /** 5.2 */
    public void testAFileMustHaveAPlainNameOfItsOwn() throws Exception {
        Manuscript spaced = manuscript();
        spaced.addFile("my paper.tex", scratch.written("upload3", "abc"));
        assertRefused("\"my paper.tex\" cannot be the name of a file",
                      spaced);

        Manuscript climbing = manuscript();
        climbing.addFile("../../etc/passwd", scratch.written("upload3", "x"));
        assertRefused("\"../../etc/passwd\" cannot be the name of a file",
                      climbing);

        Manuscript twice = manuscript();
        twice.addFile("paper.tex", scratch.written("upload3", "abc"));
        assertRefused("there are two files called paper.tex", twice);
    }

    // Entire or not at all

    /** 4.2, 5.5 */
    public void testAWorkThatCannotBeStoredEntireIsNotStored()
            throws Exception {
        Manuscript broken = manuscript();
        broken.addFile("references.bib", scratch.missing("never-uploaded"));
        try {
            works.submit(broken);
            fail("stored");
        } catch (FileStoreException e) {
        }

        assertEquals("0|0|0|0", rows("op_work") + "|" + rows("op_revision")
                     + "|" + rows("op_file") + "|" + rows("op_work_event"));
        // The number taken is not given again (3.2).
        assertEquals("1999.1/0002", works.submit(manuscript()).getHandle());
    }

    /** 5.5 */
    public void testFilesLeftByAFailureAreClearedBeforeTheNextRevision()
            throws Exception {
        works.submit(manuscript());
        Manuscript broken = new Manuscript();
        broken.setTitle("On Small Particles");
        broken.addAuthor("A. N. Fenwick", null);
        broken.addFile("appendix.tex", scratch.written("upload3", "left"));
        broken.addFile("paper.tex", scratch.missing("never-uploaded"));
        try {
            works.revise("1999.1/0001", broken);
            fail("stored");
        } catch (FileStoreException e) {
        }
        // What the failure left, which no revision owns.
        assertEquals("left", inStore("works/0001/2/appendix.tex"));

        Manuscript mended = new Manuscript();
        mended.setTitle("On Small Particles");
        mended.addAuthor("A. N. Fenwick", null);
        mended.addFile("paper.tex", scratch.written("upload4", "mended"));
        Work work = works.revise("1999.1/0001", mended);

        assertEquals(2, work.getRevisions().size());
        assertEquals("mended", inStore("works/0001/2/paper.tex"));
        assert(!new File(scratch.root(), "works/0001/2/appendix.tex")
                .exists());
        assertEquals("abc", inStore("works/0001/1/figures/one.eps"));
    }

    // Nothing is changed

    /** 6.1, 6.2 */
    public void testTheDatabaseRefusesToChangeWhatIsStored()
            throws Exception {
        works.submit(manuscript());
        String[] tables = {"op_revision", "op_byline", "op_file",
                           "op_work_event"};
        String all = "";
        for (int i = 0; i < tables.length; i++) {
            all += scratch.found("select * from " + tables[i]) + "\n";
        }
        String[] attempts = {
            "update op_revision set title = 'Forged'",
            "update op_byline set name = 'Forged'",
            "update op_file set sha1 = 'forged'",
            "update op_work_event set state = 'forged'",
            "delete from op_revision",
            "delete from op_byline",
            "delete from op_file",
            "delete from op_work_event",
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

        String after = "";
        for (int i = 0; i < tables.length; i++) {
            after += scratch.found("select * from " + tables[i]) + "\n";
        }
        assertEquals(all, after);
        assert(all.indexOf("On Small Particles") >= 0);
    }

    // State and history

    /** 7.1, 7.4 */
    public void testWhatHappensToAWorkIsAddedToItsHistory()
            throws Exception {
        works.submit(manuscript());
        Work work = works.revise("1999.1/0001", manuscript());

        assertEquals(2, work.getHistory().size());
        WorkEvent first = (WorkEvent) work.getHistory().get(0);
        WorkEvent second = (WorkEvent) work.getHistory().get(1);
        assertEquals("submitted", first.getEvent());
        assertEquals("submitted", first.getState());
        assertEquals("revised", second.getEvent());
        assertEquals("submitted", second.getState());
        assert(first.getHappenedAt() != null);
        assert(!second.getHappenedAt().before(first.getHappenedAt()));
        assertEquals("1|submitted|submitted\n1|revised|submitted",
                scratch.found("select work_no, event, state from"
                              + " op_work_event order by sequence"));
    }

    /** 7.2, 7.3 */
    public void testTheCheckFindsNothingWhenStateAndHistoryAgree() {
        works.submit(manuscript());
        works.submit(manuscript());
        works.revise("1999.1/0002", manuscript());

        assertEquals(0, works.disagreements().size());
    }

    /** 7.3 */
    public void testTheCheckFindsAWorkWhoseStateIsNotItsHistorys()
            throws Exception {
        works.submit(manuscript());
        works.submit(manuscript());
        works.submit(manuscript());
        // Someone with psql and good intentions.
        scratch.run("update op_work set state = 'accepted'"
                    + " where work_no = 2");
        scratch.run("insert into op_work (work_no, handle, state)"
                    + " values (9, '1999.1/0009', 'submitted')");

        List found = works.disagreements();

        assertEquals(2, found.size());
        assertEquals("1999.1/0002", found.get(0));
        assertEquals("1999.1/0009", found.get(1));
    }
}
