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
package org.openpress.mail;

import java.util.HashMap;
import java.util.Map;

import com.iterator.commons.literal.ObjectLiteral;
import com.iterator.mail.Mailbox;
import com.iterator.mail.Mailer;
import com.iterator.mail.Message;
import com.iterator.queue.Consumer;
import com.iterator.queue.Job;
import com.iterator.template.Templates;

/**
 * Writes and sends the letters that wait on the queue "mail": the
 * job says which letter and to whom, the words are the template
 * mail/KIND.txt, and a mailer takes the result.  Note LETTER-1.
 */
public class Letters implements Consumer {

    private static final String SUBJECT = "Subject: ";

    private final Templates templates;

    private final Mailer mailer;

    private final Mailbox from;

    private final String site;

    /**
     * @param templates    where mail/KIND.txt is found
     * @param mailer       what takes the letters
     * @param fromName     whom every letter is from
     * @param fromAddress  where an answer to one goes
     * @param site         the address of Open Press on the web,
     *                     without a stroke at its end
     */
    public Letters(Templates templates, Mailer mailer, String fromName,
                   String fromAddress, String site) {
        this.templates = templates;
        this.mailer = mailer;
        this.from = new Mailbox(fromName, fromAddress);
        this.site = site;
    }

    /**
     * Sends the letter a job asks for.  Whatever is wrong with the
     * job, its form or the mail system is thrown, and the job has
     * then failed this time (LETTER-1, 3.2 and 5.2).
     */
    public void consume(Job job) throws Exception {
        if (!Job.OBJECT_LITERAL.equals(job.getContentType())) {
            throw new IllegalArgumentException("the body is "
                    + job.getContentType() + ", not " + Job.OBJECT_LITERAL);
        }
        Map letter = ObjectLiteral.read(job.getBody() == null ? "" : job.getBody());
        String kind = text(letter, "message");
        if (!isAKind(kind)) {
            throw new IllegalArgumentException("no kind of letter: " + kind);
        }
        Mailbox to = new Mailbox(text(letter, "name"), text(letter, "to"));

        Map values = new HashMap();
        values.put("letter", letter);
        values.put("site", site);
        String form = "mail/" + kind + ".txt";
        String written = templates.render(form, values);

        int end = written.indexOf('\n');
        if (!written.startsWith(SUBJECT) || end < 0
                || !written.startsWith("\n", end + 1)) {
            throw new IllegalStateException("template " + form
                    + ": a letter begins \"Subject: ...\" and an empty line");
        }
        String subject = written.substring(SUBJECT.length(), end).trim();
        mailer.send(new Message(from, to, subject, written.substring(end + 2)));
    }

    private static String text(Map letter, String name) {
        Object value = letter.get(name);
        return value == null ? null : value.toString();
    }

    /** Small letters, digits and hyphens: nothing that is a path. */
    private static boolean isAKind(String kind) {
        if (kind == null || kind.length() == 0) {
            return false;
        }
        for (int i = 0; i < kind.length(); i++) {
            char c = kind.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-')) {
                return false;
            }
        }
        return true;
    }
}
