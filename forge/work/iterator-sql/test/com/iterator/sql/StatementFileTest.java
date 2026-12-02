/*
 * iterator-sql: statements of SQL, written by hand, bound to objects.
 * Copyright (C) 2000 Iterator Ltd.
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
package com.iterator.sql;

import java.io.IOException;
import java.io.StringReader;

import junit.framework.TestCase;

/**
 * Statement files.  Section numbers are those of the note
 * doc/sql-2.txt.
 */
public class StatementFileTest extends TestCase {

    private static final String MANUSCRIPTS =
        "-- Statements about manuscripts.\n"
        + "select 'this belongs to nobody';\n"
        + "\n"
        + "-- name: manuscript.insert\n"
        + "insert into manuscript (id, title)\n"
        + "values (:id, :title);\n"
        + "\n"
        + "\n"
        + "--   name:   manuscript.byId  \n"
        + "\n"
        + "-- The title only.\n"
        + "select id, title\n"
        + "  from manuscript\n"
        + " where id = :id\n";

    public StatementFileTest(String name) {
        super(name);
    }

    private static StatementFile read(String text) throws IOException {
        return new StatementFile(new StringReader(text));
    }

    private void assertRefused(String text, String expected)
            throws IOException {
        try {
            read(text);
            fail("the file was accepted");
        } catch (IllegalArgumentException mistake) {
            assert(mistake.getMessage(),
                   mistake.getMessage().indexOf(expected) >= 0);
        }
    }

    /** 3.1, 3.2, 3.3 */
    public void testAStatementRunsFromItsHeadingToTheNext() throws Exception {
        StatementFile file = read(MANUSCRIPTS);

        assertEquals("insert into manuscript (id, title)\nvalues (?, ?)",
                     file.get("manuscript.insert").getJdbcText());
    }

    /** 3.2 */
    public void testCommentsUnderAHeadingArePartOfTheStatement()
            throws Exception {
        StatementFile file = read(MANUSCRIPTS);

        assertEquals("-- The title only.\nselect id, title\n"
                     + "  from manuscript\n where id = ?",
                     file.get("manuscript.byId").getJdbcText());
    }

    /** 3.4 */
    public void testTheNamesAreInTheOrderOfTheFile() throws Exception {
        String[] names = read(MANUSCRIPTS).getNames();

        assertEquals(2, names.length);
        assertEquals("manuscript.insert", names[0]);
        assertEquals("manuscript.byId", names[1]);
    }

    /** 3.5 */
    public void testMistakesInTheFileAreReportedByLine() throws Exception {
        assertRefused("-- name: a\nselect 1;\n-- name:\nselect 2;\n",
                      "line 3");
        assertRefused("-- name: a\nselect 1;\n\n-- name: a\nselect 2;\n",
                      "line 4");
        assertRefused("-- name: a\n\n-- name: b\nselect 2;\n", "line 1");
        assertRefused("-- name: a\nselect 1;\n-- name: b\n ; \n", "line 3");
    }

    /** 3.6 */
    public void testAskingForANameTheFileHasNotIsAMistake() throws Exception {
        StatementFile file = read(MANUSCRIPTS);

        try {
            file.get("manuscript.byTitle");
            fail("something was returned");
        } catch (IllegalArgumentException mistake) {
            assert(mistake.getMessage().indexOf("manuscript.byTitle") >= 0);
        }
    }
}
