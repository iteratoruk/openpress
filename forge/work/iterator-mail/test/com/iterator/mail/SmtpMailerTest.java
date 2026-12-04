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

import java.net.ServerSocket;
import java.util.List;

import junit.framework.TestCase;

/**
 * Section numbers are those of the note doc/mail.txt.
 */
public class SmtpMailerTest extends TestCase {

    private static final Mailbox PRESS =
        new Mailbox("Open Press", "press@openpress.example.org");

    private static final Mailbox ADA =
        new Mailbox("Ada Lovelace", "ada@example.ac.uk");

    private static final Mailbox BABBAGE = new Mailbox("babbage@example.ac.uk");

    private FakeRelay relay;

    public SmtpMailerTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            relay = new FakeRelay();
        } catch (java.io.IOException e) {
            throw new RuntimeException("no fake relay: " + e);
        }
    }

    private Mailer mailer() {
        relay.start();
        return new SmtpMailer("127.0.0.1", relay.port(), "work.example.org", 2);
    }

    private Message message(String text) {
        return new Message(PRESS, new Mailbox[] { ADA, BABBAGE }, "Hello", text);
    }

    private MailException failure(Mailer mailer) {
        try {
            mailer.send(message("Hello.\n"));
        } catch (MailException e) {
            return e;
        }
        fail("the message was said to be sent");
        return null;
    }

    private void assertNeverSaid(String command) throws Exception {
        List lines = relay.lines();
        for (int i = 0; i < lines.size(); i++) {
            assert(command + " was said: " + lines, !((String) lines.get(i)).startsWith(command));
        }
    }

    /** 6.2 */
    public void testTheMessageIsHandedOverAsRfc821Says() throws Exception {
        Message message = message("Hello.\n");
        mailer().send(message);
        List lines = relay.lines();
        assertEquals("HELO work.example.org", lines.get(0));
        assertEquals("MAIL FROM:<press@openpress.example.org>", lines.get(1));
        assertEquals("RCPT TO:<ada@example.ac.uk>", lines.get(2));
        assertEquals("RCPT TO:<babbage@example.ac.uk>", lines.get(3));
        assertEquals("DATA", lines.get(4));
        StringBuffer sent = new StringBuffer();
        int i = 5;
        while (!".".equals(lines.get(i))) {
            sent.append(lines.get(i++)).append("\r\n");
        }
        assertEquals(message.written(), sent.toString());
        assertEquals("QUIT", lines.get(i + 1));
        assertEquals(i + 2, lines.size());
    }

    /** 6.2 */
    public void testALineThatBeginsWithAFullStopIsGivenAnother() throws Exception {
        mailer().send(message("One.\n.\n.hidden\nTwo.\n"));
        List lines = relay.lines();
        int at = lines.indexOf("One.");
        assert("" + lines, at > 0);
        assertEquals("..", lines.get(at + 1));
        assertEquals("..hidden", lines.get(at + 2));
        assertEquals("Two.", lines.get(at + 3));
        assertEquals(".", lines.get(at + 4));
    }

    /** 6.3 */
    public void testAnAnswerOfSeveralLinesIsReadToItsEnd() throws Exception {
        relay.answer("HELO", "250-relay.example.org\r\n250-PIPELINING\r\n250 8BITMIME");
        mailer().send(message("Hello.\n"));
        assert("" + relay.lines(), relay.lines().contains("QUIT"));
    }

    /** 6.3, 5.1 */
    public void testAnAddressRefusedFailsTheMessageForEverybody() throws Exception {
        relay.answer("RCPT TO:<babbage", "550 no such user here");
        MailException e = failure(mailer());
        assert(e.getMessage(), e.getMessage().indexOf("550 no such user here") >= 0);
        assert(e.getMessage(), e.getMessage().indexOf("RCPT TO:<babbage@example.ac.uk>") >= 0);
        assertNeverSaid("DATA");
    }

    /** 6.3 */
    public void testARelayThatWillNotTalkFailsTheMessage() throws Exception {
        relay.greetWith("554 no mail accepted here");
        MailException e = failure(mailer());
        assert(e.getMessage(), e.getMessage().indexOf("554 no mail accepted here") >= 0);
        assertNeverSaid("MAIL");
    }

    /** 6.3 */
    public void testTheMessageRefusedAtItsEndIsNotSent() throws Exception {
        relay.answer(".", "452 no room");
        MailException e = failure(mailer());
        assert(e.getMessage(), e.getMessage().indexOf("452 no room") >= 0);
    }

    /** 6.3 */
    public void testNobodyListeningFailsTheMessage() throws Exception {
        ServerSocket taken = new ServerSocket(0);
        int port = taken.getLocalPort();
        taken.close();
        MailException e = failure(new SmtpMailer("127.0.0.1", port, "work.example.org", 2));
        assert(e.getMessage(), e.getMessage().indexOf("127.0.0.1") >= 0);
    }

    /** 6.3 */
    public void testAnAnswerWaitedForTooLongFailsTheMessage() throws Exception {
        relay.fallSilent();
        long began = System.currentTimeMillis();
        failure(mailer());
        long took = System.currentTimeMillis() - began;
        assert("gave up after " + took + " ms", took >= 1500 && took < 15000);
    }

    /** 6.4 */
    public void testTheConnectionIsClosedAfterAFailure() throws Exception {
        relay.answer("MAIL", "451 try later");
        failure(mailer());
        relay.lines();
        assertNeverSaid("RCPT");
    }
}
