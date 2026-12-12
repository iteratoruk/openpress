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

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.mail.MailException;
import com.iterator.mail.Mailer;
import com.iterator.mail.Message;
import com.iterator.queue.Job;
import com.iterator.sql.PostgresConverters;
import com.iterator.template.Templates;

/**
 * Section numbers are those of the note doc/letters.txt.  The forms
 * are the ones Open Press is installed with.
 */
public class LettersTest extends TestCase {

    private static final String TOKEN = "5736110a2b9c4d7e8f00112233445566";

    private final List sent = new ArrayList();

    // What the next request for a review is of (ROUND-1, 4).
    private int revision = 1;
    private boolean returning;

    private boolean mailerRefuses;

    private Letters letters;

    public LettersTest(String name) {
        super(name);
    }

    protected void setUp() {
        Templates templates = new Templates(new File(
                System.getProperty("module.directory"),
                "web/WEB-INF/templates"),
                new Binder(PostgresConverters.registry()));
        Mailer mailer = new Mailer() {
            public void send(Message message) {
                if (mailerRefuses) {
                    throw new MailException("relay mx:25: nobody listening");
                }
                sent.add(message);
            }
        };
        letters = new Letters(templates, mailer, "Open Press",
                              "press@openpress.example.org",
                              "http://www.openpress.example.org");
    }

