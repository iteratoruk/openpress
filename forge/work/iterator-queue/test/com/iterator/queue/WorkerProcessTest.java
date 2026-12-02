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
import java.util.Properties;

import junit.framework.TestCase;

import com.iterator.sql.Database;
import com.iterator.sql.DatabaseSession;
import com.iterator.sql.Work;

/**
 * A worker run as a process would run it.  Section numbers are
 * those of the note doc/queue.txt.
 */
public class WorkerProcessTest extends TestCase {

    private WorkTable table;
    private Database database;
    private File directory;
    private File stopFile;
    private Properties settings;
    private Thread process;

    public WorkerProcessTest(String name) {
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
        directory = new File("/tmp/worker-process-test-"
                             + System.currentTimeMillis());
        directory.mkdir();
        stopFile = new File(directory, "stop");
        settings = new Properties();
        settings.put("name", "mail-worker");
        settings.put("queue", "mail");
        settings.put("consumer", "com.iterator.queue.RecordingConsumer");
        settings.put("database.driver", "postgresql.Driver");
        settings.put("database.url",
                     "jdbc:postgresql://127.0.0.1/openpress_test");
        settings.put("database.user", "openpress");
        settings.put("database.password", "password");
        settings.put("attempts", "3");
        settings.put("retry.seconds", "60");
        settings.put("pause.millis", "200");
        settings.put("log.directory", directory.getPath());
        settings.put("log.level", "info");
        settings.put("stop.file", stopFile.getPath());
    }

    protected void tearDown() {
        try {
            if (process != null && process.isAlive()) {
                touch(stopFile);
                process.join(20000);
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

    private static void touch(File file) throws IOException {
        new FileWriter(file).close();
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

    private void start() {
        final WorkerProcess made = new WorkerProcess(settings);
        process = new Thread() {
            public void run() {
                made.run();
            }
        };
        process.start();
    }

    /** Everything in the log directory's one log file. */
    private String log() throws IOException {
        String[] files = directory.list();
        for (int i = 0; i < files.length; i++) {
            if (files[i].startsWith("mail-worker.")
                    && files[i].endsWith(".log")) {
                BufferedReader lines = new BufferedReader(
                        new FileReader(new File(directory, files[i])));
                StringBuffer log = new StringBuffer();
                for (String line = lines.readLine(); line != null;
                        line = lines.readLine()) {
                    // Without the date and time.
                    log.append(line.substring(24)).append('\n');
                }
                lines.close();
                return log.toString();
            }
        }
        return "no log file";
    }

    /** 7.1, 7.2, 7.3, 7.5 */
    public void testItDoesJobsUntilTheStopFileAppearsThenRemovesItAndEnds()
            throws Exception {
        put("a");
        start();
        assertEquals("[a]", RecordingConsumer.after(1));
        put("b");
        assertEquals("[a, b]", RecordingConsumer.after(2));

        touch(stopFile);
        process.join(20000);

        assert("the process did not end", !process.isAlive());
        assert("the stop file is still there", !stopFile.exists());
        assertEquals("a|done\nb|done", table.found(
                "select body, state from job order by sequence"));
        assertEquals("INFO    mail-worker started on the queue mail\n"
                     + "INFO    queue.mail job 1 done\n"
                     + "INFO    queue.mail job 2 done\n"
                     + "INFO    mail-worker stopped\n", log());
    }

    /** 7.3 */
    public void testAStopFileLeftFromBeforeIsRemovedAtTheStart()
            throws Exception {
        touch(stopFile);
        put("a");

        start();

        assertEquals("[a]", RecordingConsumer.after(1));
        assert("the process ended", process.isAlive());
    }

    /** 7.1 */
    public void testASettingThatIsMissingIsNamed() {
        settings.remove("database.url");
        try {
            new WorkerProcess(settings);
            fail("made without a database");
        } catch (IllegalArgumentException e) {
            assertEquals("the setting database.url is missing",
                         e.getMessage());
        }
    }

    /** 7.1 */
    public void testANumberThatIsNotOneIsNamed() {
        settings.put("attempts", "several");
        try {
            new WorkerProcess(settings);
            fail("made with several attempts");
        } catch (IllegalArgumentException e) {
            assertEquals("the setting attempts is not a number: several",
                         e.getMessage());
        }
    }

    /** 7.1 */
    public void testTheConsumerMustBeAConsumerThatCanBeMade() {
        settings.put("consumer", "com.iterator.queue.Job");
        try {
            new WorkerProcess(settings);
            fail("made with a consumer that is not one");
        } catch (IllegalArgumentException e) {
            assertEquals("the setting consumer: com.iterator.queue.Job is"
                         + " not a com.iterator.queue.Consumer",
                         e.getMessage());
        }
        settings.put("consumer", "com.iterator.queue.NoSuch");
        try {
            new WorkerProcess(settings);
            fail("made with a consumer that does not exist");
        } catch (IllegalArgumentException e) {
            assertEquals("the setting consumer: there is no class"
                         + " com.iterator.queue.NoSuch", e.getMessage());
        }
    }
}
