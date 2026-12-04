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
import java.net.Socket;

/**
 * Hands messages to a mail system, the relay, by SMTP (RFC 821), one
 * connection to each message.  Note MAIL-1, section 6.
 */
public class SmtpMailer implements Mailer {

    private final String host;

    private final int port;

    private final String greeting;

    private final int secondsToWait;

    /**
     * @param host           the relay
     * @param port           its SMTP port, 25 as a rule
     * @param greeting       the name by which this machine greets it
     * @param secondsToWait  for any one answer
     */
    public SmtpMailer(String host, int port, String greeting, int secondsToWait) {
        this.host = host;
        this.port = port;
        this.greeting = greeting;
        this.secondsToWait = secondsToWait;
    }

    public void send(Message message) {
        String said = "nothing yet";
        Socket socket = null;
        try {
            socket = new Socket(host, port);
            socket.setSoTimeout(secondsToWait * 1000);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "8859_1"));
            OutputStream out = socket.getOutputStream();
            expect("220", in, said);
            said = say("HELO " + greeting, "250", in, out);
            said = say("MAIL FROM:<" + message.getFrom().getAddress() + ">", "250", in, out);
            Mailbox[] to = message.getTo();
            for (int i = 0; i < to.length; i++) {
                said = say("RCPT TO:<" + to[i].getAddress() + ">", "250", in, out);
            }
            said = say("DATA", "354", in, out);
            said = "the message";
            out.write(stuffed(message.written()).getBytes("8859_1"));
            say(".", "250", in, out);
            // The message is the relay's now, however it takes our leave.
            try {
                say("QUIT", "221", in, out);
            } catch (MailException e) {
            } catch (IOException e) {
            }
        } catch (IOException e) {
            throw new MailException(relay() + ": said " + said + ", and then: " + e);
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException e) {
                    // Nothing to be done about a line that will not close.
                }
            }
        }
    }

    private String relay() {
        return "relay " + host + ":" + port;
    }

    private String say(String line, String wanted, BufferedReader in, OutputStream out)
            throws IOException {
        out.write((line + "\r\n").getBytes("8859_1"));
        out.flush();
        expect(wanted, in, line);
        return line;
    }

    /** Reads an answer to its last line and insists on its number. */
    private void expect(String wanted, BufferedReader in, String said) throws IOException {
        StringBuffer answer = new StringBuffer();
        String line;
        do {
            line = in.readLine();
            if (line == null) {
                throw new IOException("the relay closed the connection");
            }
            if (answer.length() > 0) {
                answer.append(" / ");
            }
            answer.append(line);
        } while (line.length() > 3 && line.charAt(3) == '-');
        if (!line.startsWith(wanted)) {
            throw new MailException(relay() + ": said " + said + ", was answered " + answer);
        }
    }

    /** The written form with a full stop before each line that begins with one. */
    private static String stuffed(String written) {
        StringBuffer out = new StringBuffer(written.length() + 16);
        boolean atStart = true;
        for (int i = 0; i < written.length(); i++) {
            char c = written.charAt(i);
            if (atStart && c == '.') {
                out.append('.');
            }
            out.append(c);
            atStart = c == '\n';
        }
        return out.toString();
    }
}
