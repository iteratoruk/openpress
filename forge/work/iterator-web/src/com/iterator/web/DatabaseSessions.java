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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.commons.secret.Secret;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.SchemaChange;
import com.iterator.sql.StatementFile;
import com.iterator.sql.Work;

/**
 * Sessions kept in the database, in the table web_session, so that
 * the web servers hold nothing and any of them can answer any
 * request.  In a wiring:
 *
 * <pre>
 *     sessions: { class: "com.iterator.web.DatabaseSessions",
 *                 args: [{ ref: "database" }, 28800] },
 * </pre>
 *
 * The mapper of the database must have been given statements(), and
 * the database's migrator changes().  From cron, to remove the
 * sessions that have ended:
 *
 * <pre>
 *     java com.iterator.container.Command WIRING-FILE sessions sweep
 * </pre>
 */
public class DatabaseSessions implements Sessions {

    private Database database;
    private String idle;

    /**
     * Making this takes some twelve seconds the first time in a
     * program, while the random generator finds its seed.
     *
     * @param idleSeconds how long a session may go unused before it
     *        has ended
     */
    public DatabaseSessions(Database database, int idleSeconds) {
        this.database = database;
        this.idle = idleSeconds + " seconds";
        Secret.ready();
    }

    /** The statements used here, for the mapper of the database. */
    public static StatementFile statements() {
        InputStream in = DatabaseSessions.class.getResourceAsStream("web.sql");
        if (in == null) {
            throw new IllegalStateException("web.sql is not with the classes"
                                            + " of iterator-web");
        }
        try {
            try {
                return new StatementFile(new InputStreamReader(in));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException("web.sql: " + e);
        }
    }

    /**
     * The changes that make the table, for a migrator of the series
     * "web".
     */
    public static SchemaChange[] changes() {
        return new SchemaChange[] {
            SchemaChange.beside(DatabaseSessions.class, "001-sessions.sql"),
        };
    }

    /**
     * The session of an identifier, if it is there and has not been
     * idle beyond the limit.  Finding it is a use of it, written
     * down if the last one written is more than a minute old.
     */
    public Session find(final String identifier) {
        final StoredSession asked = new StoredSession();
        asked.setIdentifier(identifier);
        asked.setIdle(idle);
        StoredSession found = (StoredSession) database.transact(new Work() {
            public Object run(DatabaseSession session) {
                StoredSession row = (StoredSession) session.queryOne(
                        "session.find", asked, StoredSession.class);
                if (row != null && row.isStale()) {
                    session.update("session.used", asked);
                }
                return row;
            }
        });
        if (found == null) {
            return null;
        }
        return new Session(identifier,
                           new HashMap(ObjectLiteral.read(found.getTexts())),
                           false);
    }

    public Session begin() {
        return new Session(Secret.next(), new HashMap(), true);
    }

    public void store(Session session) {
        final StoredSession stored = new StoredSession();
        stored.setIdentifier(session.getIdentifier());
        stored.setTexts(ObjectLiteral.write(session.texts()));
        final String statement = session.isEnded() ? "session.end"
                : session.isNew() ? "session.begin" : "session.keep";
        database.transact(new Work() {
            public Object run(DatabaseSession within) {
                within.update(statement, stored);
                return null;
            }
        });
        session.stored();
    }

    /**
     * Removes the sessions that have been idle beyond the limit.
     * It does not say how many: the JDBC driver of PostgreSQL 6.5
     * answers 1 for every DELETE, whatever was deleted.
     */
    public void sweep() {
        final StoredSession asked = new StoredSession();
        asked.setIdle(idle);
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("session.sweep", asked);
                return null;
            }
        });
    }
}
