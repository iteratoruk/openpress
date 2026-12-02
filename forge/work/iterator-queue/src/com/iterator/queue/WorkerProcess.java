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

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

import com.iterator.bind.Binder;
import com.iterator.commons.log.DailyFile;
import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.commons.log.Syslog;
import com.iterator.sql.ConnectionPool;
import com.iterator.sql.Database;
import com.iterator.sql.Mapper;
import com.iterator.sql.PostgresConverters;

/**
 * A worker as a process of its own: the worker of one queue, its
 * connection to the database and its log, made from a file of
 * settings.
 *
 * <pre>
 *     java com.iterator.queue.WorkerProcess /etc/openpress/mail-worker
 * </pre>
 *
 * <p>It is stopped by making its stop file.  It then finishes the
 * job it has in hand, removes the file to say that it has, and
 * ends.  (This Java cannot be told that the process is being
 * killed; a worker killed leaves its job claimed, to be done again.)
 */
public class WorkerProcess {

    private Properties settings;
    private String name;
    private String queue;
    private Consumer consumer;
    private ConnectionPool pool;
    private int attempts;
    private int retrySeconds;
    private long pause;
    private File stopFile;
    private Log log;

    /**
     * @exception IllegalArgumentException if a setting is missing or
     *            will not do; the message names it
     */
    public WorkerProcess(Properties settings) {
        this.settings = settings;
        name = setting("name");
        queue = setting("queue");
        consumer = (Consumer) made("consumer", Consumer.class);
        classOf("database.driver");
        // The worker does one thing at a time.
        pool = new ConnectionPool(setting("database.url"),
                setting("database.user"), setting("database.password"), 1);
        attempts = number("attempts");
        retrySeconds = number("retry.seconds");
        pause = number("pause.millis");
        stopFile = new File(setting("stop.file"));
        log = new Log(name, level("log.level"), destinations());
    }

    /** Does the jobs of the queue until the stop file appears. */
    public void run() {
        // One left from before would stop us before we had begun.
        stopFile.delete();
        Database database = new Database(pool, new Mapper(
                JobQueue.statements(),
                new Binder(PostgresConverters.registry())));
        QueueWorker worker = new QueueWorker(
                new Claimer(database, queue, attempts, retrySeconds),
                consumer, pause, log.named("queue." + queue));
        Thread thread = new Thread(worker, name);
        log.info("started on the queue " + queue);
        thread.start();
        try {
            while (!stopFile.exists()) {
                Thread.sleep(pause);
            }
            worker.stop();
            thread.join();
        } catch (InterruptedException e) {
            worker.stop();
        }
        pool.close();
        log.info("stopped");
        stopFile.delete();
    }

    private Destination[] destinations() {
        Destination file = new DailyFile(new File(setting("log.directory")),
                                         name);
        String host = settings.getProperty("syslog.host");
        if (host == null) {
            return new Destination[] {file};
        }
        try {
            return new Destination[] {file, new Syslog(host, Syslog.PORT,
                    Syslog.LOCAL0, name, Level.WARNING)};
        } catch (IOException e) {
            throw new IllegalArgumentException("the setting syslog.host: "
                                               + e);
        }
    }

    private String setting(String key) {
        String value = settings.getProperty(key);
        if (value == null || value.trim().length() == 0) {
            throw new IllegalArgumentException("the setting " + key
                                               + " is missing");
        }
        return value.trim();
    }

    private int number(String key) {
        String value = setting(key);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("the setting " + key
                    + " is not a number: " + value);
        }
    }

    private Level level(String key) {
        try {
            return Level.named(setting(key));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("the setting " + key + ": "
                                               + e.getMessage());
        }
    }

    private Class classOf(String key) {
        String name = setting(key);
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("the setting " + key
                    + ": there is no class " + name);
        }
    }

    /** An object of the class a setting names. */
    private Object made(String key, Class kind) {
        Class named = classOf(key);
        if (!kind.isAssignableFrom(named)) {
            throw new IllegalArgumentException("the setting " + key + ": "
                    + named.getName() + " is not a " + kind.getName());
        }
        try {
            return named.newInstance();
        } catch (Exception e) {
            throw new IllegalArgumentException("the setting " + key + ": "
                    + named.getName() + " cannot be made: " + e);
        }
    }

    /**
     * Runs a worker.  The one argument is the file of settings.  The
     * exit status is 0 when the worker was stopped by its stop file,
     * 2 when the settings would not do.
     */
    public static void main(String[] arguments) {
        if (arguments.length != 1) {
            System.err.println("usage: java " + WorkerProcess.class.getName()
                               + " SETTINGS-FILE");
            System.exit(2);
        }
        Properties settings = new Properties();
        try {
            FileInputStream in = new FileInputStream(arguments[0]);
            try {
                settings.load(in);
            } finally {
                in.close();
            }
            new WorkerProcess(settings).run();
        } catch (IOException e) {
            System.err.println(arguments[0] + ": " + e);
            System.exit(2);
        } catch (IllegalArgumentException e) {
            System.err.println(arguments[0] + ": " + e.getMessage());
            System.exit(2);
        }
        System.exit(0);
    }
}
