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
package org.openpress.typeset;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.queue.Consumer;
import com.iterator.queue.Job;

import org.openpress.citation.References;
import org.openpress.files.FileStore;
import org.openpress.work.Revision;
import org.openpress.work.RevisionFile;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The consumer of the queue "typeset": makes a PDF of a revision with
 * pdfLaTeX, keeps it and the log in the file store, and records how it
 * went (note TYPESET-1).
 *
 * <p>The programs are run through a script, typeset-as, given the
 * directory, the seconds allowed, the program and its arguments; in
 * the wiring as installed, through sudo as the user typeset (5.2).
 */
public class Typesetter implements Consumer {

    /**
     * What pdfLaTeX is given before the paper: a graphics rule that
     * reads a figure ending ".eps" or ".ps" from the PDF made of it
     * (4.5).  It is for a paper that loads the graphics package and
     * does nothing to one that does not.
     */
    static final String RULES = "\\makeatletter\\AtBeginDocument{"
            + "\\@ifundefined{DeclareGraphicsRule}{}{"
            + "\\expandafter\\let\\csname Gread@epspdf\\endcsname\\Gread@pdf"
            + "\\@namedef{Ginclude@epspdf}#1{\\Ginclude@pdf{\\Gin@base.pdf}}"
            + "\\DeclareGraphicsRule{.eps}{epspdf}{.pdf}{}"
            + "\\DeclareGraphicsRule{.ps}{epspdf}{.pdf}{}}}\\makeatother";

    /** Runs of pdfLaTeX at most (4.6). */
    private static final int MOST_RUNS = 5;

    /** What typeset-as ends with when it stopped the program (5.3). */
    private static final int STOPPED = 124;

    /** The log's name in the file store (6.1). */
    private static final String LOG = "typeset.log";

    /** The entries the paper cites, beside the proof (CITE-2, 5.3). */
    private static final String REFERENCES = "references.bib";

    /**
     * Where the programs' words are gathered.  TeX may not write a
     * file whose name begins with a dot (5.3), and no file of a
     * revision has such a name.
     */
    private static final String TRANSCRIPT = ".transcript";

    private Typesettings typesettings;
    private Works works;
    private FileStore store;
    private File place;
    private String[] runner;
    private int secondsAllowed;

    /**
     * @param place the directory in which each typesetting is done,
     *        in a directory of its own
     * @param runner the command that runs typeset-as, which is given
     *        after it the directory, the seconds, the program and its
     *        arguments
     * @param secondsAllowed the time each program may take
     */
    public Typesetter(Typesettings typesettings, Works works,
                      FileStore store, File place, String[] runner,
                      int secondsAllowed) {
        this.typesettings = typesettings;
        this.works = works;
        this.store = store;
        this.place = place;
        this.runner = runner;
        this.secondsAllowed = secondsAllowed;
    }

    /**
     * Typesets the revision the job names.  A typesetting that fails
     * is recorded as such and the job is done; only what is wrong
     * with the job or with Open Press is thrown (4.9).
     */
    public void consume(Job job) throws Exception {
        Map body = ObjectLiteral.read(job.getBody() == null ? ""
                                                            : job.getBody());
        Object handle = body.get("work");
        Object revisionNo = body.get("revision");
        if (!(handle instanceof String) || !(revisionNo instanceof Number)) {
            throw new IllegalArgumentException("a job of the queue typeset"
                    + " names a work and a revision: " + job.getBody());
        }
        Work work = works.find((String) handle);
        Revision revision = Typesettings.revisionOf(work,
                ((Number) revisionNo).intValue());
        if (revision == null) {
            throw new IllegalArgumentException("there is no revision "
                    + revisionNo + " of " + handle);
        }

        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(revision.getRevisionNo());
        String kept = "typeset/" + typesetting.getTypesettingNo() + "/";
        File directory = new File(place,
                String.valueOf(typesetting.getTypesettingNo()));
        if (!directory.mkdir()) {
            throw new IOException("could not make " + directory);
        }
        try {
            File transcript = new File(directory, TRANSCRIPT);
            String reason = typeset(revision, directory, transcript,
                                    typesetting);
            appendLogs(directory, transcript);
            File references = reason == null
                    ? references(directory, typesetting.getProof(),
                                 transcript)
                    : null;
            store.store(kept + LOG, transcript);
            if (references != null) {
                store.store(kept + REFERENCES, references);
            }
            if (reason == null) {
                store.store(kept + typesetting.getProof(),
                            new File(directory, typesetting.getProof()));
                typesetting.setOutcome(Typesetting.TYPESET);
            } else {
                typesetting.setOutcome(Typesetting.FAILED);
                typesetting.setReason(reason);
                typesetting.setProof(null);
                typesetting.setPages(null);
            }
            typesettings.record(typesetting);
        } finally {
            remove(directory);
        }
    }