    private Job job(String kind, String to, String name, String token) {
        Map body = new HashMap();
        if (kind != null) {
            body.put("message", kind);
        }
        if (to != null) {
            body.put("to", to);
        }
        if (name != null) {
            body.put("name", name);
        }
        if (token != null) {
            body.put("token", token);
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    private Message letter(Job job) throws Exception {
        letters.consume(job);
        assertEquals(1, sent.size());
        return (Message) sent.get(0);
    }

    private void assertFails(Job job) {
        try {
            letters.consume(job);
        } catch (Exception e) {
            assertEquals("sent all the same", 0, sent.size());
            return;
        }
        fail("the job was said to be done");
    }

    private boolean hasLine(String text, String line) {
        return ("\n" + text).indexOf("\n" + line + "\n") >= 0;
    }

    private void assertReadsWellInPine(Message letter) {
        String written = letter.written();
        assert(written, written.indexOf("charset=US-ASCII") > 0);
        assert(written, written.indexOf("Content-Transfer-Encoding: 7bit") > 0);
        String text = letter.getText();
        int from = 0;
        while (from < text.length()) {
            int end = text.indexOf('\n', from);
            assert("the last line is not ended", end >= 0);
            String line = text.substring(from, end);
            // Prose to 72; an address alone may run to the 76 that is
            // sent unbroken (4.5).
            int limit = line.startsWith("http://") && line.indexOf(' ') < 0 ? 76 : 72;
            assert("a line of " + line.length() + ": " + line, line.length() <= limit);
            from = end + 1;
        }
    }

    /** 3.1, 4.2, 4.3, 5.1 */
    public void testARegistrationIsWrittenToWhoeverAsked() throws Exception {
        Message letter = letter(job("registration", "ada@example.ac.uk", "Ada Lovelace", TOKEN));
        assertEquals("Open Press", letter.getFrom().getName());
        assertEquals("press@openpress.example.org", letter.getFrom().getAddress());
        assertEquals(1, letter.getTo().length);
        assertEquals("Ada Lovelace", letter.getTo()[0].getName());
        assertEquals("ada@example.ac.uk", letter.getTo()[0].getAddress());
        assertEquals("Your account with Open Press", letter.getSubject());
        assert(letter.getText(), letter.getText().startsWith("Dear Ada Lovelace,\n"));
    }

    /** 4.5; ACCOUNT-1, 8.3 */
    public void testTheLinkOfARegistrationStandsOnALineByItself() throws Exception {
        Message letter = letter(job("registration", "ada@example.ac.uk", "Ada Lovelace", TOKEN));
        assert(letter.getText(), hasLine(letter.getText(),
               "http://www.openpress.example.org/confirm/" + TOKEN));
    }

    /** 4.4, 4.5 */
    public void testARegistrationReadsWellInPine() throws Exception {
        assertReadsWellInPine(letter(job("registration", "ada@example.ac.uk", "Ada Lovelace", TOKEN)));
    }

    /** 4.1: nothing is escaped in a letter. */
    public void testANameIsWrittenAsItIs() throws Exception {
        Message letter = letter(job("registration", "ada@example.ac.uk", "Ada <the Countess> & Co", TOKEN));
        assert(letter.getText(), letter.getText().startsWith("Dear Ada <the Countess> & Co,\n"));
    }

    /** 3.1; ACCOUNT-3, 3.1 */
    public void testAForgottenPasswordIsAnsweredWithALink() throws Exception {
        Message letter = letter(job("password-reset", "ada@example.ac.uk", "Ada Lovelace", TOKEN));
        assertEquals("Ada Lovelace", letter.getTo()[0].getName());
        assertEquals("ada@example.ac.uk", letter.getTo()[0].getAddress());
        assertEquals("A new password for Open Press", letter.getSubject());
        assert(letter.getText(), letter.getText().startsWith("Dear Ada Lovelace,\n"));
        assert(letter.getText(), hasLine(letter.getText(),
               "http://www.openpress.example.org/reset/" + TOKEN));
        assert(letter.getText(), letter.getText().indexOf("twenty-four hours") >= 0);
        assertReadsWellInPine(letter);
    }

    /** 3.1; ACCOUNT-1, 5.2 */
    public void testAnAddressThatHasAnAccountIsToldSo() throws Exception {
        Message letter = letter(job("already-registered", "ada@example.ac.uk", null, null));
        assertEquals("ada@example.ac.uk", letter.getTo()[0].getAddress());
        assertEquals(null, letter.getTo()[0].getName());
        assertEquals("Your account with Open Press", letter.getSubject());
        assert(letter.getText(), letter.getText().indexOf("There is one already") >= 0);
        assert(letter.getText(), letter.getText().indexOf("/confirm/") < 0);
        assertReadsWellInPine(letter);
    }

    /** 3.2 */
    public void testAKindWithoutAFormFailsTheJob() {
        assertFails(job("no-such-letter", "ada@example.ac.uk", null, null));
    }

    /** 3.2 */
    public void testAKindCannotLeadOutOfTheLetters() {
        assertFails(job("../account/sent.html", "ada@example.ac.uk", null, null));
        assertFails(job("../mail/registration", "ada@example.ac.uk", "Ada", TOKEN));
    }

    /** 3.2 */
    public void testAJobWithoutAKindOrAnAddressFails() {
        assertFails(job(null, "ada@example.ac.uk", null, null));
        assertFails(job("already-registered", null, null, null));
        assertFails(job("already-registered", "not an address", null, null));
    }

    /** 3.2 */
    public void testAJobThatIsNoObjectLiteralFails() {
        Job job = new Job();
        job.setQueue("mail");
        job.setContentType(Job.OBJECT_LITERAL);
        job.setBody("Dear Ada");
        assertFails(job);
        job = job("already-registered", "ada@example.ac.uk", null, null);
        job.setContentType("text/plain");
        assertFails(job);
    }

    /** 5.2 */
    public void testWhatTheMailerCannotTakeFailsTheJob() {
        mailerRefuses = true;
        try {
            letters.consume(job("already-registered", "ada@example.ac.uk", null, null));
        } catch (MailException e) {
            return;
        } catch (Exception e) {
            fail("failed otherwise: " + e);
        }
        fail("the job was said to be done");
    }

    /** A job of a submission's letter (SUBMIT-1, 5). */
    private Job submission(String kind, String to, String name) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("submitter", "Miles McCarthy");
        body.put("title", "The Speculative Public: Who Bought Railway Shares"
                 + " in 1845?");
        body.put("journal", "The Stubbs Review");
        body.put("handle", "1999.1/0001");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** SUBMIT-1, 5.1 */
    public void testTheSubmitterIsToldThePaperHasArrived() throws Exception {
        Message letter = letter(submission("submission-received",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy"));
        assertEquals("Miles.McCarthy@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("Your paper for The Stubbs Review", letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Miles McCarthy,\n"));
        assert(text, text.indexOf("The Speculative Public: Who Bought"
                                  + " Railway Shares in 1845?") >= 0);
        assert(text, text.indexOf("1999.1/0001") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** SUBMIT-1, 5.2 */
    public void testEachEditorIsToldOfThePaper() throws Exception {
        Message letter = letter(submission("submission-arrived",
                "Eileen.Power@example.ac.uk", "Eileen Power"));
        assertEquals("Eileen.Power@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("A paper for The Stubbs Review", letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Eileen Power,\n"));
        assert(text, text.indexOf("Miles McCarthy") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    private Job asked(String abstract_) {
        Map body = new HashMap();
        body.put("message", "review-asked");
        body.put("to", "F.Stenton@example.org");
        body.put("name", "Frank Stenton");
        body.put("editor", "Helen Cam");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("authors", "Miles McCarthy and A. N. Other");
        if (abstract_ != null) {
            body.put("abstract", abstract_);
        }
        body.put("token", TOKEN);
        body.put("days", new Integer(30));
        body.put("revision", new Integer(revision));
        body.put("revised", revision > 1 ? "yes" : "no");
        body.put("returning", returning ? "yes" : "no");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** ROUND-1, 4.1 */
    public void testSomebodyNewIsToldThePaperHasBeenRevised()
            throws Exception {
        revision = 2;
        Message letter = letter(asked(null));
        String text = letter.getText();
        assert(text, hasLine(text, "whether you would review a paper that has"
                                   + " been submitted to it:"));
        assert(text, text.indexOf("This is revision 2 of the paper.") >= 0);
        assert(text, text.indexOf("the reports on the earlier version") >= 0);
        assert(text, text.indexOf("wrote in reply") >= 0);
        assertReadsWellInPine(letter);
    }

    /** ROUND-1, 4.2 */
    public void testAnEarlierReviewerIsToldItIsThePaperTheyReviewed()
            throws Exception {
        revision = 2;
        returning = true;
        Message letter = letter(asked(null));
        String text = letter.getText();
        assert(text, text.indexOf("review a paper again") >= 0);
        assert(text, text.indexOf("You reviewed an earlier") >= 0);
        assert(text, text.indexOf("This is revision 2 of the paper.") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org/review/"
                                   + TOKEN));
        assertReadsWellInPine(letter);
    }

    /** ROUND-1, 4.1 */
    public void testAFirstRequestSaysNothingOfRevision() throws Exception {
        String text = letter(asked(null)).getText();
        assert(text, text.indexOf("This is revision") < 0);
        assert(text, text.indexOf("review a paper again") < 0);
        assert(text, text.indexOf("earlier") < 0);
    }

    /** REVIEW-1, 4.1 */
    public void testSomebodyIsAskedToReviewAPaper() throws Exception {
        Message letter = letter(asked("The railway mania of 1845 is usually"
                + " told as a story of folly:\nof clergymen, widows and"
                + " servants.\n\nThis paper asks who they were."));
        assertEquals("F.Stenton@example.org", letter.getTo()[0].getAddress());
        assertEquals("Would you review a paper for The Stubbs Review?",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Frank Stenton,\n"));
        assert(text, text.indexOf("Helen Cam, an editor of The Stubbs Review")
                     >= 0);
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, hasLine(text, "    by Miles McCarthy and A. N. Other"));
        assert(text, hasLine(text, "of clergymen, widows and servants."));
        assert(text, hasLine(text, "This paper asks who they were."));
        assert(text, text.indexOf("within 30 days") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/review/" + TOKEN));
        assertReadsWellInPine(letter);
    }

    /** REVIEW-1, 4.2 */
    public void testWhoeverIsAskedIsToldHowToAnswerAndToKeepItToThemselves()
            throws Exception {
        String text = letter(asked("An abstract.")).getText();
        assert(text, text.indexOf("sign in") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/register"));
        assert(text, text.indexOf("the link above again") >= 0);
        assert(text, text.indexOf("keep this letter to yourself") >= 0);
    }

    /** REVIEW-1, 4.1: an abstract is not required of a paper. */
    public void testAPaperWithoutAnAbstractIsAskedAboutAllTheSame()
            throws Exception {
        Message letter = letter(asked(null));
        String text = letter.getText();
        assert(text, hasLine(text, "    by Miles McCarthy and A. N. Other"));
        assert(text, text.indexOf("\n\n\n") < 0);
        assertReadsWellInPine(letter);
    }

    private Job answered(String kind) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", "Helen.Cam@example.ac.uk");
        body.put("name", "Helen Cam");
        body.put("asked", "F. M. Stenton");
        body.put("reviewer", "Frank Stenton");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** REVIEW-1, 5.6 */
    public void testTheEditorIsToldThatSomebodyAgreed() throws Exception {
        Message letter = letter(answered("review-agreed"));
        assertEquals("Helen.Cam@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("F. M. Stenton will review a paper for you",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Helen Cam,\n"));
        assert(text, text.indexOf("has agreed") >= 0);
        assert(text, text.indexOf("as Frank Stenton") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/works/1999.1/0001/reviewers"));
        assertReadsWellInPine(letter);
    }

    /** REVIEW-1, 5.6 */
    public void testTheEditorIsToldThatSomebodyDeclined() throws Exception {
        Message letter = letter(answered("review-declined"));
        assertEquals("F. M. Stenton will not review a paper for you",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Helen Cam,\n"));
        assert(text, text.indexOf("has declined") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/works/1999.1/0001/reviewers"));
        assertReadsWellInPine(letter);
    }

    /** REVIEW-2, 5.5 */
    public void testTheEditorIsToldThatAReviewHasBeenReturned()
            throws Exception {
        Job job = answered("review-returned");
        Map body = new HashMap();
        body.putAll(com.iterator.commons.literal.ObjectLiteral.read(
                job.getBody()));
        body.put("review", new Integer(17));
        job.writeBody(body);
        Message letter = letter(job);
        assertEquals("Helen.Cam@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("F. M. Stenton has returned a review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Helen Cam,\n"));
        assert(text, text.indexOf("as Frank Stenton") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, hasLine(text,
               "http://www.openpress.example.org/works/1999.1/0001/reviews/17"));
        assertReadsWellInPine(letter);
    }

    private Job decided(String kind, String to, String name,
                        String decision) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        if (decision != null) {
            body.put("decision", decision);
        }
        if ("decision-made".equals(kind)) {
            body.put("handle", "1999.1/0001");
            body.put("editor", "Helen Cam");
            body.put("number", new Integer(23));
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** DECISION-1, 5.6 */
    public void testTheAuthorIsToldWhatWasDecided() throws Exception {
        String[] decisions = { "accept", "revise", "reject" };
        String[] words = { "They have accepted it.",
                           "They would like you to revise it.",
                           "They have not accepted it." };
        for (int i = 0; i < decisions.length; i++) {
            sent.clear();
            Message letter = letter(decided("decision-made",
                    "Miles.McCarthy@example.ac.uk", "Miles McCarthy",
                    decisions[i]));
            assertEquals("Miles.McCarthy@example.ac.uk",
                         letter.getTo()[0].getAddress());
            assertEquals("The editors' decision on your paper",
                         letter.getSubject());
            String text = letter.getText();
            assert(text, text.startsWith("Dear Miles McCarthy,\n"));
            assert(text, text.indexOf("The Stubbs Review") >= 0);
            assert(text, text.indexOf("The Speculative Public") >= 0);
            assert(text, text.indexOf("Helen Cam") >= 0);
            assert(text, hasLine(text, words[i]));
            for (int j = 0; j < words.length; j++) {
                assert(text, i == j || text.indexOf(words[j]) < 0);
            }
            assert(text, hasLine(text, "http://www.openpress.example.org"
                                       + "/works/1999.1/0001/decisions/23"));
            assertReadsWellInPine(letter);
        }
    }

    /** DECISION-1, 5.6 */
    public void testAReviewerIsToldWhatWasDecided() throws Exception {
        String[] decisions = { "accept", "revise", "reject" };
        String[] words = { "They have accepted it.",
                           "They have asked its author to revise it.",
                           "They have not accepted it." };
        for (int i = 0; i < decisions.length; i++) {
            sent.clear();
            Message letter = letter(decided("decision-reviewer",
                    "F.Stenton@example.org", "F. M. Stenton", decisions[i]));
            assertEquals("F.Stenton@example.org",
                         letter.getTo()[0].getAddress());
            assertEquals("The paper you reviewed for The Stubbs Review",
                         letter.getSubject());
            String text = letter.getText();
            assert(text, text.startsWith("Dear F. M. Stenton,\n"));
            assert(text, text.indexOf("The Speculative Public") >= 0);
            assert(text, hasLine(text, words[i]));
            assert(text, text.indexOf("without your name") >= 0);
            // Nothing leads to what was written to the author.
            assert(text, text.indexOf("/decisions/") < 0);
            assertReadsWellInPine(letter);
        }
    }

    /** DECISION-1, 5.6 */
    public void testWhoeverWasStillToAnswerIsToldNoReviewIsNeeded()
            throws Exception {
        Message letter = letter(decided("review-not-needed",
                "G.Boole@example.org", "George Boole", null));
        assertEquals("G.Boole@example.org", letter.getTo()[0].getAddress());
        assertEquals("A review is no longer needed", letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear George Boole,\n"));
        assert(text, text.indexOf("The Stubbs Review") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, text.indexOf("no review of it is needed") >= 0);
        assert(text, text.indexOf("accepted") < 0);
        assertReadsWellInPine(letter);
    }

    private Job revised(String kind, String to, String name,
                        String occasion) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("revision", new Integer(2));
        body.put("occasion", occasion);
        if ("revision-arrived".equals(kind)) {
            body.put("submitter", "Miles McCarthy");
            if ("decision".equals(occasion)) {
                body.put("reply", new Integer(31));
            }
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** REVISE-1, 5.4 */
    public void testTheAuthorIsToldTheRevisedPaperHasCome() throws Exception {
        Message letter = letter(revised("revision-received",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy",
                "decision"));
        assertEquals("Miles.McCarthy@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("We have your revised paper", letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Miles McCarthy,\n"));
        assert(text, text.indexOf("The Stubbs Review") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, text.indexOf("revision 2") >= 0);
        assert(text, text.indexOf("your reply") >= 0);
        // A paragraph of its own.
        assert(text, text.indexOf("decided.\n\nIts page, while you are"
                                  + " signed in, is\n\n") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);

        sent.clear();
        text = letter(revised("revision-received",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy",
                "proof")).getText();
        assert(text, text.indexOf("revision 2") >= 0);
        assert(text, text.indexOf("your reply") < 0);
        assert(text, text.indexOf("typeset") >= 0);
    }

    /** REVISE-1, 5.4 */
    public void testAnEditorIsToldOfARevisedPaperAndWhereItsReplyIs()
            throws Exception {
        Message letter = letter(revised("revision-arrived",
                "Helen.Cam@example.ac.uk", "Helen Cam", "decision"));
        assertEquals("Helen.Cam@example.ac.uk",
                     letter.getTo()[0].getAddress());
        assertEquals("A revised paper for The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.startsWith("Dear Helen Cam,\n"));
        assert(text, text.indexOf("Miles McCarthy") >= 0);
        assert(text, text.indexOf("The Speculative Public") >= 0);
        assert(text, text.indexOf("revision 2") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/replies/31"));
        assertReadsWellInPine(letter);
    }

    /** REVISE-1, 5.4 */
    public void testAnEditorIsToldOfAProofThatWasMended() throws Exception {
        Message letter = letter(revised("revision-arrived",
                "Helen.Cam@example.ac.uk", "Helen Cam", "proof"));
        assertEquals("A revised paper for The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("could not be typeset") >= 0);
        assert(text, text.indexOf("/replies/") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    private Job revisionLetter(String message, String occasion) {
        Map body = new HashMap();
        body.put("message", message);
        body.put("to", "Miles.McCarthy@example.ac.uk");
        body.put("name", "Miles McCarthy");
        body.put("submitter", "Miles McCarthy");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("revision", new Integer(3));
        body.put("occasion", occasion);
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** PRESS-1, 3.2 */
    public void testAFinalCopyIsAcknowledgedAsOne() throws Exception {
        Message letter = letter(revisionLetter("revision-received", "final"));
        String text = letter.getText();
        assert(text, text.indexOf("the final copy") >= 0);
        assert(text, text.indexOf("pass it for press") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/press"));
        assert(text, text.indexOf("could be this time") < 0);
        assertReadsWellInPine(letter);
    }

    /** PRESS-1, 3.2 */
    public void testTheEditorsAreToldOfAFinalCopy() throws Exception {
        Message letter = letter(revisionLetter("revision-arrived", "final"));
        String text = letter.getText();
        assert(text, text.indexOf("the final copy") >= 0);
        assert(text, text.indexOf("passed for press") >= 0);
        assert(text, text.indexOf("could not be typeset") < 0);
        assertReadsWellInPine(letter);
    }

    /** PRESS-1, 5.5 */
    public void testTheEditorsAreToldAPaperIsPassedForPress()
            throws Exception {
        Map body = new HashMap();
        body.put("message", "passed-for-press");
        body.put("to", "Helen.Cam@example.ac.uk");
        body.put("name", "Helen Cam");
        body.put("author", "Miles McCarthy");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("revision", new Integer(3));
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        Message letter = letter(job);
        assertEquals("A paper for The Stubbs Review is passed for press",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, text.indexOf("Miles McCarthy has read the proof") >= 0);
        assert(text, text.indexOf("revision 3 of 1999.1/0001") >= 0);
        // Where to publish it (PUBLISH-1, 4.1).
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/publication"));
        assertReadsWellInPine(letter);
    }

    /** PUBLISH-1, 4.4 */
    public void testAnAuthorIsToldTheArticleIsPublished() throws Exception {
        Map body = new HashMap();
        body.put("message", "article-published");
        body.put("to", "Miles.McCarthy@example.ac.uk");
        body.put("name", "Miles McCarthy");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("citation", "The Stubbs Review 1 (2000), no. 1");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        Message letter = letter(job);
        assertEquals("Your article in The Stubbs Review is published",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, hasLine(text, "    The Stubbs Review 1 (2000), no. 1"));
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        // Where to say who its authors are (IDENT-2, 3.6).
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/authors"));
        assertReadsWellInPine(letter);
    }

    /** @param by who wrote it, for the letter that says; else null */
    private Job aboutACorrection(String kind, String to, String name,
                                 String by) {
        Map body = new HashMap();
        if (by != null) {
            body.put("by", by);
        }
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("editor", "Helen Cam");
        body.put("author", "Miles McCarthy");
        body.put("number", new Integer(7));
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** CORRECT-1, 3.5 */
    public void testTheEditorsAreToldACorrectionIsProposed()
            throws Exception {
        Message letter = letter(aboutACorrection("correction-proposed",
                "Helen.Cam@example.ac.uk", "Helen Cam", null));
        assertEquals("A correction is proposed to an article in The Stubbs"
                     + " Review", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, text.indexOf("Miles McCarthy proposes a correction")
                     >= 0);
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, text.indexOf("publish it or decline it") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/corrections/7"));
        assertReadsWellInPine(letter);
    }

    /** CORRECT-1, 4.4 */
    public void testAnAuthorIsToldACorrectionIsPublished() throws Exception {
        Message letter = letter(aboutACorrection("correction-published",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", "author"));
        assertEquals("A correction of your article in The Stubbs Review is"
                     + " published", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("Helen Cam has published the correction"
                                  + " you proposed") >= 0);
        assert(text, text.indexOf("correction 7 of the article") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** CORRECT-1, 3.6 */
    public void testAnAuthorIsToldOfACorrectionTheEditorsWrote()
            throws Exception {
        Message letter = letter(aboutACorrection("correction-published",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", "editor"));
        assertEquals("A correction of your article in The Stubbs Review is"
                     + " published", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("you proposed") < 0);
        assert(text, text.indexOf("Helen Cam, one of the editors, has"
                                  + " published a correction") >= 0);
        assert(text, text.indexOf("The editors wrote this one themselves,"
                                  + " and it is signed for them.") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** CORRECT-1, 4.5 */
    public void testAnAuthorIsToldACorrectionIsDeclinedAndNotWhy()
            throws Exception {
        Message letter = letter(aboutACorrection("correction-declined",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", null));
        assertEquals("The correction you proposed in The Stubbs Review is"
                     + " declined", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("Helen Cam has read the correction you"
                                  + " proposed") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/corrections/7"));
        assertReadsWellInPine(letter);
    }

    private Job aboutAWithdrawal(String kind, String to, String name,
                                 String reviewed) {
        Map body = new HashMap();
        if (reviewed != null) {
            body.put("reviewed", reviewed);
        }
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("editor", "Helen Cam");
        body.put("author", "Miles McCarthy");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** WITHDRAW-1, 6.1 */
    public void testTheEditorsAreToldAPaperIsWithdrawn() throws Exception {
        Message letter = letter(aboutAWithdrawal("paper-withdrawn",
                "Helen.Cam@example.ac.uk", "Helen Cam", null));
        assertEquals("A paper for The Stubbs Review has been withdrawn",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, text.indexOf("Miles McCarthy has withdrawn the paper")
                     >= 0);
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, text.indexOf("Nothing has been deleted") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/withdrawal"));
        assertReadsWellInPine(letter);
    }

    /** WITHDRAW-1, 6.2 */
    public void testAReviewerWhoHadYetToReviewIsToldNoneIsNeeded()
            throws Exception {
        Message letter = letter(aboutAWithdrawal("review-withdrawn",
                "F.Stenton@example.org", "F. M. Stenton", "no"));
        assertEquals("A paper you were asked to review has been withdrawn",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear F. M. Stenton,") >= 0);
        assert(text, text.indexOf("You were asked to review for The Stubbs"
                                  + " Review") >= 0);
        assert(text, text.indexOf("no review of") >= 0);
        assert(text, text.indexOf("your report") < 0);
        assertReadsWellInPine(letter);
    }

    /** WITHDRAW-1, 6.2 */
    public void testAReviewerWhoReviewedIsThanked() throws Exception {
        Message letter = letter(aboutAWithdrawal("review-withdrawn",
                "F.Stenton@example.org", "F. M. Stenton", "yes"));
        assertEquals("A paper you were asked to review has been withdrawn",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("You reviewed for The Stubbs Review")
                     >= 0);
        assert(text, text.indexOf("thank you for your report") >= 0);
        assert(text, text.indexOf("no review of") < 0);
        assertReadsWellInPine(letter);
    }

    /** WITHDRAW-1, 4.4 */
    public void testTheEditorsAreToldAnAuthorAsksToWithdraw()
            throws Exception {
        Message letter = letter(aboutAWithdrawal("withdrawal-asked",
                "Helen.Cam@example.ac.uk", "Helen Cam", null));
        assertEquals("An author asks to withdraw a paper from The Stubbs"
                     + " Review", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, text.indexOf("Miles McCarthy has passed the proof of")
                     >= 0);
        assert(text, text.indexOf("release it, or publish it") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/withdrawal"));
        assertReadsWellInPine(letter);
    }

    /** WITHDRAW-1, 5.2 */
    public void testAnAuthorIsToldThePaperIsReleased() throws Exception {
        Message letter = letter(aboutAWithdrawal("paper-released",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", null));
        assertEquals("Your paper is released from The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("As you asked, Helen Cam has released"
                                  + " your paper") >= 0);
        assert(text, text.indexOf("will not be published") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** @param yours "yes" for the author of the article */
    private Job aboutARetraction(String to, String name, String yours) {
        Map body = new HashMap();
        body.put("message", "article-retracted");
        body.put("to", to);
        body.put("name", name);
        body.put("yours", yours);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("editor", "Helen Cam");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** RETRACT-1, 3.6 */
    public void testAnAuthorIsToldTheArticleIsRetracted() throws Exception {
        Message letter = letter(aboutARetraction(
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", "yes"));
        assertEquals("An article in The Stubbs Review has been retracted",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("Helen Cam has retracted your article")
                     >= 0);
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, text.indexOf("marked as retracted") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/retraction"));
        assertReadsWellInPine(letter);
    }

    /** RETRACT-1, 3.6 */
    public void testTheOtherEditorsAreToldAnArticleIsRetracted()
            throws Exception {
        Message letter = letter(aboutARetraction(
                "Eileen.Power@example.ac.uk", "Eileen Power", "no"));
        assertEquals("An article in The Stubbs Review has been retracted",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Eileen Power,") >= 0);
        assert(text, text.indexOf("Helen Cam has retracted the article")
                     >= 0);
        assert(text, text.indexOf("your article") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/retraction"));
        assertReadsWellInPine(letter);
    }

    /** @param yours "yes" for the author of the article */
    private Job aboutAWithholding(String to, String name, String yours) {
        Map body = new HashMap();
        body.put("message", "article-withheld");
        body.put("to", to);
        body.put("name", name);
        body.put("yours", yours);
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** WITHHOLD-1, 3.4 */
    public void testAnAuthorIsToldTheTextIsWithheld() throws Exception {
        Message letter = letter(aboutAWithholding(
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", "yes"));
        assertEquals("The text of an article in The Stubbs Review is"
                     + " withheld", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("the text of your article") >= 0);
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, text.indexOf("It is not a retraction") >= 0);
        assert(text, text.indexOf("Nothing has been deleted") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** WITHHOLD-1, 3.4 */
    public void testTheEditorsAreToldTheTextIsWithheld() throws Exception {
        Message letter = letter(aboutAWithholding(
                "Helen.Cam@example.ac.uk", "Helen Cam", "no"));
        assertEquals("The text of an article in The Stubbs Review is"
                     + " withheld", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, text.indexOf("the text of the article") >= 0);
        assert(text, text.indexOf("your article") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-1, 4.7 */
    public void testAPersonIsToldTheyAreRecordedAsAnAuthor()
            throws Exception {
        Map body = new HashMap();
        body.put("message", "person-identified");
        body.put("to", "Miles.McCarthy@example.ac.uk");
        body.put("name", "Miles McCarthy");
        body.put("written", "M. McCarthy");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        body.put("person", "1999.2/0001");
        body.put("place", "2");
        body.put("editor", "Helen Cam");
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        Message letter = letter(job);
        assertEquals("You are recorded as an author in The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("Helen Cam has recorded") >= 0);
        assert(text, hasLine(text, "    M. McCarthy"));
        assert(text, hasLine(text, "    The Speculative Public: Who Bought"
                                   + " Railway Shares in 1845?"));
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0001"));
        assert(text, text.indexOf("If it is not you") >= 0);
        // Where to say so (IDENT-2, 5.6).
        assert(text, hasLine(text, "http://www.openpress.example.org"
                + "/works/1999.1/0001/authors/2/objection"));
        assertReadsWellInPine(letter);
    }

    private Job aboutAClaim(String kind, String to, String name,
                            String outcome) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("claimant", "Eileen Power");
        body.put("written", "A. N. Other");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        if (outcome != null) {
            body.put("outcome", outcome);
        }
        if ("confirmed".equals(outcome)) {
            body.put("person", "1999.2/0002");
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** IDENT-2, 4.2 */
    public void testAnEditorIsToldThatSomebodyClaimsAName()
            throws Exception {
        Message letter = letter(aboutAClaim("claim-made",
                "Helen.Cam@example.ac.uk", "Helen Cam", null));
        assertEquals("Somebody says they are an author in The Stubbs"
                     + " Review", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, hasLine(text, "Eileen Power"));
        assert(text, hasLine(text, "    A. N. Other"));
        assert(text, text.indexOf("Nobody is identified by this.") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/authors"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 4.3 */
    public void testAClaimantIsToldTheClaimIsConfirmed() throws Exception {
        Message letter = letter(aboutAClaim("claim-answered",
                "Eileen.Power@example.ac.uk", "Eileen Power", "confirmed"));
        assertEquals("Your name on an article in The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Eileen Power,") >= 0);
        assert(text, text.indexOf("The editors have confirmed it.") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0002"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 4.3 */
    public void testAClaimantIsToldTheClaimIsDeclinedAndNotWhy()
            throws Exception {
        Message letter = letter(aboutAClaim("claim-answered",
                "Eileen.Power@example.ac.uk", "Eileen Power", "declined"));
        String text = letter.getText();
        assert(text, text.indexOf("The editors have declined it.") >= 0);
        assert(text, text.indexOf("/people/") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    private Job aboutAnObjection(String kind, String to, String name,
                                 String outcome, String reason) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("person", "Miles McCarthy");
        body.put("written", "M. McCarthy");
        body.put("place", "1");
        body.put("journal", "The Stubbs Review");
        body.put("title", "The Speculative Public: Who Bought Railway"
                          + " Shares in 1845?");
        body.put("handle", "1999.1/0001");
        if (outcome != null) {
            body.put("outcome", outcome);
        }
        if (reason != null) {
            body.put("reason", reason);
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** IDENT-2, 5.3 */
    public void testAnEditorIsToldThatAPersonObjects() throws Exception {
        Message letter = letter(aboutAnObjection("identification-objected",
                "Helen.Cam@example.ac.uk", "Helen Cam", null, null));
        assertEquals("An author in The Stubbs Review says it is not them",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, hasLine(text, "Miles McCarthy"));
        assert(text, hasLine(text, "    M. McCarthy"));
        assert(text, text.indexOf("readers are not shown") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001/authors"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 5.4 */
    public void testAPersonIsToldTheRecordIsSetAside() throws Exception {
        Message letter = letter(aboutAnObjection("objection-answered",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy",
                "set aside", null));
        assertEquals("Your objection about an article in The Stubbs Review",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, text.indexOf("have set the record aside") >= 0);
        assert(text, text.indexOf("reason") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/works/1999.1/0001"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 5.4 */
    public void testAPersonIsToldWhyTheRecordIsUpheld() throws Exception {
        Message letter = letter(aboutAnObjection("objection-answered",
                "Miles.McCarthy@example.ac.uk", "Miles McCarthy", "upheld",
                "You signed the terms of publication yourself,\n"
                + "and wrote to us from the address of the paper."));
        String text = letter.getText();
        assert(text, text.indexOf("have upheld the record") >= 0);
        assert(text, hasLine(text, "You signed the terms of publication"
                                   + " yourself,"));
        assert(text, text.indexOf("please write to them") >= 0);
        assertReadsWellInPine(letter);
    }

    private Job aboutARecord(String kind, String to, String name,
                             String outcome) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", to);
        body.put("name", name);
        body.put("claimant", "Eileen Power");
        body.put("record", "Alan N. Other");
        if (!"declined".equals(outcome)) {
            body.put("person", "1999.2/0001");
        }
        if (outcome != null) {
            body.put("outcome", outcome);
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** IDENT-2, 6.2 */
    public void testAnEditorIsToldThatSomebodyClaimsARecord()
            throws Exception {
        Message letter = letter(aboutARecord("record-claimed",
                "Helen.Cam@example.ac.uk", "Helen Cam", null));
        assertEquals("Somebody says that a record of Open Press is them",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Helen Cam,") >= 0);
        assert(text, hasLine(text, "Eileen Power"));
        assert(text, hasLine(text, "    Alan N. Other"));
        assert(text, text.indexOf("the two are one person") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0001/claim"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 6.2 */
    public void testAClaimantIsToldTheRecordIsTheirs() throws Exception {
        Message letter = letter(aboutARecord("record-claim-answered",
                "Eileen.Power@example.ac.uk", "Eileen Power", "confirmed"));
        assertEquals("The record you said is you", letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Eileen Power,") >= 0);
        assert(text, hasLine(text, "    Alan N. Other"));
        assert(text, text.indexOf("The editors have confirmed it.") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0001"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-2, 6.2 */
    public void testAClaimantIsToldTheRecordIsNotTheirsAndNotWhy()
            throws Exception {
        Message letter = letter(aboutARecord("record-claim-answered",
                "Eileen.Power@example.ac.uk", "Eileen Power", "declined"));
        String text = letter.getText();
        assert(text, text.indexOf("The editors have declined it.") >= 0);
        assert(text, text.indexOf("/people/") < 0);
        assertReadsWellInPine(letter);
    }

    private Job answeredByItsHolder(String outcome) {
        Map body = new HashMap();
        body.put("message", "record-claim-answered");
        body.put("to", "eep@example.org");
        body.put("name", "E. E. Power");
        body.put("outcome", outcome);
        body.put("by", "holder");
        body.put("record", "Eileen Power");
        if ("confirmed".equals(outcome)) {
            body.put("person", "1999.2/0001");
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** IDENT-3, 5.2: it was the holder who answered, not the editors. */
    public void testAClaimantIsToldTheHolderOfTheRecordConfirmed()
            throws Exception {
        Message letter = letter(answeredByItsHolder("confirmed"));
        String text = letter.getText();
        assert(text, text.indexOf("Dear E. E. Power,") >= 0);
        assert(text, hasLine(text, "    Eileen Power"));
        assert(text, text.indexOf("The holder of its account has confirmed"
                                  + " it.") >= 0);
        assert(text, text.indexOf("editors") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0001"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-3, 5.2 */
    public void testAClaimantIsToldTheHolderOfTheRecordDeclined()
            throws Exception {
        Message letter = letter(answeredByItsHolder("declined"));
        String text = letter.getText();
        assert(text, text.indexOf("The holder of its account has declined"
                                  + " it.") >= 0);
        assert(text, text.indexOf("editors") < 0);
        assert(text, text.indexOf("/people/") < 0);
        assertReadsWellInPine(letter);
    }

    private Job ofTwoRecords(String kind, String person) {
        Map body = new HashMap();
        body.put("message", kind);
        body.put("to", "Miles.McCarthy@example.ac.uk");
        body.put("name", "Miles McCarthy");
        body.put("first", "Miles McCarthy");
        body.put("second", "M. J. McCarthy");
        if (person != null) {
            body.put("person", person);
        }
        Job job = new Job();
        job.setQueue("mail");
        job.writeBody(body);
        return job;
    }

    /** IDENT-3, 5.3 */
    public void testTheHolderOfARecordIsToldThatSomebodyClaimsIt()
            throws Exception {
        Job job = aboutARecord("record-claimed",
                "Eileen.Power@example.ac.uk", "Eileen Power", null);
        Map body = new HashMap();
        body.put("message", "record-claimed");
        body.put("to", "Eileen.Power@example.ac.uk");
        body.put("name", "Eileen Power");
        body.put("claimant", "E. E. Power");
        body.put("record", "Eileen Power");
        body.put("person", "1999.2/0001");
        body.put("yours", "yes");
        job.writeBody(body);
        Message letter = letter(job);
        String text = letter.getText();
        assert(text, text.indexOf("Dear Eileen Power,") >= 0);
        assert(text, hasLine(text, "E. E. Power"));
        assert(text, text.indexOf("That record is yours") >= 0);
        assert(text, text.indexOf("sign in with") >= 0);
        assert(text, text.indexOf("Both names are then shown") >= 0);
        assert(text, text.indexOf("The editors made") < 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0001/claim"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-3, 6.3 */
    public void testAHolderIsToldThatThePressJoinedTheirRecord()
            throws Exception {
        Message letter = letter(ofTwoRecords("records-joined",
                                             "1999.2/0002"));
        assertEquals("Two records of Open Press are stated to be one person",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, text.indexOf("Dear Miles McCarthy,") >= 0);
        assert(text, hasLine(text, "    Miles McCarthy"));
        assert(text, hasLine(text, "    M. J. McCarthy"));
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0002"));
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0002/same"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-3, 7.3 */
    public void testAHolderIsToldThatTwoRecordsAreParted()
            throws Exception {
        Message letter = letter(ofTwoRecords("records-parted",
                                             "1999.2/0003"));
        assertEquals("Two records of Open Press are no longer one person",
                     letter.getSubject());
        String text = letter.getText();
        assert(text, hasLine(text, "    Miles McCarthy"));
        assert(text, hasLine(text, "    M. J. McCarthy"));
        assert(text, text.indexOf("two people") >= 0);
        assert(text, hasLine(text, "http://www.openpress.example.org"
                                   + "/people/1999.2/0003"));
        assertReadsWellInPine(letter);
    }

    /** IDENT-3, 7.3: no address for whoever has no page of their own. */
    public void testAHolderWithoutAPageIsToldThatTwoRecordsAreParted()
            throws Exception {
        Message letter = letter(ofTwoRecords("records-parted", null));
        assert(letter.getText(), hasLine(letter.getText(),
                                         "    M. J. McCarthy"));
        assert(letter.getText(), letter.getText().indexOf("/people/") < 0);
        assertReadsWellInPine(letter);
    }
}
