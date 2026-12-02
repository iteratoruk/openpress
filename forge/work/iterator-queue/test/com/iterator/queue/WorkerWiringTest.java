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

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

import junit.framework.TestCase;

import com.iterator.container.Program;
import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * A worker run as a program, from a wiring such as doc/queue.txt
 * gives.  Section numbers are those of that note.
 */
public class WorkerWiringTest extends TestCase {

    private WorkTable table;
    private Database database;
    private File directory;
    private File stopFile;
    private Thread running;
    private String trouble;

    public WorkerWiringTest(String name) {
        super(name);
    }

    // JUnit 2 declares setUp and tearDown without a throws clause.
    protected void setUp() {
        try {
            table = new WorkTable();
            database = table.database();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
        RecordingConsumer.forget();
        directory = new File("/tmp/worker-wiring-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        stopFile = new File(directory, "stop");
    }

    protected void tearDown() {
        try {
            if (running != null && running.isAlive()) {
                new FileWriter(stopFile).close();
                running.join(20000);
            }
            String[] files = directory.list();
            for (int i = 0; i < files.length; i++) {
                new File(directory, files[i]).delete();
            }
            directory.delete();
            table.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private String wiring() {
        return "// The worker of the mail queue.\n"
            + "{\n"
            + "  driver: { class: \"postgresql.Driver\" },\n"
            + "  pool: { class: \"com.iterator.sql.ConnectionPool\",\n"
            + "          args: [\"jdbc:postgresql://127.0.0.1/openpress_test\",\n"
            + "                 \"openpress\", \"password\", 1],\n"
            + "          stop: \"close\" },\n"
            + "  binder: { class: \"com.iterator.bind.Binder\",\n"
            + "            args: [{ class: \"com.iterator.sql.PostgresConverters\",\n"
            + "                     method: \"registry\" }] },\n"
            + "  mapper: { class: \"com.iterator.sql.Mapper\",\n"
            + "            args: [[{ class: \"com.iterator.queue.JobQueue\",\n"
            + "                      method: \"statements\" }],\n"
            + "                   { ref: \"binder\" }] },\n"
            + "  database: { class: \"com.iterator.sql.Database\",\n"
            + "              args: [{ ref: \"pool\" }, { ref: \"mapper\" }] },\n"
            + "  log: { class: \"com.iterator.commons.log.Log\",\n"
            + "         args: [\"queue.mail\",\n"
            + "                { class: \"com.iterator.commons.log.Level\",\n"
            + "                  method: \"named\", args: [\"info\"] },\n"
            + "                [{ class: \"com.iterator.commons.log.DailyFile\",\n"
            + "                   args: [{ class: \"java.io.File\",\n"
            + "                            args: [\"" + directory.getPath()
            + "\"] },\n"
            + "                          \"mail-worker\"] }]] },\n"
            + "  // Three attempts at a job, a minute apart.\n"
            + "  claimer: { class: \"com.iterator.queue.Claimer\",\n"
            + "             args: [{ ref: \"database\" }, \"mail\", 3, 60] },\n"
            + "  consumer: { class: \"com.iterator.queue.RecordingConsumer\" },\n"
            + "  worker: { class: \"com.iterator.queue.QueueWorker\",\n"
            + "            args: [{ ref: \"claimer\" }, { ref: \"consumer\" },\n"
            + "                   200, { ref: \"log\" }],\n"
            + "            start: \"start\", stop: \"stop\" }\n"
            + "}\n";
    }

    private void put(final String body) {
        database.transact(new Work() {
            public Object run(DatabaseSession session) {
                Job job = new Job();
                job.setBody(body);
                new JobQueue("mail").put(session, job);
                return null;
            }
        });
    }

    /** Everything in the one log file, without dates and times. */
    private String log() throws IOException {
        String[] files = directory.list();
        for (int i = 0; i < files.length; i++) {
            if (files[i].startsWith("mail-worker.")) {
                BufferedReader lines = new BufferedReader(
                        new FileReader(new File(directory, files[i])));
                StringBuffer log = new StringBuffer();
                for (String line = lines.readLine(); line != null;
                        line = lines.readLine()) {
                    log.append(line.substring(24)).append('\n');
                }
                lines.close();
                return log.toString();
            }
        }
        return "no log file";
    }

    /** 7.1, 7.2, 7.3 */
    public void testAWiringRunsAWorkerUntilItsStopFileAppears()
            throws Exception {
        File wiring = new File(directory, "wiring");
        FileWriter writer = new FileWriter(wiring);
        writer.write(wiring());
        writer.close();
        final Program program = new Program(wiring, stopFile, 200);
        running = new Thread() {
            public void run() {
                try {
                    program.run();
                } catch (RuntimeException e) {
                    trouble = e.toString();
                }
            }
        };
        put("a");
        running.start();
        assertEquals(trouble, "[a]", RecordingConsumer.after(1));
        put("b");
        assertEquals("[a, b]", RecordingConsumer.after(2));

        new FileWriter(stopFile).close();
        running.join(20000);

        assert("the program did not end", !running.isAlive());
        assert(trouble, trouble == null);
        assert("the stop file is still there", !stopFile.exists());
        assertEquals("a|done\nb|done", table.found(
                "select body, state from job order by sequence"));
        assertEquals("INFO    queue.mail started\n"
                     + "INFO    queue.mail job 1 done\n"
                     + "INFO    queue.mail job 2 done\n"
                     + "INFO    queue.mail stopped\n", log());
    }
}
