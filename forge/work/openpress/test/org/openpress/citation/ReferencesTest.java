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

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

/**
 * The references of a paper (note doc/citation-2.txt, CITE-2, 5 and
 * 6).
 */
public class ReferencesTest extends TestCase {

    private static final String FRANCIS =
        "@book{francis1851,\n"
        + "  author    = {John Francis},\n"
        + "  title     = {A History of the English Railway: Its Social"
        + " Relations and Revelations, 1820--1845},\n"
        + "  publisher = {Longman, Brown, Green and Longmans},\n"
        + "  address   = {London},\n"
        + "  year      = {1851}\n"
        + "}\n";

    private static final String REED =
        "@article{reed1975,\n"
        + "  author  = {Reed, M. C. and John Smith and others},\n"
        + "  title   = {Railways {\\&} Capital},\n"
        + "  journal = {Economic History Review},\n"
        + "  volume  = {28},\n"
        + "  number  = {2},\n"
        + "  pages   = {1--20},\n"
        + "  month   = {March},\n"
        + "  year    = {1975},\n"
        + "  note    = {Reprinted 1980}\n"
        + "}\n";

    private static final String LEWIN =
        "@book{lewin1936,\n"
        + "  title = {The Railway Mania and its Aftermath}\n"
        + "}\n";

    public ReferencesTest(String name) {
        super(name);
    }

    /** manias.bib has Francis and Reed; more.bib Lewin and a Francis. */
    private static List texts() {
        List texts = new ArrayList();
        texts.add("% The mania.\n" + FRANCIS + "\n@string{ehr = {Economic"
                  + " History Review}}\n@ARTICLE{reed1975,\n"
                  + "  author = \"Reed, M. C. and John Smith and others\",\n"
                  + "  title = {Railways {\\&} Capital}, journal = ehr,\n"
                  + "  volume = 28, number = 2, pages = {1--20},\n"
                  + "  month = mar, year = 1975,"
                  + " note = {Reprinted 1980}}\n");
        texts.add(LEWIN + "@book{francis1851, title = {Another}}\n");
        return texts;
    }

    private static String aux(String cited) {
        return "\\relax \n" + cited + "\\bibstyle{plain}\n"
               + "\\bibdata{manias,more}\n";
    }

    private static String html(String entry) {
        List references = References.read(entry);
        if (references.size() != 1) {
            throw new IllegalStateException(references.size()
                                            + " references");
        }
        return ((Reference) references.get(0)).getHtml();
    }

    /** 5.1 */
    public void testTheBibtexFilesOfAPaper() {
        assertEquals("[manias, more]",
                     References.bibdata(aux("")).toString());
        assertEquals("[manias]", References.bibdata(
                "\\relax\n\\bibdata{manias}\n").toString());
        assertEquals("[]", References.bibdata("\\relax\n").toString());
    }

    /** 5.1, 5.2 */
    public void testTheEntriesCitedInTheOrderOfFirstCitation() {
        assertEquals(REED + "\n" + FRANCIS + "\n" + LEWIN,
                     References.cited(aux("\\citation{reed1975}\n"
                             + "\\citation{francis1851,reed1975}\n"
                             + "\\citation{nosuch}\n"
                             + "\\citation{Lewin1936}\n"), texts()));
        assertEquals(FRANCIS,
                     References.cited(aux("\\citation{francis1851}\n"),
                                      texts()));
    }

    /** 5.1 */
    public void testAStarStandsForEveryEntry() {
        assertEquals(FRANCIS + "\n" + REED + "\n" + LEWIN,
                     References.cited(aux("\\citation{*}\n"), texts()));
        assertEquals(REED + "\n" + FRANCIS + "\n" + LEWIN,
                     References.cited(aux("\\citation{reed1975}\n"
                                          + "\\citation{*}\n"), texts()));
    }

    /** 5.2, 5.3 */
    public void testAPaperThatCitesNothingHasNoReferences() {
        assertEquals("", References.cited(aux(""), texts()));
        assertEquals("", References.cited(aux("\\citation{nosuch}\n"),
                                          texts()));
        assertEquals("", References.cited("", new ArrayList()));
        // A paper without BibTeX files: no texts.
        assertEquals("", References.cited(
                "\\relax\n\\citation{francis1851}\n", new ArrayList()));
    }

    /** 5.4 */
    public void testTheFaultsOfTheFilesByNameAndLine() {
        List names = new ArrayList();
        names.add("manias");
        names.add("more");
        List texts = new ArrayList();
        texts.add(FRANCIS);
        texts.add("@book{a, title = {One}}\n@book{b, title {Two}}\n"
                  + "@book{c, journal = nosuch}\n");
        List faults = References.faults(names, texts);
        assertEquals(faults.toString(), 2, faults.size());
        assert(faults.toString(),
               ((String) faults.get(0)).startsWith("more.bib, line 2: "));
        assert(faults.toString(),
               ((String) faults.get(1)).startsWith("more.bib, line 3: "));
    }

