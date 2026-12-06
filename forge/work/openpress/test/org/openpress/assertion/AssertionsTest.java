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
package org.openpress.assertion;

import java.sql.SQLException;

import junit.framework.TestCase;

import org.openpress.work.Scratch;

/**
 * Assertions kept and read back, against the scratch database.  The
 * section numbers are those of the note doc/review-2.txt (REVIEW-2).
 */
public class AssertionsTest extends TestCase {

    private Scratch scratch;
    private Assertions assertions;

    public AssertionsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            assertions = new Assertions(scratch.database());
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

    private Assertion saying(String text) {
        Assertion assertion = new Assertion();
        assertion.setKind(Assertion.REVIEW);
        assertion.setWorkNo(42);
        assertion.setRevisionNo(3);
        assertion.setPersonNo(7);
        assertion.setSignedAs("Frank Stenton");
        assertion.setBody(text);
        return assertion;
    }

    /** A text of that many characters, none of them easy. */
    private static String text(int length) {
        String line = "It's a paper of 100% \\ promise; \"folly\", the"
                      + " author says: I am not so sure?\n\n";
        StringBuffer text = new StringBuffer();
        while (text.length() < length) {
            text.append(text.length()).append(' ').append(line);
        }
        text.setLength(length);
        return text.toString();
    }

    /** 2, 7.1 */
    public void testAnAssertionIsKeptWithWhoSignedItAndWhen()
            throws Exception {
        Assertion stored = assertions.store(saying("This will do."));
        assert("no number", stored.getAssertionNo() > 0);
        Assertion read = assertions.numbered(stored.getAssertionNo());
        assertEquals("review", read.getKind());
        assertEquals(42, read.getWorkNo());
        assertEquals(3, read.getRevisionNo());
        assertEquals(7, read.getPersonNo());
        assertEquals("Frank Stenton", read.getSignedAs());
        assertEquals("This will do.", read.getBody());
        assert("no time", read.getAssertedAt() != null);
        assert(assertions.numbered(stored.getAssertionNo() + 1) == null);
    }

    /** 2 */
    public void testEachAssertionHasANumberOfItsOwn() throws Exception {
        int first = assertions.store(saying("One.")).getAssertionNo();
        int second = assertions.store(saying("Two.")).getAssertionNo();
        assert(first != second);
        assertEquals("One.", assertions.numbered(first).getBody());
        assertEquals("Two.", assertions.numbered(second).getBody());
    }

    /** 7.1 */
    public void testALongTextIsKeptInPartsAndComesBackWhole()
            throws Exception {
        String text = text(8001);
        int number = assertions.store(saying(text)).getAssertionNo();
        assertEquals("5", scratch.found(
                "select count(*) from op_assertion_text"));
        assertEquals("2000", scratch.found(
                "select max(length(body)) from op_assertion_text"));
        assertEquals("1", scratch.found("select length(body) from"
                + " op_assertion_text where part_no = 5"));
        assertEquals(text, assertions.numbered(number).getBody());
    }

    /** 7.1: forty thousand characters is the most a report may be. */
    public void testTheLongestReportComesBackWhole() throws Exception {
        String text = text(40000);
        int number = assertions.store(saying(text)).getAssertionNo();
        assertEquals(text, assertions.numbered(number).getBody());
    }

    /** 5.2: kept as it was typed. */
    public void testWhatIsNotAsciiComesBackAsItWent() throws Exception {
        String text = "Na\u00efve, perhaps \u2014 but \u201csound\u201d;"
                      + " \u00a35 a share.\n  Indented, and ending in spaces  ";
        int number = assertions.store(saying(text)).getAssertionNo();
        assertEquals(text, assertions.numbered(number).getBody());
    }

    /** 5.4 */
    public void testAnAssertionIsNeverChangedOrRemoved() throws Exception {
        assertions.store(saying("This will do."));
        String[] forbidden = {
            "update op_assertion set signed_as = 'Another'",
            "delete from op_assertion",
            "update op_assertion_text set body = 'This will not do.'",
            "delete from op_assertion_text"
        };
        for (int i = 0; i < forbidden.length; i++) {
            try {
                scratch.run(forbidden[i]);
                fail(forbidden[i]);
            } catch (SQLException e) {
            }
        }
        assertEquals("This will do.", scratch.found(
                "select body from op_assertion_text"));
        assertEquals("Frank Stenton", scratch.found(
                "select signed_as from op_assertion"));
    }
}
