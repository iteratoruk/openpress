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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import com.iterator.bind.Binder;

/**
 * Brings the tables of a database up to what the program expects,
 * by applying the changes it has not had (note doc/sql-6.txt).
 *
 * <pre>
 *     DatabaseMigrator migrator = new DatabaseMigrator(pool, "openpress",
 *             new SchemaChange[] {
 *                 SchemaChange.beside(Works.class, "001-works.sql"),
 *                 SchemaChange.beside(Works.class, "002-keywords.sql") });
 *     migrator.migrate();     // at installation
 *     migrator.check();       // when the program starts
 * </pre>
 *
 * The database keeps the record of what it has had in the table
 * schema_change.
 */
public class DatabaseMigrator {

    private ConnectionPool pool;
    private String series;
    private SchemaChange[] changes;
    private Binder binder = new Binder(PostgresConverters.registry());
    private StatementFile own;

    /**
     * @param series the name the changes go by in the record
     * @param changes the changes, numbered from 1 without a gap
     * @exception IllegalArgumentException if they are not so numbered
     */
    public DatabaseMigrator(ConnectionPool pool, String series,
                            SchemaChange[] changes) {
        for (int i = 0; i < changes.length; i++) {
            if (changes[i].getNumber() != i + 1) {
                throw new IllegalArgumentException("the changes of " + series
                        + " are not numbered from 1 without a gap: "
                        + changes[i] + " stands in place " + (i + 1));
            }
        }
        this.pool = pool;
        this.series = series;
        this.changes = changes;
        this.own = ownStatements();
    }

    /**
     * The changes the database has not had, lowest number first.
     *
     * @exception IllegalStateException if the database has had a
     *            change the program does not know
     */
    public List pending() {
        return pending(applied());
    }

    /**
     * Applies the changes the database has not had.
     *
     * @return how many were applied
     * @exception IllegalStateException if the database has had a
     *            change the program does not know; nothing is done
     * @exception DatabaseException if a statement of a change
     *            fails; nothing of that change remains and those
     *            before it stand
     */
    public int migrate() {
        pending(applied());
        makeRecord();
        int applied = 0;
        for (int i = 0; i < changes.length; i++) {
            if (apply(changes[i])) {
                applied++;
            }
        }
        return applied;
    }

    /**
     * Fails unless the database has had exactly the program's
     * changes.  Changes nothing.
     *
     * @exception IllegalStateException saying how they differ
     */
    public void check() {
        List pending = pending(applied());
        if (pending.size() > 0) {
            StringBuffer names = new StringBuffer();
            for (int i = 0; i < pending.size(); i++) {
                names.append(i == 0 ? "" : ", ").append(pending.get(i));
            }
            throw new IllegalStateException("the database has not had "
                    + names + " of " + series);
        }
    }

    /** What the record holds of the series; nothing if no record. */
    private List applied() {
        return (List) own().transact(new Work() {
            public Object run(DatabaseSession session) {
                return read(session);
            }
        });
    }

    private List read(DatabaseSession session) {
        AppliedChange record = (AppliedChange) session.queryOne(
                "migrator.recordExists", null, AppliedChange.class);
        if (record.getNumber() == 0) {
            return new ArrayList();
        }
        return session.query("migrator.applied", asked(), AppliedChange.class);
    }

    private void makeRecord() {
        own().transact(new Work() {
            public Object run(DatabaseSession session) {
                AppliedChange record = (AppliedChange) session.queryOne(
                        "migrator.recordExists", null, AppliedChange.class);
                if (record.getNumber() == 0) {
                    session.update("migrator.makeRecord", null);
                }
                return null;
            }
        });
    }

    /**
     * Applies one change unless the database has had it.  The record
     * is locked meanwhile, and looked at again under the lock, for
     * another program may have been at work.
     */
    private boolean apply(final SchemaChange change) {
        Database database = new Database(pool, new Mapper(
                new StatementFile[] { own, change.getStatements() }, binder));
        Object applied = database.transact(new Work() {
            public Object run(DatabaseSession session) {
                session.update("migrator.lock", null);
                if (!pending(read(session)).contains(change)) {
                    return Boolean.FALSE;
                }
                String[] names = change.getStatements().getNames();
                for (int i = 0; i < names.length; i++) {
                    try {
                        session.update(names[i], null);
                    } catch (DatabaseException e) {
                        throw new DatabaseException(series + ", " + change
                                + ", statement " + names[i] + ": "
                                + e.getMessage(), e.getSQLException());
                    }
                }
                AppliedChange record = asked();
                record.setNumber(change.getNumber());
                record.setName(change.getName());
                session.update("migrator.record", record);
                return Boolean.TRUE;
            }
        });
        return applied == Boolean.TRUE;
    }

    /** The program's changes that are not among those applied. */
    private List pending(List applied) {
        for (int i = 0; i < applied.size(); i++) {
            AppliedChange had = (AppliedChange) applied.get(i);
            if (had.getNumber() < 1 || had.getNumber() > changes.length) {
                throw new IllegalStateException("the database has had change "
                        + had.getNumber() + " (" + had.getName() + ") of "
                        + series + ", which this program does not know;"
                        + " the program is older than its tables");
            }
            SchemaChange ours = changes[had.getNumber() - 1];
            if (!ours.getName().equals(had.getName())) {
                throw new IllegalStateException("the database had change "
                        + had.getNumber() + " of " + series + " as "
                        + had.getName() + ", and the program calls it "
                        + ours.getName());
            }
        }
        List pending = new ArrayList();
        for (int i = 0; i < changes.length; i++) {
            boolean had = false;
            for (int j = 0; j < applied.size(); j++) {
                had = had || ((AppliedChange) applied.get(j)).getNumber()
                        == changes[i].getNumber();
            }
            if (!had) {
                pending.add(changes[i]);
            }
        }
        return pending;
    }

    private AppliedChange asked() {
        AppliedChange asked = new AppliedChange();
        asked.setSeries(series);
        return asked;
    }

    private Database own() {
        return new Database(pool, new Mapper(own, binder));
    }

    private static StatementFile ownStatements() {
        InputStream in =
                DatabaseMigrator.class.getResourceAsStream("migrator.sql");
        if (in == null) {
            throw new IllegalStateException("migrator.sql is not with the"
                    + " classes of iterator-sql");
        }
        try {
            try {
                return new StatementFile(new InputStreamReader(in));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException("migrator.sql: " + e);
        }
    }
}
