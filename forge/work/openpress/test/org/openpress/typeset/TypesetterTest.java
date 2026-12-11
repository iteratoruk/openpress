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
package org.openpress.typeset;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.queue.Job;

import org.openpress.files.FileStore;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * Typesetting with the system's own TeX and Ghostscript, against the
 * scratch database (note doc/typesetting.txt, TYPESET-1).  The
 * programs are run through the module's etc/typeset-as as whoever
 * runs the tests, not through sudo.
 */
public class TypesetterTest extends TestCase {

    private static final String MODULE =
            System.getProperty("module.directory");

    /** Miles's paper, as he sent it (SUBMIT-1). */
    private static final String STUBBS =
            MODULE + "/test/org/openpress/web/stubbs/";

    private Scratch scratch;
    private FileStore store;
    private Works works;
    private Typesettings typesettings;
    private File place;

    public TypesetterTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            store = new FileStore(scratch.root());
            works = new Works(scratch.database(), store, "1999.1");
            typesettings = new Typesettings(scratch.database(), works);
            place = new File(scratch.root().getPath() + "-typesetting");
            place.mkdir();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            scratch.close();
            File[] left = place.listFiles();
            for (int i = 0; left != null && i < left.length; i++) {
                left[i].delete();
            }
            place.delete();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Typesetter typesetter(int seconds) {
        return new Typesetter(typesettings, works, store, place,
                new String[] { "/bin/sh", MODULE + "/etc/typeset-as" },
                seconds);
    }

    private Job job(Work work, int revision) {
        Map body = new HashMap();
        body.put("work", work.getHandle());
        body.put("revision", new Integer(revision));
        Job job = new Job();
        job.setQueue("typeset");
        job.writeBody(body);
        return job;
    }

    /** A work of these files: names and texts, in turn. */
    private Work work(String[] files) {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle("A Paper");
        manuscript.addAuthor("Eileen Power", null);
        for (int i = 0; i < files.length; i += 2) {
            manuscript.addFile(files[i], scratch.written(files[i], files[i + 1]));
        }
        return works.submit(manuscript);
    }

    private Work miles() throws IOException {
        Manuscript manuscript = new Manuscript();
        manuscript.setTitle("The Speculative Public");
        manuscript.addAuthor("Miles McCarthy", null);
        String[] names = { "manias.tex", "manias.bib", "mania.eps" };
        for (int i = 0; i < names.length; i++) {
            manuscript.addFile(names[i], new File(STUBBS + names[i]));
        }
        return works.submit(manuscript);
    }

    private Typesetting typeset(Work work) throws Exception {
        typesetter(60).consume(job(work, 1));
        return typesettings.latest(work.getWorkNo(), 1);
    }

    private static String read(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        try {
            byte[] some = new byte[8192];
            for (int n = in.read(some); n >= 0; n = in.read(some)) {
                all.write(some, 0, n);
            }
        } finally {
            in.close();
        }
        return new String(all.toByteArray(), "8859_1");
    }

    private String log(Typesetting typesetting) throws IOException {
        return read(store.file("typeset/" + typesetting.getTypesettingNo()
                               + "/typeset.log"));
    }

    private void assertFailed(Typesetting typesetting, String why)
            throws IOException {
        assertEquals(Typesetting.FAILED, typesetting.getOutcome());
        assert(typesetting.getReason(),
               typesetting.getReason().indexOf(why) >= 0);
        assert(typesetting.getProof() == null);
        assert(typesetting.getPages() == null);
        String[] made = store.file("typeset/" + typesetting.getTypesettingNo())
                .list();
        assertEquals(1, made.length);
        assertEquals("typeset.log", made[0]);
    }

    private static final String PLAIN = "\\documentclass{article}\n"
            + "\\begin{document}\nSome words.\n\\end{document}\n";