    /**
     * Does the typesetting in the directory.
     *
     * @return why it failed, or null if it did not; the proof's name
     *         and pages are then set
     */
    private String typeset(Revision revision, File directory,
                           File transcript, Typesetting typesetting)
            throws IOException, InterruptedException {
        List papers = new ArrayList();
        List figures = new ArrayList();
        List files = revision.getFiles();
        for (int i = 0; i < files.size(); i++) {
            RevisionFile file = (RevisionFile) files.get(i);
            copy(store.file(file.getPath()),
                 new File(directory, file.getName()));
            if (file.getName().endsWith(".tex")) {
                papers.add(file.getName());
            } else if (file.getName().endsWith(".eps")
                       || file.getName().endsWith(".ps")) {
                figures.add(file.getName());
            }
        }
        new FileOutputStream(transcript.getPath()).close();

        // 4.2
        if (papers.isEmpty()) {
            return "There is no LaTeX source: no file whose name ends"
                    + " in .tex.";
        }
        if (papers.size() > 1) {
            return "There is more than one LaTeX source (" + listed(papers)
                    + "), and there must be one.";
        }
        String paper = (String) papers.get(0);
        List names = new ArrayList(figures);
        names.add(0, paper);
        for (int i = 0; i < names.size(); i++) {
            String name = (String) names.get(i);
            if (name.startsWith("-")) {
                return "The file " + name + " cannot be typeset: its name"
                        + " begins with a hyphen.";
            }
        }
        List made = new ArrayList();
        for (int i = 0; i < figures.size(); i++) {
            String pdf = base((String) figures.get(i)) + ".pdf";
            if (made.contains(pdf)) {
                return "Two figures would both be made " + pdf
                        + "; please give one another name.";
            }
            made.add(pdf);
        }

        // 4.3
        for (int i = 0; i < figures.size(); i++) {
            String figure = (String) figures.get(i);
            long from = transcript.length();
            int status = run(directory, transcript,
                             new String[] { "epstopdf", figure });
            if (status == STOPPED) {
                return stopped("epstopdf");
            }
            String error = line(read(transcript).substring((int) from),
                                "Error");
            if (error != null) {
                return "Ghostscript could not draw the figure " + figure
                        + ": " + error;
            }
            if (status != 0) {
                return "The figure " + figure + " could not be made a PDF.";
            }
        }

        // 4.4 to 4.6
        String base = base(paper);
        File log = new File(directory, base + ".log");
        String failed = pdflatex(directory, transcript, base, log);
        if (failed != null) {
            return failed;
        }
        int runs = 1;
        File aux = new File(directory, base + ".aux");
        if (aux.isFile() && read(aux).indexOf("\\bibdata") >= 0) {
            int status = run(directory, transcript,
                             new String[] { "bibtex", base });
            if (status == STOPPED) {
                return stopped("bibtex");
            }
            // 1 is a warning; 2 and more an error.
            if (status >= 2) {
                return "BibTeX stopped at an error; the log says what it"
                        + " was.";
            }
            failed = pdflatex(directory, transcript, base, log);
            if (failed != null) {
                return failed;
            }
            runs++;
        }
        while (runs < MOST_RUNS && read(log).indexOf("Rerun") >= 0) {
            failed = pdflatex(directory, transcript, base, log);
            if (failed != null) {
                return failed;
            }
            runs++;
        }

        // 4.7
        File pdf = new File(directory, base + ".pdf");
        if (!pdf.isFile()) {
            return "TeX made no PDF.";
        }
        // kn: for whoever next asks why we do not go by dvips and
        // Ghostscript like everybody else: GNU gs 5.10 makes every
        // Type 1 font a Type 3 font, and the page reads like a fax.
        // pdfTeX keeps the outlines.  EC fonts are METAFONT only and
        // fail here, rightly.
        if (read(pdf).indexOf("/Type3") >= 0) {
            return "TeX could embed a font only as a bitmap, which reads"
                    + " badly on the screen; the fonts must be Type 1"
                    + " outlines.  Fonts in the T1 encoding (package"
                    + " fontenc) have none here.";
        }
        typesetting.setProof(pdf.getName());
        typesetting.setPages(pages(read(log)));
        return null;
    }

    /**
     * Runs pdfLaTeX once.
     *
     * @return why it failed, or null if it did not
     */
    private String pdflatex(File directory, File transcript, String base,
                            File log)
            throws IOException, InterruptedException {
        int status = run(directory, transcript, new String[] {
            "pdflatex", "-interaction=batchmode", RULES + "\\input " + base
        });
        if (status == STOPPED) {
            return stopped("pdflatex");
        }
        if (!log.isFile()) {
            // TeX always leaves a log once it runs: this is ours.
            throw new IOException("pdflatex left no log; is it there to"
                                  + " be run?  " + read(transcript));
        }
        if (status != 0) {
            String text = read(log);
            String error = line(text, "!");
            if (error == null) {
                return "TeX ended with an error; the log says what it was.";
            }
            String where = line(text, "l.");
            return "TeX stopped at an error: " + error
                    + (where == null ? "" : " (" + where + ")");
        }
        return null;
    }

    private String stopped(String program) {
        return program + " was stopped after " + secondsAllowed
                + " seconds.";
    }

