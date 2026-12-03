/*
 * iterator-web: answering requests from the web.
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
package com.iterator.web;

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.commons.convert.ConverterRegistry;

/**
 * Note WEB-2, sections 5 and 6.
 */
public class FormTest extends TestCase {

    private static final String[] FIELDS = {"title", "pages", "receivedOn"};

    private Binder binder = new Binder(new ConverterRegistry());

    public FormTest(String name) {
        super(name);
    }

    /** A form being asked for, to be shown. */
    private static Request asking() {
        return new Request("r1", "GET", "/submit", null);
    }

    /**
     * A form sent with its token, the texts given as name, text,
     * name, text.
     */
    private static Request sending(String[] pairs) {
        Request first = new Request("r1", "POST", "/submit", null);
        Map sent = new HashMap();
        sent.put("token", new Form(first, FIELDS).getToken());
        for (int i = 0; i < pairs.length; i += 2) {
            sent.put(pairs[i], pairs[i + 1]);
        }
        return first.with(sent);
    }

    /** 5.1 */
    public void testTheTextsAsTheyWereTyped() {
        Form form = new Form(sending(new String[] {
            "title", " On Snails ", "pages", "twelve", "other", "x",
        }), FIELDS);
        assertEquals(" On Snails ", form.getText("title"));
        assertEquals("twelve", form.getText("pages"));
        assert(form.getText("receivedOn") == null);
        assertEquals(" On Snails ", form.getTexts().get("title"));
        assert("not a field", !form.getTexts().containsKey("other"));
        assert("not a field", !form.getTexts().containsKey("token"));
        try {
            form.getText("other");
            fail("gave the text of what is not a field");
        } catch (IllegalArgumentException expected) {
        }
    }

    /** 5.2 */
    public void testTheFieldsAreBoundToABean() {
        Form form = new Form(sending(new String[] {
            "title", "On Snails", "pages", "12", "receivedOn", "2000-01-31",
        }), FIELDS);
        Submission submission = new Submission();
        form.bind(binder, submission);
        assert(form.isAcceptable());
        assert(form.getRefusals().isEmpty());
        assertEquals("On Snails", submission.getTitle());
        assertEquals(new Integer(12), submission.getPages());
        assertNotNull("received", submission.getReceivedOn());
    }

    /** 5.2 */
    public void testWhatIsNotAFieldNeverReachesTheBean() {
        Form form = new Form(sending(new String[] {
            "title", "On Snails", "editor", "true",
        }), FIELDS);
        Submission submission = new Submission();
        form.bind(binder, submission);
        assert(form.isAcceptable());
        assertEquals("On Snails", submission.getTitle());
        assert(!submission.isEditor());
    }

    /** 5.3, 5.4, 5.5 */
    public void testATextThatCannotBeBoundIsRefusedInWords() {
        Form form = new Form(sending(new String[] {
            "title", "On Snails", "pages", "twelve",
            "receivedOn", "31/1/2000",
        }), FIELDS);
        Submission submission = new Submission();
        form.bind(binder, submission);
        assert(!form.isAcceptable());
        assertEquals("This should be a whole number.",
                     form.getRefusals().get("pages"));
        assertEquals("This should be a date, written like 2000-01-31.",
                     form.getRefusals().get("receivedOn"));
        assert(!form.getRefusals().containsKey("title"));
        assertEquals("twelve", form.getTexts().get("pages"));
        assertEquals("On Snails", submission.getTitle());
    }

    /** 5.2: a field the bean has no place for is our mistake. */
    public void testAFieldThatIsNoPropertyIsAMistakeInTheProgram() {
        Form form = new Form(sending(new String[] {"colour", "red"}),
                             new String[] {"title", "colour"});
        try {
            form.bind(binder, new Submission());
            fail("bound a field the bean has not got");
        } catch (IllegalArgumentException expected) {
            assert(expected.getMessage(),
                   expected.getMessage().indexOf("colour") >= 0);
        }
    }

