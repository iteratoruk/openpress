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
package org.openpress.assertion;

import java.util.List;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.StatementFile;
import com.iterator.sql.Work;

import org.openpress.tables.Tables;

/**
 * The keeping of assertions (note REVIEW-2, 2 and 7).  What an
 * assertion of some kind means, and who may make or read one, is for
 * whatever deals in that kind; here they are only stored and read
 * back.
 */
public class Assertions {

    /**
     * The most characters of a text kept in one row (7.1): PostgreSQL
     * 6.5 holds no row larger than about 8000 bytes, and a character
     * may be three.
     */
    static final int PART = 2000;
    // pn: what if a referee writes forty thousand characters?
    // mm: then it is twenty rows.  6.5 holds no row over about 8000
    //     bytes and no statement over 16382, and I am not telling an
    //     editor that a review was too long for the database.  There
    //     is a test.

    private Database database;

    public Assertions(Database database) {
        this.database = database;
    }

    /** The statements this needs, for the mapper of its database. */
    public static StatementFile statements() {
        return Tables.file(Assertions.class, "assertions.sql");
    }

    /**
     * Stores an assertion with its text, in a transaction of its own.
     *
     * @return it, as it is kept: with its number and time
     */
    public Assertion store(final Assertion assertion) {
        return (Assertion) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return store(session, assertion);
            }
        });
    }

    /** The assertion of that number with its text, or null. */
    public Assertion numbered(final int assertionNo) {
        return (Assertion) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                return numbered(session, assertionNo);
            }
        });
    }

    // Within a transaction of the caller's.

    /**
     * Stores an assertion with its text.  Its number and time are
     * given here, whatever it came with.
     *
     * @return it, as it is kept
     */
    public static Assertion store(DatabaseSession session,
                                  Assertion assertion) {
        Assertion next = (Assertion) session.queryOne("assertion.next", null,
                                                      Assertion.class);
        assertion.setAssertionNo(next.getAssertionNo());
        session.update("assertion.insert", assertion);
        String text = assertion.getBody();
        int parts = 0;
        for (int from = 0; from < text.length(); from += PART) {
            AssertionPart part = new AssertionPart();
            part.setAssertionNo(assertion.getAssertionNo());
            part.setPartNo(++parts);
            part.setBody(text.substring(from,
                    Math.min(from + PART, text.length())));
            session.update("assertionPart.insert", part);
        }
        return numbered(session, assertion.getAssertionNo());
    }

    /** The assertion of that number with its text, or null. */
    public static Assertion numbered(DatabaseSession session,
                                     int assertionNo) {
        Assertion asked = new Assertion();
        asked.setAssertionNo(assertionNo);
        Assertion assertion = (Assertion) session.queryOne(
                "assertion.numbered", asked, Assertion.class);
        if (assertion == null) {
            return null;
        }
        assertion.setBody(text(session, assertionNo));
        return assertion;
    }

    /** The text of the assertion of that number, its parts joined. */
    public static String text(DatabaseSession session, int assertionNo) {
        AssertionPart asked = new AssertionPart();
        asked.setAssertionNo(assertionNo);
        List parts = session.query("assertionPart.of", asked,
                                   AssertionPart.class);
        StringBuffer text = new StringBuffer();
        for (int i = 0; i < parts.size(); i++) {
            text.append(((AssertionPart) parts.get(i)).getBody());
        }
        return text.toString();
    }
}