    /** Runs one program through typeset-as; its words go to the transcript. */
    private int run(File directory, File transcript, String[] program)
            throws IOException, InterruptedException {
        Writer note = new FileWriter(transcript.getPath(), true);
        note.write("$");
        for (int i = 0; i < program.length; i++) {
            note.write(" " + (program[i].startsWith(RULES)
                    ? "[the graphics rules]" + program[i].substring(RULES.length())
                    : program[i]));
        }
        note.write("\n");
        note.close();

        String[] command = new String[5 + runner.length + 2 + program.length];
        int n = 0;
        command[n++] = "/bin/sh";
        command[n++] = "-c";
        command[n++] = "t=$1; shift; exec \"$@\" >>\"$t\" 2>&1 </dev/null";
        command[n++] = "sh";
        command[n++] = transcript.getPath();
        for (int i = 0; i < runner.length; i++) {
            command[n++] = runner[i];
        }
        command[n++] = directory.getPath();
        command[n++] = String.valueOf(secondsAllowed);
        for (int i = 0; i < program.length; i++) {
            command[n++] = program[i];
        }
        Process process = Runtime.getRuntime().exec(command);
        process.getOutputStream().close();
        try {
            return process.waitFor();
        } finally {
            process.getInputStream().close();
            process.getErrorStream().close();
        }
    }

    /** Adds to the transcript the log of pdfLaTeX's last run (6.1). */
    private static void appendLogs(File directory, File transcript)
            throws IOException {
        String[] names = directory.list();
        for (int i = 0; i < names.length; i++) {
            if (names[i].endsWith(".log")) {
                Writer out = new FileWriter(transcript.getPath(), true);
                out.write("\n---- " + names[i] + ", of pdfLaTeX's last run"
                          + " ----\n");
                out.write(read(new File(directory, names[i])));
                out.close();
            }
        }
    }

    /**
     * Writes the entries the paper cites to a file (CITE-2, 5): the
     * keys and the BibTeX files are those of the ".aux" file LaTeX
     * wrote.  Whatever is wrong with them, the typesetting stands;
     * it is said at the end of the log (5.4).
     *
     * @return the file, or null if the paper has no references
     */
    private static File references(File directory, String proof,
                                   File transcript) {
        StringBuffer said = new StringBuffer();
        File references = null;
        try {
            File aux = new File(directory, base(proof) + ".aux");
            String written = aux.isFile() ? read(aux) : "";
            List names = References.bibdata(written);
            List texts = new ArrayList();
            for (int i = 0; i < names.size(); i++) {
                // A file of the paper's own, and no other.
                String name = names.get(i) + ".bib";
                File file = new File(directory, name);
                texts.add(FileStore.isName(name) && file.isFile()
                          ? read(file) : "");
            }
            List faults = References.faults(names, texts);
            for (int i = 0; i < faults.size(); i++) {
                said.append(faults.get(i)).append('\n');
            }
            String cited = References.cited(written, texts);
            if (cited.length() > 0) {
                references = new File(directory, REFERENCES);
                OutputStream out = new FileOutputStream(references);
                try {
                    out.write(cited.getBytes("8859_1"));
                } finally {
                    out.close();
                }
            }
        } catch (IOException e) {
            references = null;
            said.append("The references could not be kept: ").append(e)
                .append('\n');
        }
        if (said.length() > 0) {
            try {
                Writer out = new FileWriter(transcript.getPath(), true);
                out.write("\n---- Open Press, reading the references of"
                          + " the paper ----\n" + said);
                out.close();
            } catch (IOException e) {
                // The log is the worse for it and nothing else.
            }
        }
        return references;
    }

    /** "3 pages" from "Output written on manias.pdf (3 pages, ...)". */
    private static Integer pages(String log) {
        int at = log.lastIndexOf("Output written on ");
        int open = at < 0 ? -1 : log.indexOf('(', at);
        if (open < 0) {
            return null;
        }
        StringTokenizer words = new StringTokenizer(log.substring(open + 1),
                                                    " ");
        try {
            return new Integer(words.nextToken());
        } catch (Exception e) {
            return null;
        }
    }

    /** The first line of the text that begins so, or null. */
    private static String line(String text, String beginning) {
        StringTokenizer lines = new StringTokenizer(text, "\r\n");
        while (lines.hasMoreTokens()) {
            String line = lines.nextToken();
            if (line.startsWith(beginning)) {
                return line.trim();
            }
        }
        return null;
    }

    private static String base(String name) {
        return name.substring(0, name.lastIndexOf('.'));
    }

    private static String listed(List names) {
        StringBuffer listed = new StringBuffer();
        for (int i = 0; i < names.size(); i++) {
            listed.append(i == 0 ? "" : ", ").append(names.get(i));
        }
        return listed.toString();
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

    private static void copy(File from, File to) throws IOException {
        InputStream in = new FileInputStream(from);
        try {
            OutputStream out = new FileOutputStream(to);
            try {
                byte[] some = new byte[8192];
                for (int n = in.read(some); n >= 0; n = in.read(some)) {
                    out.write(some, 0, n);
                }
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }
}
