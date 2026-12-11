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

import java.util.List;

import junit.framework.TestCase;

/**
 * Reading a BibTeX file (note doc/citation-2.txt, CITE-2, 3).
 */
public class BibtexFileTest extends TestCase {

    private static final String FRANCIS =
        "@book{francis1851,\n"
        + "  author    = {John Francis},\n"
        + "  title     = {A History of the English Railway: Its Social"
        + " Relations\n"
        + "               and Revelations, 1820--1845},\n"
        + "  publisher = {Longman, Brown, Green and Longmans},\n"
        + "  address   = {London},\n"
        + "  year      = {1851}\n"
        + "}\n";

    public BibtexFileTest(String name) {
        super(name);
    }

    private static BibtexEntry only(BibtexFile file) {
        if (file.getEntries().size() != 1) {
            throw new IllegalStateException(file.getEntries().size()
                    + " entries; faults: " + file.getFaults());
        }
        return (BibtexEntry) file.getEntries().get(0);
    }

    private static String names(BibtexEntry entry) {
        return entry.getNames().toString();
    }

    /** 3.1, 3.3, 3.5 */
    public void testAnEntryIsItsKindItsKeyAndItsFields() {
        BibtexFile file = BibtexFile.read(FRANCIS);
        BibtexEntry entry = only(file);
        assertEquals("book", entry.getKind());
        assertEquals("francis1851", entry.getKey());
        assertEquals("[author, title, publisher, address, year]",
                     names(entry));
        assertEquals("John Francis", entry.get("author"));
        assertEquals("A History of the English Railway: Its Social Relations"
                     + " and Revelations, 1820--1845", entry.get("title"));
        assertEquals("Longman, Brown, Green and Longmans",
                     entry.get("publisher"));
        assertEquals("1851", entry.get("year"));
        assert(entry.get("note") == null);
        assertEquals(0, file.getFaults().size());
        assert(entry == file.entry("francis1851"));
        assert(file.entry("mackay1841") == null);
    }

    /** 3.1 */
    public void testWhatIsOutsideAnEntryIsPassedOver() {
        BibtexFile file = BibtexFile.read(
            "% The books of the railway mania.\n"
            + "Kept by hand; write to miles, not to me@example.org.\n\n"
            + "@book{a, title={One}}\n"
            + "  between them, a = {b}\n"
            + "@misc(b, title = \"Two\", note = {in (parentheses)})\n"
            + "and after");
        assertEquals(2, file.getEntries().size());
        assertEquals("One", file.entry("a").get("title"));
        assertEquals("misc", file.entry("b").getKind());
        assertEquals("Two", file.entry("b").get("title"));
        assertEquals("in (parentheses)", file.entry("b").get("note"));
        assertEquals(file.getFaults().toString(), 0,
                     file.getFaults().size());
    }

    /** 3.3 */
    public void testCapitalsAreDisregardedButKeptInAKey() {
        BibtexFile file = BibtexFile.read(
            "@BOOK{Francis1851, AUTHOR = {John Francis}, Title = {T}}");
        BibtexEntry entry = only(file);
        assertEquals("book", entry.getKind());
        assertEquals("Francis1851", entry.getKey());
        assertEquals("[author, title]", names(entry));
        assert(entry == file.entry("FRANCIS1851"));
        assert(entry == file.entry("francis1851"));
    }

    /** 3.2 */
    public void testCommentAndPreambleArePassedOver() {
        BibtexFile file = BibtexFile.read(
            "@comment{ @book{no, title = {Not this}} }\n"
            + "@preamble{ \"\\newcommand{\\noop}[1]{}\" }\n"
            + "@Comment(nor this)\n"
            + "@book{yes, title = {This}}\n");
        assertEquals("yes", only(file).getKey());
        assertEquals(file.getFaults().toString(), 0,
                     file.getFaults().size());
    }

    /** 3.2, 3.4 */
    public void testAnAbbreviationStandsForItsText() {
        BibtexFile file = BibtexFile.read(
            "@string{sr = \"The Stubbs Review\"}\n"
            + "@STRING(OUP = {Oxford University Press})\n"
            + "@article{reed1975, journal = SR,\n"
            + "  publisher = oup # \", \" # {London},\n"
            + "  month = mar, year = 1975, volume = 12,\n"
            + "  note = \"a\" # \"b\"#{c}}\n");
        BibtexEntry entry = only(file);
        assertEquals("The Stubbs Review", entry.get("journal"));
        assertEquals("Oxford University Press, London",
                     entry.get("publisher"));
        assertEquals("March", entry.get("month"));
        assertEquals("1975", entry.get("year"));
        assertEquals("12", entry.get("volume"));
        assertEquals("abc", entry.get("note"));
        assertEquals(file.getFaults().toString(), 0,
                     file.getFaults().size());
    }

    /** 3.4 */
    public void testBracesArePairedInATextAndHideAQuotationMark() {
        BibtexEntry entry = only(BibtexFile.read(
            "@misc{k, title = \"The {\"}Mania{\"} of {1845}\",\n"
            + "  author = {A {B {C}} D}, note = {say \"so\"},\n"
            + "  howpublished = {}, year = \"\"}"));
        assertEquals("The {\"}Mania{\"} of {1845}", entry.get("title"));
        assertEquals("A {B {C}} D", entry.get("author"));
        assertEquals("say \"so\"", entry.get("note"));
        assertEquals("", entry.get("howpublished"));
        assertEquals("", entry.get("year"));
    }

