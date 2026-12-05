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

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import com.iterator.template.Templates;
import com.iterator.web.Action;
import com.iterator.web.Form;
import com.iterator.web.Request;
import com.iterator.web.Response;
import com.iterator.web.Upload;

import org.openpress.account.Account;
import org.openpress.account.Accounts;
import org.openpress.files.FileStore;
import org.openpress.journal.Journals;
import org.openpress.journal.Submissions;
import org.openpress.work.Manuscript;
import org.openpress.work.Work;

/**
 * The page at which a signed-in author submits a paper to a journal
 * (note SUBMIT-1, 4).
 */
public class Submit implements Action {

    private static final String[] FIELDS = {
        "journal", "title", "abstract", "byline",
        "paper", "bibliography", "figure1", "figure2", "figure3"
    };

    private static final String[] FIGURES = { "figure1", "figure2",
                                              "figure3" };

    private static final int LONGEST_TITLE = 500;
    private static final int LONGEST_ABSTRACT = 4000;

    private Submissions submissions;
    private Journals journals;
    private Accounts accounts;
    private Templates templates;

    public Submit(Submissions submissions, Journals journals,
                  Accounts accounts, Templates templates) {
        this.submissions = submissions;
        this.journals = journals;
        this.accounts = accounts;
        this.templates = templates;
    }

    public Response answer(Request request) throws Exception {
        Account account = SignedIn.account(request, accounts);
        if (account == null) {
            return SignedIn.signInFirst(request, "/submit");
        }
        Form form = new Form(request, FIELDS);
        boolean posted = "POST".equals(request.getMethod());
        if (posted) {
            Manuscript manuscript = new Manuscript();
            texts(form, manuscript);
            files(request, form, manuscript);
            if (form.isAcceptable()) {
                Work work = submissions.submit(account,
                        form.getText("journal"), manuscript);
                form.accepted();
                return Response.redirect("/works/" + work.getHandle());
            }
        }
        String byline = form.getText("byline");
        if (byline == null) {
            byline = accounts.person(account).getName() + "\n";
        }
        Map values = new HashMap();
        values.put("form", form);
        values.put("journals", journals.all());
        values.put("byline", byline);
        // A browser cannot be made to choose a file again (4.5).
        values.put("posted", posted ? Boolean.TRUE : null);
        return Response.html(templates.render("work/submit.html", values));
    }

    /** The journal, title, abstract and byline (4.2). */
    private void texts(Form form, Manuscript manuscript) {
        String code = form.getText("journal");
        if (code == null || journals.named(code) == null) {
            form.refuse("journal", "Please choose one of the journals.");
        }
        String title = trimmed(form.getText("title"));
        if (title == null) {
            form.refuse("title", "Please give the title of the paper.");
        } else if (title.length() > LONGEST_TITLE) {
            form.refuse("title", "That is too long for us: a title may"
                        + " have at most " + LONGEST_TITLE + " characters.");
        }
        manuscript.setTitle(title);
        String abstractText = trimmed(form.getText("abstract"));
        if (abstractText != null && abstractText.length() > LONGEST_ABSTRACT) {
            form.refuse("abstract", "That is too long for us: an abstract"
                        + " may have at most " + LONGEST_ABSTRACT
                        + " characters.");
        }
        manuscript.setAbstract(abstractText);
        List names = lines(form.getText("byline"));
        if (names.isEmpty()) {
            form.refuse("byline", "Please give the name of at least one"
                        + " author, as the paper gives it.");
        }
        for (int i = 0; i < names.size(); i++) {
            manuscript.addAuthor((String) names.get(i), null);
        }
    }

    /** The paper, its bibliography and its figures (4.3, 4.4). */
    private void files(Request request, Form form, Manuscript manuscript)
            throws IOException {
        List names = new ArrayList();
        Upload paper = request.getUpload("paper");
        if (paper == null) {
            form.refuse("paper", "Please choose the LaTeX source of the"
                        + " paper.");
        } else if (!paper.getFileName().endsWith(".tex")) {
            form.refuse("paper", "The LaTeX source must be a file whose"
                        + " name ends in .tex; this is "
                        + paper.getFileName() + ".");
        } else if (named(form, paper, names)) {
            if (paper.getLength() == 0) {
                form.refuse("paper", "The file " + paper.getFileName()
                            + " is empty.");
            } else if (!isLaTeX(paper)) {
                form.refuse("paper", "The file " + paper.getFileName()
                            + " does not look like LaTeX: it has no"
                            + " \\documentclass or \\documentstyle.  Was it"
                            + " saved by a word processor?");
            } else {
                manuscript.addFile(paper.getFileName(), paper.getFile());
            }
        }
        Upload bibliography = request.getUpload("bibliography");
        if (bibliography != null) {
            if (!bibliography.getFileName().endsWith(".bib")) {
                form.refuse("bibliography", "A bibliography is a BibTeX"
                            + " file, whose name must end in .bib; this is "
                            + bibliography.getFileName() + ".");
            } else if (named(form, bibliography, names)) {
                manuscript.addFile(bibliography.getFileName(),
                                   bibliography.getFile());
            }
        }
        for (int i = 0; i < FIGURES.length; i++) {
            Upload figure = request.getUpload(FIGURES[i]);
            if (figure == null) {
                continue;
            }
            String name = figure.getFileName();
            if (!name.endsWith(".eps") && !name.endsWith(".ps")) {
                form.refuse(FIGURES[i], "A figure is a PostScript file,"
                            + " whose name must end in .eps or .ps; this"
                            + " is " + name + ".");
            } else if (named(form, figure, names)) {
                manuscript.addFile(name, figure.getFile());
            }
        }
    }

    /**
     * Whether the file's name is one we can keep, and not one of the
     * others' (4.3); refuses it if not.
     */
    private static boolean named(Form form, Upload upload, List names) {
        String name = upload.getFileName();
        if (!FileStore.isName(name)) {
            form.refuse(upload.getField(), "We cannot keep a file called "
                        + name + ": a name may have only letters, digits,"
                        + " full stops, hyphens and underlines, and may not"
                        + " begin with a full stop.  Please give it another"
                        + " name, and change the LaTeX to match.");
            return false;
        }
        if (names.contains(name)) {
            form.refuse(upload.getField(), "Two of the files are called "
                        + name + ".  Each must have a name of its own.");
            return false;
        }
        names.add(name);
        return true;
    }

    /** Whether the file says it is LaTeX2e or LaTeX 2.09 (4.4). */
    private static boolean isLaTeX(Upload upload) throws IOException {
        InputStream in = new FileInputStream(upload.getFile());
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        try {
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                all.write(buffer, 0, n);
            }
        } finally {
            in.close();
        }
        String text = new String(all.toByteArray(), "8859_1");
        return text.indexOf("\\documentclass") >= 0
                || text.indexOf("\\documentstyle") >= 0;
    }

    /** The lines that are not blank, each trimmed. */
    private static List lines(String text) {
        List lines = new ArrayList();
        if (text == null) {
            return lines;
        }
        StringTokenizer each = new StringTokenizer(text, "\r\n");
        while (each.hasMoreTokens()) {
            String line = each.nextToken().trim();
            if (line.length() > 0) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static String trimmed(String text) {
        if (text == null || text.trim().length() == 0) {
            return null;
        }
        return text.trim();
    }
}
