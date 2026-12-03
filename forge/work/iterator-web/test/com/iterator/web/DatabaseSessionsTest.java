/*
 * iterator-web: answering requests from the web.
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
package com.iterator.web;

import junit.framework.TestCase;

/**
 * Note WEB-2, section 4: sessions kept in the database.
 */
public class DatabaseSessionsTest extends TestCase {

    /** Eight hours. */
    private static final int LIMIT = 28800;

    private SessionTable table;
    private DatabaseSessions sessions;

    public DatabaseSessionsTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
    protected void setUp() {
        try {
            table = new SessionTable();
            sessions = new DatabaseSessions(table.database(), LIMIT);
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            table.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Session stored(String name, String text) {
        Session session = sessions.begin();
        session.put(name, text);
        sessions.store(session);
        return session;
    }

    private String rows() throws Exception {
        return table.found("select count(*) from web_session");
    }

    /** 4.2 */
    public void testAnIdentifierIs128RandomBitsInHexadecimal() {
        String one = sessions.begin().getIdentifier();
        String other = sessions.begin().getIdentifier();
        assertEquals(32, one.length());
        for (int i = 0; i < one.length(); i++) {
            assert(one, "0123456789abcdef".indexOf(one.charAt(i)) >= 0);
        }
        assert(!one.equals(other));
    }

    /** 4.4 */
    public void testNothingIsWrittenWhenASessionIsBegun() throws Exception {
        Session begun = sessions.begin();
        assert(begun.isNew());
        assertEquals("0", rows());
    }

    /** 4.4, 4.5 */
    public void testASessionStoredIsFoundWithItsTexts() throws Exception {
        String awkward = "\"It's\" caf" + (char) 233 + " {a: 1}\n";
        Session session = sessions.begin();
        session.put("notice", "Saved.");
        session.put("awkward", awkward);
        sessions.store(session);
        assert(!session.isNew());
        assert(!session.isChanged());
        assertEquals("1", rows());

        Session found = sessions.find(session.getIdentifier());
        assertEquals(session.getIdentifier(), found.getIdentifier());
        assertEquals("Saved.", found.get("notice"));
        assertEquals(awkward, found.get("awkward"));
        assert(!found.isNew());
        assert(!found.isChanged());
    }

    /** 4.5 */
    public void testChangedTextsAreStoredAgain() throws Exception {
        String identifier = stored("notice", "Saved.").getIdentifier();
        Session found = sessions.find(identifier);
        found.remove("notice");
        found.put("token", "t1");
        sessions.store(found);
        assert(!found.isChanged());

        Session again = sessions.find(identifier);
        assert(again.get("notice") == null);
        assertEquals("t1", again.get("token"));
        assertEquals("1", rows());
    }

    /** 4.5 */
    public void testASessionHoldingNothingIsKeptToo() {
        Session session = sessions.begin();
        sessions.store(session);
        Session found = sessions.find(session.getIdentifier());
        assertNotNull("found", found);
        assert(found.get("notice") == null);
    }

    /** 4.6 */
    public void testAnEndedSessionIsRemoved() throws Exception {
        String identifier = stored("notice", "Saved.").getIdentifier();
        Session found = sessions.find(identifier);
        found.end();
        sessions.store(found);
        assert(sessions.find(identifier) == null);
        assertEquals("0", rows());
    }

    /** 4.3 */
    public void testWhatIsNoIdentifierFindsNothing() {
        stored("notice", "Saved.");
        assert(sessions.find("0123456789abcdef0123456789abcdef") == null);
        assert(sessions.find("") == null);
        assert(sessions.find("x' or 'a' = 'a") == null);
    }

    /** 4.8 */
    public void testTheTimeOfLastUseIsWrittenAtMostOnceAMinute()
            throws Exception {
        String identifier = stored("notice", "Saved.").getIdentifier();
        table.age(identifier, 30);
        assertNotNull("found", sessions.find(identifier));
        assert("written within the minute", !table.usedJustNow(identifier));

        table.age(identifier, 60);
        assertNotNull("found", sessions.find(identifier));
        assert("not written after it", table.usedJustNow(identifier));
    }

    /** 4.9 */
    public void testASessionIdleBeyondTheLimitIsNotFound() throws Exception {
        String identifier = stored("notice", "Saved.").getIdentifier();
        table.age(identifier, LIMIT - 60);
        assertNotNull("within the limit", sessions.find(identifier));

        // Finding it was a use of it.
        table.age(identifier, LIMIT - 60);
        assertNotNull("within the limit again", sessions.find(identifier));

        table.age(identifier, LIMIT + 1);
        assert(sessions.find(identifier) == null);
    }

    /** 4.10 */
    public void testSweepingRemovesWhatHasEnded() throws Exception {
        String old = stored("notice", "Old.").getIdentifier();
        String older = stored("notice", "Older.").getIdentifier();
        String fresh = stored("notice", "Fresh.").getIdentifier();
        table.age(old, LIMIT + 1);
        table.age(older, 3 * LIMIT);
        table.age(fresh, LIMIT - 60);
        assertEquals("3", rows());
        sessions.sweep();
        assertEquals(fresh, table.found("select identifier from web_session"));
        sessions.sweep();
        assertEquals("1", rows());
    }

    /** 4.11 */
    public void testTheTableIsChangeOneOfTheSeriesWeb() throws Exception {
        assertEquals("web|1|sessions", table.found(
                "select series, number, name from schema_change"));
    }
}