    /** 6.1 */
    public void testABookInWords() {
        assertEquals("John Francis, <cite>A History of the English Railway:"
                     + " Its Social Relations and Revelations,"
                     + " 1820&#8211;1845</cite>, Longman, Brown, Green and"
                     + " Longmans, London, 1851.", html(FRANCIS));
    }

    /** 6.1 */
    public void testAnArticleInWords() {
        assertEquals("M. C. Reed, John Smith and others, <cite>Railways"
                     + " &amp; Capital</cite>, Economic History Review,"
                     + " 28(2), pp. 1&#8211;20, March 1975."
                     + " Reprinted 1980.", html(REED));
        assertEquals("A. Brand and C. Dunn, <cite>T</cite>, J, 3, p. 7,"
                     + " 1900. So it is said.",
                     html("@article{k, author = {A. Brand and Dunn, C.},"
                          + " title = {T}, journal = {J}, volume = 3,"
                          + " pages = 7, year = 1900,"
                          + " note = {So it is said.}}"));
        assertEquals("A, B and C, <cite>T</cite>, J, no. 4.",
                     html("@article{k, author = {A and B and C},"
                          + " title = {T}, journal = {J}, number = 4}"));
    }

    /** 6.1 */
    public void testAPartOfABookInWords() {
        assertEquals("Eileen Power, <cite>The Wool Trade</cite>, in Studies"
                     + " in English Trade, ed. Eileen Power and M. M."
                     + " Postan, vol. 2, pp. 39&#8211;90, Studies in"
                     + " Economic History, second edition, Routledge,"
                     + " London, 1933.",
                     html("@incollection{power1933,"
                          + " author = {Eileen Power},"
                          + " title = {The Wool Trade},"
                          + " booktitle = {Studies in English Trade},"
                          + " editor = {Power, Eileen and M. M. Postan},"
                          + " volume = 2, pages = {39--90},"
                          + " series = {Studies in Economic History},"
                          + " edition = {second},"
                          + " publisher = {Routledge},"
                          + " address = {London}, year = 1933}"));
    }

    /** 6.1 */
    public void testEditorsStandForAuthorsThatAreLacking() {
        assertEquals("Helen Cam (ed.), <cite>Liberties</cite>, 1944.",
                     html("@book{k, editor = {Helen Cam},"
                          + " title = {Liberties}, year = 1944}"));
        assertEquals("H. Cam and E. Power (eds.), <cite>L</cite>.",
                     html("@book{k, editor = {H. Cam and E. Power},"
                          + " title = {L}}"));
    }

    /** 6.1 */
    public void testWhatAnEntryLacksIsLeftOut() {
        assertEquals("<cite>A Letter</cite>.",
                     html("@misc{k, title = {A Letter}}"));
        assertEquals("F. W. Maitland, Downing College, Cambridge,"
                     + " privately printed, 1897.",
                     html("@misc{k, author = {F. W. Maitland},"
                          + " institution = {Downing College},"
                          + " address = {Cambridge},"
                          + " howpublished = {privately printed},"
                          + " year = 1897, abstract = {Not shown.}}"));
        assertEquals("<cite>A Thesis</cite>, University of Oxford.",
                     html("@phdthesis{k, title = {A Thesis},"
                          + " school = {University of Oxford}}"));
        assertEquals("only-a-key.", html("@misc{only-a-key}"));
    }

    /** 6.1, 4 */
    public void testTheWordsAreOutOfTexAndEscaped() {
        assertEquals("Jos&#233; Ortega y Gasset, <cite>&lt;La"
                     + " Rebeli&#243;n&gt; &amp; &#8220;las"
                     + " Masas&#8221;</cite>, Revista de Occidente.",
                     html("@article{k, author = {Ortega y Gasset, Jos{\\'e}},"
                          + " title = {\\textless{}La Rebeli{\\'o}n"
                          + "\\textgreater{} \\& ``las Masas''},"
                          + " journal = {Revista de Occidente}}"));
    }

    /** 6.1; CITE-1, 3.2 */
    public void testAReferenceMayGiveAHandle() {
        List references = References.read(FRANCIS + "\n"
                + "@article{1999.1/0001, title = {T},"
                + " handle = {1999.1/0001}}\n");
        assertEquals(2, references.size());
        assertEquals("francis1851",
                     ((Reference) references.get(0)).getKey());
        assert(((Reference) references.get(0)).getHandle() == null);
        assertEquals("1999.1/0001",
                     ((Reference) references.get(1)).getHandle());
        assertEquals(0, References.read("").size());
        // CITE-3, 3.2: out of TeX, without the space around it.
        references = References.read(
                "@misc{a, handle = { 1999.1/0001 }}\n"
                + "@misc{b, handle = {}}\n"
                + "@misc{c, handle = \"hdl\\_1/2\"}\n");
        assertEquals("1999.1/0001",
                     ((Reference) references.get(0)).getHandle());
        assert(((Reference) references.get(1)).getHandle() == null);
        assertEquals("hdl_1/2", ((Reference) references.get(2)).getHandle());
    }
}