    /** 3.3 */
    public void testACommaMayFollowTheLastFieldAndThereMayBeNone() {
        BibtexFile file = BibtexFile.read(
            "@misc{one, title = {T}, }\n@misc{two}\n@misc{three,}\n"
            + "@misc{ four , title={F} }");
        assertEquals(file.getFaults().toString(), 4,
                     file.getEntries().size());
        assertEquals("[title]", names(file.entry("one")));
        assertEquals("[]", names(file.entry("two")));
        assertEquals("[]", names(file.entry("three")));
        assertEquals("F", file.entry("four").get("title"));
    }

    /** 3.6 */
    public void testOfTwoTheFirstIsKept() {
        BibtexFile file = BibtexFile.read(
            "@book{k, title = {First}, title = {Second}, year = 1851}\n"
            + "@misc{K, title = {Another}}\n");
        BibtexEntry entry = only(file);
        assertEquals("book", entry.getKind());
        assertEquals("First", entry.get("title"));
        assertEquals("[title, year]", names(entry));
    }

    /** 3.7 */
    public void testAFaultDropsItsEntryAndReadingGoesOn() {
        BibtexFile file = BibtexFile.read(
            "@book{good1, title = {One}}\n"
            + "@book{bad1, title = {Never closed,\n"
            + "  year = 1851\n"
            + "@book{good2, title = {Two}}\n"
            + "@book{bad2, title {No equals sign}}\n"
            + "@book{bad3, title = }\n"
            + "@book{good3, title = {Three}}\n");
        assertEquals(file.getFaults().toString(), 3,
                     file.getEntries().size());
        assertNotNull(file.entry("good1"));
        assertNotNull(file.entry("good2"));
        assertNotNull(file.entry("good3"));
        List faults = file.getFaults();
        assertEquals(faults.toString(), 3, faults.size());
        assert(faults.toString(),
               ((String) faults.get(0)).startsWith("line 2: "));
        assert(faults.toString(),
               ((String) faults.get(1)).startsWith("line 5: "));
        assert(faults.toString(),
               ((String) faults.get(2)).startsWith("line 6: "));
    }

    /** 3.7 */
    public void testAnAbbreviationNeverMadeStandsForNothing() {
        BibtexFile file = BibtexFile.read(
            "@article{k, journal = nosuch, title = {T} # nosuch}");
        assertEquals("", only(file).get("journal"));
        assertEquals("T", only(file).get("title"));
        assertEquals(file.getFaults().toString(), 2,
                     file.getFaults().size());
        assert(file.getFaults().toString(),
               ((String) file.getFaults().get(0)).indexOf("nosuch") > 0);
    }

    /** 3.7 */
    public void testReadingDoesNotFailWhateverItIsGiven() {
        String[] given = { "", "@", "@book", "@book{", "@book{k", "@book{k,",
            "@book{k, a", "@book{k, a =", "@book{k, a = \"never closed",
            "@book{k, a = {x}", "@string{", "@string{a", "@string{a = ",
            "@comment{", "@preamble(", "}", "@@@", "@book{,}", "@{k}",
            "@book{k, = {x}}", "@book{k, a = {x} b = {y}}", "@book k",
            "@book{k, a = x # }", "\u0000@book{k}" };
        for (int i = 0; i < given.length; i++) {
            BibtexFile file = BibtexFile.read(given[i]);
            assertNotNull(file.getEntries());
            assertNotNull(file.getFaults());
        }
    }

    /** 3.8 */
    public void testAnEntryIsWrittenAndReadsAsTheSameEntry() {
        BibtexEntry entry = only(BibtexFile.read(FRANCIS));
        String written =
            "@book{francis1851,\n"
            + "  author    = {John Francis},\n"
            + "  title     = {A History of the English Railway: Its Social"
            + " Relations and Revelations, 1820--1845},\n"
            + "  publisher = {Longman, Brown, Green and Longmans},\n"
            + "  address   = {London},\n"
            + "  year      = {1851}\n"
            + "}\n";
        assertEquals(written, entry.written());
        assertEquals(written, only(BibtexFile.read(written)).written());
        assertEquals("@misc{two,\n}\n",
                     only(BibtexFile.read("@MISC(two)")).written());
        assertEquals("@misc{two,\n}\n",
                     only(BibtexFile.read("@misc{two,\n}\n")).written());
    }

    /** 3.8 */
    public void testAnEntryMadeByTheProgramIsWritten() {
        BibtexEntry entry = new BibtexEntry("article", "1999.1/0001");
        entry.put("author", "Miles McCarthy");
        entry.put("year", "2000");
        entry.put("year", "2001");
        assertEquals("@article{1999.1/0001,\n"
                     + "  author = {Miles McCarthy},\n"
                     + "  year   = {2000}\n"
                     + "}\n", entry.written());
    }
}
