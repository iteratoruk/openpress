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
package org.openpress.work;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import com.iterator.bind.Binder;
import com.iterator.queue.JobQueue;
import com.iterator.sql.ConnectionPool;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseMigrator;
import com.iterator.sql.Mapper;
import com.iterator.sql.PostgresConverters;
import com.iterator.sql.StatementFile;

import org.openpress.Tables;
import org.openpress.account.Accounts;

/**
 * For the tests: the tables of works made afresh in the scratch
 * database from the schema, an empty file store, a directory of
 * files to hand in, and an onlooker's connection.
 */
public class Scratch {

    private static final String URL =
            "jdbc:postgresql://127.0.0.1/openpress_test";

    private static final String[] TABLES = {
        "op_work", "op_revision", "op_byline", "op_file", "op_work_event",
        "op_person", "op_account", "op_account_event", "op_registration",
        "op_sign_in_attempt", "op_password_reset",
        "op_journal", "op_journal_editor", "op_submission",
        "op_typesetting", "op_review_request",
        "op_assertion", "op_assertion_text", "op_review",
        "op_decision", "op_reply", "op_passing",
        "op_issue", "op_article",
        "op_correction", "op_correction_outcome",
        "op_withdrawal", "op_release", "op_retraction",
        "op_withholding", "op_cited_handle",
        "op_person_handle", "op_identification",
        "op_proposal", "op_claim", "op_claim_outcome",
        "op_objection", "op_objection_outcome",
        "op_record_claim", "op_record_claim_outcome", "op_same_person",
        "op_sameness", "op_difference",
        "op_refusal", "job", "schema_change"
    };

    private static final String[] SEQUENCES = {
        "op_work_number", "op_work_event_sequence_seq",
        "op_person_number", "op_account_number",
        "op_account_event_sequence_seq",
        "op_registration_number", "op_sign_in_number",
        "op_password_reset_number", "op_journal_number",
        "op_typesetting_number", "op_review_request_number",
        "op_assertion_number", "op_issue_number",
        "op_person_handle_number", "op_identification_number",
        "op_proposal_number", "op_claim_number", "op_objection_number",
        "op_record_claim_number", "op_sameness_number",
        "job_sequence_seq"
    };

    private Connection onlooker;
    private ConnectionPool pool;
    private Database database;
    private File root;
    private File desk;

    public Scratch() throws Exception {
        Class.forName("postgresql.Driver");
        onlooker = DriverManager.getConnection(URL, "openpress", "password");
        drop();
        pool = new ConnectionPool(URL, "openpress", "password", 2);
        new DatabaseMigrator(pool, "openpress", Tables.changes()).migrate();
        new DatabaseMigrator(pool, "queue", JobQueue.changes()).migrate();
        long now = System.currentTimeMillis();
        root = new File("/tmp/works-test-" + now + "-store");
        desk = new File("/tmp/works-test-" + now + "-desk");
        desk.mkdir();
    }

    /**
     * The database, the same one however often it is asked for: to
     * make it is to read every statement file, and a test asks once
     * for each thing it makes.
     */
    public Database database() {
        if (database == null) {
            database = made();
        }
        return database;
    }

    private Database made() {
        return new Database(pool, new Mapper(
                new StatementFile[] {
                    Works.statements(), Accounts.statements(),
                    org.openpress.account.SignIns.statements(),
                    org.openpress.account.Resets.statements(),
                    org.openpress.journal.Journals.statements(),
                    org.openpress.journal.Submissions.statements(),
                    org.openpress.journal.Reviews.statements(),
                    org.openpress.assertion.Assertions.statements(),
                    org.openpress.journal.Decisions.statements(),
                    org.openpress.journal.Revisions.statements(),
                    org.openpress.journal.Passings.statements(),
                    org.openpress.journal.Issues.statements(),
                    org.openpress.journal.Corrections.statements(),
                    org.openpress.journal.Withdrawals.statements(),
                    org.openpress.journal.Retractions.statements(),
                    org.openpress.journal.Withholdings.statements(),
                    org.openpress.typeset.Typesettings.statements(),
                    org.openpress.citation.Citations.statements(),
                    org.openpress.identity.Identities.statements(),
                    JobQueue.statements(),
                },
                new Binder(PostgresConverters.registry())));
    }

    /** The root of the file store. */
    public File root() {
        return root;
    }

    /** A file on the author's desk, holding that text. */
    public File written(String name, String text) {
        try {
            File file = new File(desk, name);
            FileWriter writer = new FileWriter(file);
            writer.write(text);
            writer.close();
            return file;
        } catch (IOException e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** A file on the author's desk that is not there. */
    File missing(String name) {
        return new File(desk, name);
    }

    public void close() throws SQLException {
        pool.close();
        drop();
        onlooker.close();
        remove(root);
        remove(desk);
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }

    private void drop() {
        for (int i = 0; i < TABLES.length; i++) {
            try {
                run("drop table " + TABLES[i]);
            } catch (SQLException thereWasNone) {
            }
        }
        for (int i = 0; i < SEQUENCES.length; i++) {
            try {
                run("drop sequence " + SEQUENCES[i]);
            } catch (SQLException thereWasNone) {
            }
        }
    }

    /** @return how many rows it says it changed */
    public int run(String sql) throws SQLException {
        Statement statement = onlooker.createStatement();
        try {
            return statement.executeUpdate(sql);
        } finally {
            statement.close();
        }
    }

    /**
     * What the onlooker finds: the columns of each row joined by
     * bars, the rows by new lines.
     */
    public String found(String sql) throws SQLException {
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
