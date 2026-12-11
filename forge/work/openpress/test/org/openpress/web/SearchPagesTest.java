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

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.commons.log.MemoryDestination;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;
import com.iterator.web.Request;
import com.iterator.web.Response;

import org.openpress.search.Finder;
import org.openpress.search.FinderTest;

/**
 * The page of the search, with a script in the place of htsearch.
 * The section numbers are those of the note doc/search.txt
 * (SEARCH-1).
 */
public class SearchPagesTest extends TestCase {

    private Search action;
    private MemoryDestination logged;

    public SearchPagesTest(String name) {
        super(name);
    }

    protected void setUp() {
        Templates templates = new Templates(new File(
                System.getProperty("module.directory"),
                "web/WEB-INF/templates"),
                new Binder(PostgresConverters.registry()));
        logged = new MemoryDestination();
        action = new Search(new Finder(FinderTest.program(), 20), templates,
                new Log("web", Level.INFO, new Destination[] { logged }));
    }

    private Response asked(String words, String page) {
        Map parameters = new HashMap();
        if (words != null) {
            parameters.put("words", words);
        }
        if (page != null) {
            parameters.put("page", page);
        }
        return action.answer(new Request("r", "GET", "/search", parameters));
    }

    private void assertShows(Response response, String text) {
        assert("no \"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) >= 0);
    }

    private void assertLacks(Response response, String text) {
        assert("\"" + text + "\" in:\n" + response.getText(),
               response.getText().indexOf(text) < 0);
    }

    /** 4.1, 4.2, 4.4 */
    public void testWithoutWordsThePageIsAForm() {
        Response page = asked(null, null);
        assertEquals(200, page.getStatus());
        assertShows(page, "<h1>Search</h1>");
        assertShows(page, "<form method=\"get\" action=\"/search\">");
        assertShows(page, "<label for=\"words\">Words to look for</label>");
        assertShows(page, "name=\"words\" id=\"words\"");
        assertShows(page, "maxlength=\"200\"");
        assertLacks(page, "found");
        // Only spaces are no search either.
        Response blank = asked("   ", null);
        assertEquals(200, blank.getStatus());
        assertLacks(blank, "found");
        assertLacks(blank, "cannot be used");
    }

    /** 5.1, 5.2, 5.4 */
    public void testMatchesAreShownWithTheWordsFoundMarked() {
        Response page = asked(" railway ", null);
        assertEquals(200, page.getStatus());
        assertShows(page, "value=\"railway\"");
        assertShows(page, "12 pages have all of these words.");
        assertShows(page, "<a href=\"/works/1999.1/0001\">The Speculative"
                + " Public: Who Bought &lt;Railway&gt; Shares &amp; Why?</a>");
        assertShows(page, "The <strong>railway</strong> mania of 1845 &amp;"
                + " after, in &lt;London&gt; and &quot;caf&#233;&quot;"
                + " society");
        assertShows(page, "<li><a href=\"/\">Open Press</a><br>");
        assertLacks(page, "localhost");
        assertEquals(0, logged.getEntries().length);
    }

    /** 5.3 */
    public void testALongAnswerIsInPages() {
        Response first = asked("railway", null);
        assertShows(first, "Page 1 of 2.");
        assertShows(first, "<a href=\"/search?words=railway&amp;page=2\">");
        assertLacks(first, "page=1\"");
        Response second = asked("railway", "2");
        assertShows(second, "Page 2 of 2.");
        assertShows(second, "<a href=\"/journals/stubbs\">The Stubbs"
                            + " Review</a>");
        assertShows(second, "<a href=\"/search?words=railway&amp;page=1\">");
        assertLacks(second, "page=3");
        // A page that is no number, or less than 1, is the first.
        assertShows(asked("railway", "two"), "Page 1 of 2.");
        assertShows(asked("railway", "0"), "Page 1 of 2.");
        assertShows(asked("railway", "-4"), "Page 1 of 2.");
        // The address of the next page carries the words as this
        // site reads them, in UTF-8.
        assertShows(asked("railway caf\u00e9", null),
                "<a href=\"/search?words=railway%20caf%C3%A9&amp;page=2\">");
    }

    /** 5.1, 5.4 */
    public void testNothingFoundSaysSo() {
        Response page = asked("turnips <b>", null);
        assertEquals(200, page.getStatus());
        assertShows(page, "No page has all of these words.");
        assertShows(page, "value=\"turnips &lt;b&gt;\"");
        assertLacks(page, "<b>");
        assertLacks(page, "Page 1");
    }

    /** 4.2 */
    public void testWordsAreCutAtTwoHundredCharacters() {
        StringBuffer many = new StringBuffer("turnips");
        while (many.length() < 300) {
            many.append(" x");
        }
        Response page = asked(many.toString(), null);
        String text = page.getText();
        int from = text.indexOf("value=\"turnips") + 7;
        assertEquals(200, text.indexOf('"', from) - from);
    }

    /** 5.5 */
    public void testWhenTheEngineDoesNotAnswerThePageSaysSo() {
        Response page = asked("anything else", null);
        assertEquals(503, page.getStatus());
        assertShows(page, "<h1>Search</h1>");
        assertShows(page, "The search cannot be used at the moment.");
        assertShows(page, "value=\"anything else\"");
        // Whoever looks after the machine is told why.
        assert(logged.toString(), logged.toString().indexOf(
                "Unable to read word database") > 0);
    }

    /** 3.2 */
    public void testTheSiteTellsRobotsWhatIsNotWorthAVisit()
            throws Exception {
        BufferedReader file = new BufferedReader(new FileReader(new File(
                System.getProperty("module.directory"), "static/robots.txt")));
        StringBuffer all = new StringBuffer();
        for (String line = file.readLine(); line != null;
                line = file.readLine()) {
            all.append(line).append('\n');
        }
        file.close();
        String robots = all.toString();
        assert(robots, robots.indexOf("User-agent: *\n") >= 0);
        String[] unwanted = { "/account", "/sign-in", "/sign-out",
                              "/register", "/confirm", "/forgotten", "/reset",
                              "/submit", "/review", "/search", "/cgi-bin/" };
        for (int i = 0; i < unwanted.length; i++) {
            assert(unwanted[i], robots.indexOf("Disallow: " + unwanted[i]
                                               + "\n") >= 0);
        }
        assert("the articles are closed to robots",
               robots.indexOf("Disallow: /works") < 0
               && robots.indexOf("Disallow: /journals") < 0
               && robots.indexOf("Disallow: /\n") < 0);
    }
}
