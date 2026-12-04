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

/**
 * A message to be sent by mail: who it is from, whom it is to, its
 * subject and its text.  It is never changed once made.  Note MAIL-1,
 * sections 3 and 4.
 */
public final class Message {

    private final Mailbox from;

    private final Mailbox[] to;

    private final String subject;

    private final String text;

    /** A message to one mailbox. */
    public Message(Mailbox from, Mailbox to, String subject, String text) {
        this(from, new Mailbox[] { to }, subject, text);
    }

    /**
     * @throws IllegalArgumentException  if it is from nobody or to
     *         nobody
     */
    public Message(Mailbox from, Mailbox[] to, String subject, String text) {
        if (from == null || to == null || to.length == 0) {
            throw new IllegalArgumentException("a message is from somebody and to somebody");
        }
        for (int i = 0; i < to.length; i++) {
            if (to[i] == null) {
                throw new IllegalArgumentException("a message is to somebody");
            }
        }
        this.from = from;
        this.to = (Mailbox[]) to.clone();
        this.subject = subject == null ? "" : Written.onOneLine(subject);
        this.text = text == null ? "" : text;
    }

    public Mailbox getFrom() {
        return from;
    }

    public Mailbox[] getTo() {
        return (Mailbox[]) to.clone();
    }

    public String getSubject() {
        return subject;
    }

    public String getText() {
        return text;
    }

    /**
     * The message as RFC 822 and MIME have it written (section 4):
     * every line ends in CR LF and every character is ASCII.
     */
    public String written() {
        StringBuffer out = new StringBuffer();
        out.append("From: ").append(Written.mailbox(from)).append(Written.CRLF);
        out.append("To: ");
        for (int i = 0; i < to.length; i++) {
            if (i > 0) {
                out.append(',').append(Written.CRLF).append(' ');
            }
            out.append(Written.mailbox(to[i]));
        }
        out.append(Written.CRLF);
        out.append("Subject: ").append(Written.unstructured(subject)).append(Written.CRLF);
        out.append("MIME-Version: 1.0").append(Written.CRLF);
        Written.text(text, out);
        return out.toString();
    }
}