    /** CITE-2, 5.4: a fault BibTeX only warns of. */
    public void testWhatCannotBeReadOfTheReferencesIsSaidInTheLog()
            throws Exception {
        Typesetting typesetting = typeset(work(new String[] {
            "cites.tex", "\\documentclass{article}\n\\begin{document}\n"
                + "See \\cite{brand1900}.\n\\bibliographystyle{plain}\n"
                + "\\bibliography{cites}\n\\end{document}\n",
            "cites.bib", "@article{brand1900, author = {A. Brand},\n"
                + "  title = {T}, journal = nosuch, year = 1900}\n" }));
        assertEquals(typesetting.getReason(), Typesetting.TYPESET,
                     typesetting.getOutcome());
        String log = log(typesetting);
        assert(log, log.indexOf("---- Open Press, reading the references"
                                + " of the paper ----\ncites.bib, line 2: ")
                    >= 0);
        // What could be read is kept all the same.
        assert(store.file("typeset/" + typesetting.getTypesettingNo()
                          + "/references.bib").isFile());
    }

    /** 4.3 to 4.7, 6.1, 6.2: the paper Miles sent. */
    public void testMilesPaperIsTypeset() throws Exception {
        Typesetting typesetting = typeset(miles());
        assertEquals(typesetting.getReason(), Typesetting.TYPESET,
                     typesetting.getOutcome());
        assertEquals("manias.pdf", typesetting.getProof());
        assertEquals(new Integer(3), typesetting.getPages());
        String pdf = read(store.file("typeset/"
                + typesetting.getTypesettingNo() + "/manias.pdf"));
        assert(pdf.startsWith("%PDF-"));
        assert("no outline", pdf.indexOf("/FontFile") > 0);
        assert("a bitmap font", pdf.indexOf("/Type3") < 0);
        // The figure is drawn from its PDF (4.5).
        assert("no figure", pdf.indexOf("/XObject") > 0);
        String log = log(typesetting);
        assert("no BibTeX", log.indexOf("Database file #1: manias.bib") >= 0);
        assert("not 3 pages",
               log.indexOf("Output written on manias.pdf (3 pages") >= 0);
        // BibTeX and enough runs: every citation found (4.6).
        assert("a citation undefined",
               log.indexOf("LaTeX Warning: Citation") < 0);
        assert("references undefined",
               log.indexOf("There were undefined references") < 0);
        // The entries it cites are kept beside the proof (CITE-2, 5).
        java.io.File kept = store.file("typeset/"
                + typesetting.getTypesettingNo() + "/references.bib");
        assert("no references", kept.isFile());
        java.util.List cited = org.openpress.citation.BibtexFile.read(
                read(kept)).getEntries();
        StringBuffer keys = new StringBuffer();
        for (int i = 0; i < cited.size(); i++) {
            keys.append(((org.openpress.citation.BibtexEntry) cited.get(i))
                        .getKey()).append(' ');
        }
        assertEquals("francis1851 mackay1841 lewin1936 reed1975"
                     + " kindleberger1978 ", keys.toString());
    }

    /** 4.1, 5.4 */
    public void testNothingIsLeftWhereItWasDone() throws Exception {
        typeset(miles());
        assertEquals(0, place.list().length);
    }

    /** 4.5: the rule does not trouble a paper without graphics. */
    public void testAPaperWithoutFigures() throws Exception {
        Typesetting typesetting = typeset(work(new String[] {
            "plain.tex", PLAIN }));
        assertEquals(typesetting.getReason(), Typesetting.TYPESET,
                     typesetting.getOutcome());
        assertEquals("plain.pdf", typesetting.getProof());
        assertEquals(new Integer(1), typesetting.getPages());
        // It cites nothing, and has no file of references (CITE-2, 5.3).
        assert(!store.file("typeset/" + typesetting.getTypesettingNo()
                           + "/references.bib").exists());
    }

    /** 4.8, 4.9: an error of TeX is an answer, not a fault. */
    public void testAnErrorOfTeXFailsTheTypesetting() throws Exception {
        Typesetting typesetting = typeset(work(new String[] {
            "wrong.tex", "\\documentclass{article}\n\\begin{document}\n"
                + "Some \\nosuchthing words.\n\\end{document}\n" }));
        assertFailed(typesetting, "! Undefined control sequence.");
        assert(log(typesetting).indexOf("\\nosuchthing") >= 0);
    }

