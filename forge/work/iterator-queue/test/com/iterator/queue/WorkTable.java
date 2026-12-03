/*
 * iterator-queue: work to be done later, kept in a table.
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
package com.iterator.queue;

import java.io.StringReader;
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
 * For the tests: the work table in the scratch database, made from
 * the library's own change, and an onlooker's connection to it.
 */
class WorkTable {

    private static final String URL =
            "jdbc:postgresql://127.0.0.1/openpress_test";

    private Connection onlooker;
    private ConnectionPool pool;

    WorkTable() throws Exception {
        Class.forName("postgresql.Driver");
        onlooker = DriverManager.getConnection(URL, "openpress", "password");
        drop();
        pool = new ConnectionPool(URL, "openpress", "password", 1);
        new DatabaseMigrator(pool, "queue", JobQueue.changes()).migrate();
    }

    /** A database whose mapper has the library's statements. */
    Database database() {
        return new Database(pool, new Mapper(
                new StatementFile[] {JobQueue.statements()},
                new Binder(PostgresConverters.registry())));
    }

    void close() throws SQLException {
        pool.close();
        drop();
        onlooker.close();
    }

    private void drop() {
        try {
            run("drop table job");
        } catch (SQLException thereWasNone) {
        }
        try {
            run("drop table schema_change");
        } catch (SQLException thereWasNone) {
        }
        try {
            run("drop sequence job_sequence_seq");
        } catch (SQLException thereWasNone) {
        }
    }

    void run(String sql) throws SQLException {
        Statement statement = onlooker.createStatement();
        try {
            statement.executeUpdate(sql);
        } finally {
            statement.close();
        }
    }

    /**
     * What the onlooker finds: the columns of each row joined by
     * bars, the rows by new lines.
     */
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