    /** 5.3 */
    public void testAFieldMayBeRequired() {
        Form form = new Form(sending(new String[] {
            "title", "   ", "pages", "12",
        }), FIELDS);
        form.require("title");
        form.require("pages");
        form.require("receivedOn");
        assert(!form.isAcceptable());
        assertEquals("This is needed.", form.getRefusals().get("title"));
        assertEquals("This is needed.", form.getRefusals().get("receivedOn"));
        assert(!form.getRefusals().containsKey("pages"));
    }

    /** 5.3 */
    public void testAnActionRefusesForReasonsOfItsOwn() {
        Form form = new Form(sending(new String[] {"pages", "0"}), FIELDS);
        assert(form.isAcceptable());
        form.refuse("pages", "A paper has at least one page.");
        form.refuse("pages", "Said too late.");
        form.refuse("form", "We are closed until Monday.");
        assert(!form.isAcceptable());
        assertEquals("A paper has at least one page.",
                     form.getRefusals().get("pages"));
        assertEquals("We are closed until Monday.",
                     form.getRefusals().get("form"));
        try {
            form.refuse("other", "No such field.");
            fail("refused what is not a field");
        } catch (IllegalArgumentException expected) {
        }
    }

    /** 5.3: the first refusal of a field is the one kept. */
    public void testBindingDoesNotReplaceAnEarlierRefusal() {
        Form form = new Form(sending(new String[] {"pages", "twelve"}),
                             FIELDS);
        form.refuse("pages", "Said first.");
        form.bind(binder, new Submission());
        assertEquals("Said first.", form.getRefusals().get("pages"));
    }

    /** 6.1 */
    public void testAFormShownCarriesATokenKeptInTheSession() {
        Request request = asking();
        Form form = new Form(request, FIELDS);
        assert("nothing is begun until the token is wanted",
               request.getSession() == null);
        String token = form.getToken();
        assertEquals(32, token.length());
        assertEquals(token, request.getSession().get("token"));
        assertEquals(token, form.getToken());
        assertEquals(token, new Form(request, FIELDS).getToken());
        assert(form.isAcceptable());
    }

    /** 6.2 */
    public void testAFormSentWithoutTheTokenIsRefused() {
        Map sent = new HashMap();
        sent.put("title", "On Snails");
        Request request = new Request("r1", "POST", "/submit", sent);
        Form form = new Form(request, FIELDS);
        assert(!form.isAcceptable());
        assertNotNull("said under \"form\"", form.getRefusals().get("form"));
        assertEquals("On Snails", form.getTexts().get("title"));

        // And it is shown again with a good one.
        sent.put("token", form.getToken());
        assert(new Form(request.with(sent), FIELDS).isAcceptable());
    }

    /** 6.2 */
    public void testAFormSentWithAnotherTokenIsRefused() {
        Request request = sending(new String[] {"title", "On Snails"});
        assert(new Form(request, FIELDS).isAcceptable());
        Map other = new HashMap();
        other.put("token", "0123456789abcdef0123456789abcdef");
        assert(!new Form(request.with(other), FIELDS).isAcceptable());
        other.put("token", "");
        assert(!new Form(request.with(other), FIELDS).isAcceptable());
    }

    /** 6.3 */
    public void testTheTokenIsGivenUpWhenTheFormHasBeenActedOn() {
        Request request = sending(new String[] {"title", "On Snails"});
        Form form = new Form(request, FIELDS);
        assert(form.isAcceptable());
        form.accepted();
        assert(request.getSession().get("token") == null);

        Form again = new Form(request, FIELDS);
        assert("the same form sent again", !again.isAcceptable());
        assertNotNull("said under \"form\"", again.getRefusals().get("form"));
    }

    /** 6.3: only a form that is acceptable can have been acted on. */
    public void testAFormThatWasRefusedCannotBeSaidToBeAccepted() {
        Form form = new Form(sending(new String[] {"title", ""}), FIELDS);
        form.require("title");
        try {
            form.accepted();
            fail("accepted a form with a refusal in it");
        } catch (IllegalStateException expected) {
        }
    }
}
