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

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import com.iterator.bind.Binder;
import com.iterator.sql.ConnectionPool;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseMigrator;
import com.iterator.sql.Mapper;
import com.iterator.sql.PostgresConverters;
import com.iterator.sql.StatementFile;

/**
 * The table of sessions, made new in the scratch database for a
 * test, with an onlooker's connection for seeing and meddling.
 */
class SessionTable {

    private static final String URL =
            "jdbc:postgresql://127.0.0.1/openpress_test";

    private Connection onlooker;
    private ConnectionPool pool;

    SessionTable() throws Exception {
        Class.forName("postgresql.Driver");
        onlooker = DriverManager.getConnection(URL, "openpress", "password");
        drop();
        pool = new ConnectionPool(URL, "openpress", "password", 2);
        new DatabaseMigrator(pool, "web", DatabaseSessions.changes())
                .migrate();
    }

    Database database() {
        return new Database(pool, new Mapper(
                new StatementFile[] {DatabaseSessions.statements()},
                new Binder(PostgresConverters.registry())));
    }

    void close() throws SQLException {
        pool.close();
        drop();
        onlooker.close();
    }

    private void drop() {
        String[] tables = {"web_session", "schema_change"};
        for (int i = 0; i < tables.length; i++) {
            try {
                run("drop table " + tables[i]);
            } catch (SQLException thereWasNone) {
            }
        }
    }

    /** Makes a session's last use that many seconds longer ago. */
    void age(String identifier, int seconds) throws SQLException {
        int aged = run("update web_session set last_used = last_used - '"
                + seconds + " seconds'::timespan where identifier = '"
                + identifier + "'");
        if (aged != 1) {
            throw new IllegalStateException("no session " + identifier);
        }
    }

    /** Whether a session was last used within the last 20 seconds. */
    boolean usedJustNow(String identifier) throws SQLException {
        return "1".equals(found("select count(*) from web_session where"
                + " identifier = '" + identifier
                + "' and last_used > 'now'::datetime"
                + " - '20 seconds'::timespan"));
    }

    int run(String sql) throws SQLException {
        Statement statement = onlooker.createStatement();
        try {
            return statement.executeUpdate(sql);
        } finally {
            statement.close();
        }
    }

    /** The columns of each row joined by bars, the rows by new lines. */
    String found(String sql) throws SQLException {
        Statement statement = onlooker.createStatement();
        try {
            ResultSet rows = statement.executeQuery(sql);
            int columns = rows.getMetaData().getColumnCount();
            StringBuffer found = new StringBuffer();
            while (rows.next()) {
                if (found.length() > 0) {
                    found.append('\n');
                }
                for (int i = 1; i <= columns; i++) {
                    found.append(i > 1 ? "|" : "").append(rows.getString(i));
                }
            }
            return found.toString();
        } finally {
            statement.close();
        }
    }
}