    /** 4.2 */
    public void testThereMustBeOnePaper() throws Exception {
        assertFailed(typeset(work(new String[] {
            "manias.bib", "@book{x, title = {X}}\n" })), "no LaTeX");
        assertFailed(typeset(work(new String[] {
            "one.tex", PLAIN, "two.tex", PLAIN })), "more than one");
    }

    /** 4.2 */
    public void testFiguresMustNotShareAName() throws Exception {
        String figure = "%!PS-Adobe-2.0 EPSF-2.0\n%%BoundingBox: 0 0 10 10\n"
                + "0 0 moveto 10 10 lineto stroke showpage\n";
        assertFailed(typeset(work(new String[] {
            "plain.tex", PLAIN, "mania.eps", figure, "mania.ps", figure })),
            "mania.pdf");
    }

    /** 4.2: a name that a program would take for an option. */
    public void testANameMustNotBeginWithAHyphen() throws Exception {
        assertFailed(typeset(work(new String[] { "-plain.tex", PLAIN })),
                     "-plain.tex");
    }

    /** 4.3 */
    public void testAFigureGhostscriptCannotDraw() throws Exception {
        assertFailed(typeset(work(new String[] {
            "plain.tex", PLAIN,
            "broken.eps", "%!PS-Adobe-2.0 EPSF-2.0\n"
                + "%%BoundingBox: 0 0 10 10\nnosuchoperator\nshowpage\n" })),
            "broken.eps");
    }

    /** 4.7: the EC fonts of 1999 are METAFONT's only. */
    public void testABitmapFontFailsTheTypesetting() throws Exception {
        assertFailed(typeset(work(new String[] {
            "t1.tex", "\\documentclass{article}\n"
                + "\\usepackage[T1]{fontenc}\n\\begin{document}\n"
                + "Some words.\n\\end{document}\n" })), "bitmap");
    }

    /** 5.3 */
    public void testAFileElsewhereCannotBeRead() throws Exception {
        assertFailed(typeset(work(new String[] {
            "peek.tex", "\\documentclass{article}\n\\begin{document}\n"
                + "\\input{/etc/hostname}\n\\end{document}\n" })),
            "/etc/hostname");
    }

    /** 5.3 */
    public void testAProgramIsStoppedAtItsLimit() throws Exception {
        Work work = work(new String[] {
            "loop.tex", "\\def\\a{\\a}\\a\n" });
        long began = System.currentTimeMillis();
        typesetter(3).consume(job(work, 1));
        long took = System.currentTimeMillis() - began;
        assert("took " + took + " ms", took < 20000);
        assertFailed(typesettings.latest(work.getWorkNo(), 1),
                     "stopped after 3 seconds");
    }

    /** 3.3 */
    public void testEachTimeIsATypesettingOfItsOwn() throws Exception {
        Work work = work(new String[] { "plain.tex", PLAIN });
        Typesetting first = typeset(work);
        Typesetting second = typeset(work);
        assert(second.getTypesettingNo() > first.getTypesettingNo());
        assert(store.file("typeset/" + first.getTypesettingNo()
                          + "/plain.pdf").isFile());
    }

    /** 4.9: a job that names nothing there is a fault. */
    public void testAJobForNoSuchRevisionFails() throws Exception {
        Work work = work(new String[] { "plain.tex", PLAIN });
        Job[] wrong = { job(work, 2), new Job() };
        wrong[1].setQueue("typeset");
        wrong[1].setContentType(Job.OBJECT_LITERAL);
        wrong[1].setBody("{ revision: 1 }");
        for (int i = 0; i < wrong.length; i++) {
            try {
                typesetter(60).consume(wrong[i]);
                fail("did " + wrong[i].getBody());
            } catch (Exception e) {
            }
        }
        assert(typesettings.latest(work.getWorkNo(), 1) == null);
    }
}
