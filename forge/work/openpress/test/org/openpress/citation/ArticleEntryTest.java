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
package org.openpress.citation;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.openpress.journal.Article;

/**
 * The entry by which an article is cited (note doc/citation.txt,
 * CITE-1, 3).  The last test hands an entry to the BibTeX of the
 * machine.
 */
public class ArticleEntryTest extends TestCase {

    public ArticleEntryTest(String name) {
        super(name);
    }

    /** No. 1 of volume 1 (2000) of The Stubbs Review, by one author. */
    private static Article first() {
        Article article = new Article();
        article.setHandle("1999.1/0001");
        article.setJournalTitle("The Stubbs Review");
        article.setVolume(1);
        article.setIssue(1);
        article.setYear(2000);
        article.setArticle(1);
        article.setTitle("The Speculative Public: Who Bought Railway Shares"
                         + " in 1845?");
        article.getNames().add("Miles McCarthy");
        return article;
    }

    /** No. 12 of volume 3 (2002), by names that need care. */
    private static Article awkward() {
        Article article = first();
        article.setHandle("1999.1/0004");
        article.setVolume(3);
        article.setIssue(2);
        article.setYear(2002);
        article.setArticle(12);
        article.setTitle("Profit & Loss {1845}: 50% of \u00a3100 ~ caf\u00e9");
        List names = new ArrayList();
        names.add("Robert Kellaway, Oxford");
        names.add("Jos\u00e9 Smith and Sons");
        names.add("M. C. Reed");
        article.setNames(names);
        return article;
    }

    /** 3.1, 3.2, 3.4, 3.7 */
    public void testTheEntryOfAnArticle() {
        assertEquals(
            "@article{1999.1/0001,\n"
            + "  author  = {Miles McCarthy},\n"
            + "  title   = {{The Speculative Public: Who Bought Railway"
            + " Shares in 1845?}},\n"
            + "  journal = {The Stubbs Review},\n"
            + "  volume  = {1},\n"
            + "  number  = {1},\n"
            + "  year    = {2000},\n"
            + "  note    = {Handle 1999.1/0001},\n"
            + "  handle  = {1999.1/0001}\n"
            + "}\n",
            ArticleEntry.of(first()));
    }

    /** 3.2: the number is the article's in its volume, not the issue's. */
    public void testVolumeNumberAndYear() {
        String entry = ArticleEntry.of(awkward());
        assertHas(entry, "  volume  = {3},\n");
        assertHas(entry, "  number  = {12},\n");
        assertHas(entry, "  year    = {2002},\n");
    }

    /** 3.2 */
    public void testSeveralAuthorsArePartedByAnd() {
        Article article = first();
        article.getNames().add("Hannah Whitcombe");
        article.getNames().add("M. C. Reed");
        assertHas(ArticleEntry.of(article),
                  "  author  = {Miles McCarthy and Hannah Whitcombe and"
                  + " M. C. Reed},\n");
    }

    /** 3.3, 4 */
    public void testANameWithACommaOrAnAndIsOneNameWhole() {
        assertHas(ArticleEntry.of(awkward()),
                  "  author  = {{Robert Kellaway, Oxford} and"
                  + " {Jos{\\'e} Smith and Sons} and M. C. Reed},\n");
        Article article = first();
        article.getNames().add("Anderson AND Sandford");
        article.getNames().add("Andrew Brand");
        assertHas(ArticleEntry.of(article),
                  "  author  = {Miles McCarthy and {Anderson AND Sandford}"
                  + " and Andrew Brand},\n");
    }

    /** 4 */
    public void testTheTitleIsWrittenAsTex() {
        assertHas(ArticleEntry.of(awkward()),
                  "  title   = {{Profit \\& Loss \\textbraceleft{}1845"
                  + "\\textbraceright{}: 50\\% of \\pounds{}100 \\~{}"
                  + " caf{\\'e}}},\n");
    }

    /** 3.5 */
    public void testARetractedArticleSaysSoInItsNote() {
        Article article = first();
        article.setRetracted(true);
        assertHas(ArticleEntry.of(article),
                  "  note    = {Retracted.  Handle 1999.1/0001},\n");
        // And one whose text is withheld has its entry as before (3.6).
        article = first();
        article.setWithheld(true);
        assertEquals(ArticleEntry.of(first()), ArticleEntry.of(article));
    }

    /**
     * 3, 4: BibTeX, with its standard style, makes of the entry the
     * reference the page of the article gives, and has nothing to
     * say against it.
     */
    public void testBibtexMakesTheReferenceOfIt() throws Exception {
        Article article = awkward();
        article.setRetracted(true);
        File directory = new File(System.getProperty("java.io.tmpdir"),
                                  "entry" + System.currentTimeMillis());
        assert(directory.mkdir());
        try {
            write(new File(directory, "article.bib"),
                  ArticleEntry.of(article));
            write(new File(directory, "paper.aux"),
                  "\\relax\n\\citation{1999.1/0004}\n\\bibstyle{plain}\n"
                  + "\\bibdata{article}\n");
            Process bibtex = Runtime.getRuntime().exec(new String[] {
                    "/bin/sh", "-c",
                    "cd " + directory.getPath() + " && bibtex paper 2>&1" });
            bibtex.getOutputStream().close();
            String said = read(new InputStreamReader(
                    bibtex.getInputStream()));
            assertEquals(said, 0, bibtex.waitFor());
            assert(said, said.indexOf("Warning") < 0);
            assert(said, said.indexOf("rror") < 0);
            String made = read(new FileReader(new File(directory,
                                                       "paper.bbl")));
            assertHas(made, "\\bibitem{1999.1/0004}");
            assertHas(made, "{Robert Kellaway, Oxford}, {Jos{\\'e} Smith and"
                            + " Sons}, and M.~C. Reed.");
            assertHas(made, "{Profit \\& Loss \\textbraceleft{}1845"
                            + "\\textbraceright{}: 50\\% of \\pounds{}100"
                            + " \\~{} caf{\\'e}}.");
            assertHas(made, "{\\em The Stubbs Review}, 3(12), 2002.");
            assertHas(made, "Retracted. Handle 1999.1/0004.");
        } finally {
            String[] left = directory.list();
            for (int i = 0; left != null && i < left.length; i++) {
                new File(directory, left[i]).delete();
            }
            directory.delete();
        }
    }

    private static void write(File file, String text) throws Exception {
        FileWriter to = new FileWriter(file);
        to.write(text);
        to.close();
    }

    /** What a reader gives, every run of white space one space. */
    private static String read(Reader given) throws Exception {
        BufferedReader from = new BufferedReader(given);
        StringBuffer text = new StringBuffer();
        boolean space = false;
        for (int c = from.read(); c >= 0; c = from.read()) {
            if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                space = true;
            } else {
                if (space && text.length() > 0) {
                    text.append(' ');
                }
                space = false;
                text.append((char) c);
            }
        }
        from.close();
        return text.toString();
    }

    private void assertHas(String text, String part) {
        assert("no \"" + part + "\" in:\n" + text, text.indexOf(part) >= 0);
    }
}
