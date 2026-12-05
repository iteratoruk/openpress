/*
 * iterator-mail: a message, and the sending of it by mail.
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
package com.iterator.mail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A mail system for tests: it listens on a port of its own choosing,
 * takes one connection, answers as RFC 821 says unless told to answer
 * otherwise, and keeps every line it was sent.
 */
public class FakeRelay implements Runnable {

    private final ServerSocket listening;

    private final Map answers = new HashMap();

    private final List lines = new ArrayList();

    private String greeting = "220 relay.example.org ready";

    private boolean silent;

    private boolean closedByCaller;

    private boolean finished;

    private Thread thread;

    public FakeRelay() throws IOException {
        listening = new ServerSocket(0);
    }

    public int port() {
        return listening.getLocalPort();
    }

    /** Has the relay greet its caller with this and not with 220. */
    public void greetWith(String answer) {
        greeting = answer;
    }

    /** Has the relay give this answer to the command that begins so. */
    public void answer(String command, String answer) {
        answers.put(command, answer);
    }

    /** Has the relay answer nothing after its greeting. */
    public void fallSilent() {
        silent = true;
    }

    public void start() {
        thread = new Thread(this, "fake relay");
        thread.setDaemon(true);
        thread.start();
    }

    /** The lines that were sent, once the caller has gone. */
    public synchronized List lines() throws InterruptedException {
        long until = System.currentTimeMillis() + 20000;
        while (!finished && System.currentTimeMillis() < until) {
            wait(1000);
        }
        if (!finished) {
            throw new IllegalStateException("the caller has not gone: " + lines);
        }
        return lines;
    }

    /** Whether the caller closed the connection, once it has gone. */
    public boolean closedByCaller() throws InterruptedException {
        lines();
        return closedByCaller;
    }

    public void run() {
        try {
            Socket socket = listening.accept();
            try {
                converse(socket);
            } finally {
                socket.close();
                listening.close();
            }
        } catch (IOException e) {
            // The caller went away in the middle; the lines say how far it got.
        }
        synchronized (this) {
            finished = true;
            notifyAll();
        }
    }

    private void converse(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "8859_1"));
        OutputStream out = socket.getOutputStream();
        say(out, greeting);
        boolean data = false;
        while (true) {
            String line = in.readLine();
            if (line == null) {
                closedByCaller = true;
                return;
            }
            synchronized (this) {
                lines.add(line);
            }
            if (silent) {
                continue;
            }
            if (data) {
                if (".".equals(line)) {
                    data = false;
                    say(out, answerTo(".", "250 taken"));
                }
                continue;
            }
            String answer;
            if (line.startsWith("DATA")) {
                answer = answerTo("DATA", "354 go on");
                data = answer.startsWith("354");
            } else if (line.startsWith("QUIT")) {
                say(out, answerTo("QUIT", "221 goodbye"));
                return;
            } else {
                answer = answerTo(line, "250 good");
            }
            say(out, answer);
        }
    }

    private String answerTo(String line, String otherwise) {
        Object[] commands = answers.keySet().toArray();
        for (int i = 0; i < commands.length; i++) {
            if (line.startsWith((String) commands[i])) {
                return (String) answers.get(commands[i]);
            }
        }
        return otherwise;
    }

    private void say(OutputStream out, String answer) throws IOException {
        out.write((answer + "\r\n").getBytes("8859_1"));
        out.flush();
    }
}
