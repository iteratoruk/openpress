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
package org.openpress.search;

import junit.framework.TestCase;

/**
 * The asking of the search engine, with a script in the place of
 * htsearch.  The section numbers are those of the note
 * doc/search.txt (SEARCH-1).
 */
public class FinderTest extends TestCase {

    private Finder finder;

    public FinderTest(String name) {
        super(name);
    }

    /** The script that stands in for htsearch, as a command. */
    public static String program() {
        return "/bin/sh " + System.getProperty("module.directory")
               + "/test/org/openpress/search/htsearch.sh";
    }

    protected void setUp() {
        finder = new Finder(program(), 20);
    }

    /** 6.1; 4.4 */
    public void testTheQueryIsWrittenAsForAnAddress() {
        assertEquals("words=railway&page=1", Finder.query("railway", 1));
        assertEquals("words=Railway%20mania%201845&page=3",
                     Finder.query("Railway mania 1845", 3));
        // Nothing typed is more than words.
        assertEquals("words=a%26page%3D9%20%27%3B%20x%2By%25&page=1",
                     Finder.query("a&page=9 '; x+y%", 1));
        // ISO 8859-1 as its byte; anything beyond it as a space.
        assertEquals("words=caf%E9%20%20ukasz&page=1",
                     Finder.query("caf\u00e9 \u0141ukasz", 1));
    }

    /** 6.2, 6.3; 5.2, 5.4 */
    public void testAnAnswerIsReadIntoMatches() {
        Found found = finder.find("railway", 1);
        assertEquals(12, found.getTotal());
        assertEquals(1, found.getPage());
        assertEquals(2, found.getPages());
        assertEquals(2, found.getMatches().size());
        Match first = (Match) found.getMatches().get(0);
        assertEquals("/works/1999.1/0001", first.getPath());
        // As text, its references undone, without the site's name.
        assertEquals("The Speculative Public: Who Bought <Railway> Shares"
                     + " & Why?", first.getTitle());
        assertEquals("The <strong>railway</strong> mania of 1845 &amp;"
                     + " after, in &lt;London&gt; and &quot;caf&#233;&quot;"
                     + " society, by <strong>Railway</strong> men.",
                     first.getExcerptHtml());
        Match second = (Match) found.getMatches().get(1);
        assertEquals("/", second.getPath());
        assertEquals("Open Press", second.getTitle());
        assertEquals("Open Press publishes scholarly journals on the web.",
                     second.getExcerptHtml());
    }

    /** 6.3 */
    public void testAReferenceTheExcerptWasCutInsideIsDropped() {
        Found found = finder.find("schematic", 1);
        assertEquals("... calls it <strong>schematic</strong>. Signed by"
                     + " Hannah, ...",
                     ((Match) found.getMatches().get(0)).getExcerptHtml());
    }

    /** 5.3 */
    public void testALaterPageIsAskedFor() {
        Found found = finder.find("railway", 2);
        assertEquals(12, found.getTotal());
        assertEquals(2, found.getPage());
        assertEquals(1, found.getMatches().size());
        assertEquals("/journals/stubbs",
                     ((Match) found.getMatches().get(0)).getPath());
        assertEquals("The Stubbs Review",
                     ((Match) found.getMatches().get(0)).getTitle());
    }

    /** 6.2 */
    public void testNothingFoundIsAnAnswer() {
        Found found = finder.find("turnips", 1);
        assertEquals(0, found.getTotal());
        assertEquals(0, found.getMatches().size());
    }

    /** 6.1 */
    public void testWhatIsTypedReachesTheProgramAsOneArgument() {
        Found found = finder.find("arguments ' ; touch /tmp/x & a=b", 1);
        // The script gives the number of its arguments as the title.
        assertEquals("1", ((Match) found.getMatches().get(0)).getTitle());
    }

    /** 5.5, 6.2 */
    public void testAnAnswerWithoutItsEndIsAFault() {
        try {
            finder.find("anything else", 1);
            fail("understood");
        } catch (SearchException e) {
            assert(e.getMessage(),
                   e.getMessage().indexOf("Unable to read word database") > 0);
        }
    }

    /** 5.5 */
    public void testAProgramThatCannotBeRunIsAFault() {
        try {
            new Finder("/usr/lib/cgi-bin/no-such-program", 20)
                    .find("railway", 1);
            fail("answered");
        } catch (SearchException e) {
            assert(e.getMessage(),
                   e.getMessage().indexOf("no-such-program") >= 0);
        }
    }

    /** 6.4 */
    public void testAProgramIsStoppedWhenItHasHadItsTime() {
        long began = System.currentTimeMillis();
        try {
            new Finder(program(), 2).find("slow", 1);
            fail("answered");
        } catch (SearchException e) {
            assert(e.getMessage(), e.getMessage().indexOf("2 seconds") >= 0);
        }
        long took = System.currentTimeMillis() - began;
        assert("took " + took + " ms", took < 15000);
    }
}
