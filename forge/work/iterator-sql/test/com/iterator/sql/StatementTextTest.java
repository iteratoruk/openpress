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

import junit.framework.TestCase;

/**
 * The written text of a statement.  Section numbers are those of the
 * note doc/sql.txt.
 */
public class StatementTextTest extends TestCase {

    public StatementTextTest(String name) {
        super(name);
    }

    private void assertNames(String[] expected, StatementText text) {
        String[] names = text.getParameterNames();
        assertEquals(expected.length, names.length);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], names[i]);
        }
    }

    /** 3.1, 3.6 */
    public void testATextWithoutParametersIsPassedOnAsWritten() {
        String written = "select id, title\n  from manuscript -- all of them\n";

        StatementText text = new StatementText(written);

        assertEquals(written, text.getJdbcText());
        assertNames(new String[0], text);
    }

    /** 3.1, 3.2 */
    public void testEachParameterBecomesAQuestionMark() {
        StatementText text = new StatementText(
                "update manuscript set title = :title, pages = :page_count2"
                + " where id = :id");

        assertEquals("update manuscript set title = ?, pages = ?"
                     + " where id = ?", text.getJdbcText());
        assertNames(new String[] { "title", "page_count2", "id" }, text);
    }

    /** 3.2 */
    public void testTheCaseOfANameIsKept() {
        StatementText text = new StatementText(
                "select id from manuscript where received = :receivedOn");

        assertNames(new String[] { "receivedOn" }, text);
    }

    /** 3.3 */
    public void testANameMayAppearAtMoreThanOnePlace() {
        StatementText text = new StatementText(
                "select id from manuscript where title = :word"
                + " or abstract = :word");

        assertEquals("select id from manuscript where title = ?"
                     + " or abstract = ?", text.getJdbcText());
        assertNames(new String[] { "word", "word" }, text);
    }

    /** 3.4 */
    public void testTwoColonsTogetherBeginNoParameter() {
        String written = "select '31 Jan 2000'::datetime, n::text from t";

        StatementText text = new StatementText(written);

        assertEquals(written, text.getJdbcText());
        assertNames(new String[0], text);
    }

    /** 3.5 */
    public void testNothingBetweenQuotationMarksIsAParameter() {
        StatementText text = new StatementText(
                "select id from note where body = 'see :above, it''s :there'"
                + " and author = :author");

        assertEquals("select id from note where body ="
                     + " 'see :above, it''s :there' and author = ?",
                     text.getJdbcText());
        assertNames(new String[] { "author" }, text);
    }

    /** 3.2 */
    public void testAColonNotBeforeALetterIsLeftAlone() {
        String written = "select body[1:2], 'x' from note where n = 1 :";

        StatementText text = new StatementText(written);

        assertEquals(written, text.getJdbcText());
        assertNames(new String[0], text);
    }

    /** 3.7 */
    public void testANameMayBeAPath() {
        StatementText text = new StatementText(
                "insert into author (surname, first_keyword, corresponding)"
                + " values (:author[1].surname, :keyword[0],"
                + " :corresponding.surname)");

        assertEquals("insert into author (surname, first_keyword,"
                     + " corresponding) values (?, ?, ?)",
                     text.getJdbcText());
        assertNames(new String[] { "author[1].surname", "keyword[0]",
                                   "corresponding.surname" }, text);
    }

    /** 3.7 */
    public void testAPathEndsWhereItStopsBeingOne() {
        StatementText text = new StatementText(
                "select :a. , :b[n], :c[1]x, :d.[2], :e[], t.x from t");

        assertEquals("select ?. , ?[n], ?x, ?.[2], ?[], t.x from t",
                     text.getJdbcText());
        assertNames(new String[] { "a", "b", "c[1]", "d", "e" }, text);
    }
}
