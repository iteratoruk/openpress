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

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.bind.Binder;
import com.iterator.bind.Reason;
import com.iterator.bind.Refusal;
import com.iterator.commons.secret.Secret;

/**
 * What a reader filled in and sent: the texts as they were typed,
 * and, once the action has looked at them, why any of them was not
 * accepted.
 *
 * <pre>
 *     Form form = new Form(request, new String[] {"title", "pages"});
 *     if (request.getMethod().equals("POST")) {
 *         Submission submission = new Submission();
 *         form.bind(binder, submission);
 *         form.require("title");
 *         if (form.isAcceptable()) {
 *             ... do what was asked ...
 *             form.accepted();
 *             return Response.redirect("/submissions");
 *         }
 *     }
 *     values.put("form", form);
 *     return Response.html(templates.render("submit.html", values));
 * </pre>
 *
 * and in the template, with a line in the form for the token:
 *
 * <pre>
 *     &lt;input type="hidden" name="token" value="${form.token}"&gt;
 *     &lt;input name="title" value="${form.texts.title}"&gt;
 *     #if form.refusals.title
 *     &lt;p class="refusal"&gt;${form.refusals.title}&lt;/p&gt;
 *     #end
 * </pre>
 *
 * A form sent by POST without the token it was shown with is not
 * acceptable; that is how the same form sent twice is known.
 */
public class Form {

    /**
     * The name under which what is wrong with the form as a whole
     * is said, and not with any one field.
     */
    public static final String WHOLE = "form";

    /** The name of the hidden field, and of the text in the session. */
    private static final String TOKEN = "token";

    private Request request;
    private String[] fields;
    private Map texts = new HashMap();
    private Map refusals = new HashMap();

    /**
     * @param fields the names of the fields the form has; nothing
     *        else that was sent is looked at
     */
    public Form(Request request, String[] fields) {
        this.request = request;
        this.fields = fields;
        for (int i = 0; i < fields.length; i++) {
            String text = request.getParameter(fields[i]);
            if (text != null) {
                texts.put(fields[i], text);
            }
        }
        if (request.getMethod().equals("POST")) {
            Session session = request.getSession();
            String shown = session == null ? null : session.get(TOKEN);
            if (shown == null || !shown.equals(request.getParameter(TOKEN))) {
                refuse(WHOLE, "This form has been sent already, or has"
                        + " waited too long.  Please look it over and"
                        + " send it again.");
            }
        }
    }

    /**
     * The text of a field as it was typed; null if none was sent.
     *
     * @exception IllegalArgumentException if the form has no such
     *            field
     */
    public String getText(String field) {
        mustBeAField(field);
        return (String) texts.get(field);
    }

    /** The texts as typed, by field; they cannot be changed. */
    public Map getTexts() {
        return Collections.unmodifiableMap(texts);
    }

    /**
     * Why texts were not accepted, in words for the reader, by
     * field; and under "form" what is wrong with the whole.  They
     * cannot be changed here.
     */
    public Map getRefusals() {
        return Collections.unmodifiableMap(refusals);
    }

    /**
     * Binds the fields to the properties of a bean of the same
     * names.  A text that is no value of its property's type is
     * refused; the others are bound all the same.
     *
     * @exception IllegalArgumentException if a field is not a
     *            property that can be bound to
     */
    public void bind(Binder binder, Object bean) {
        List refused = binder.bind(bean, texts);
        for (int i = 0; i < refused.size(); i++) {
            Refusal refusal = (Refusal) refused.get(i);
            Reason reason = refusal.getReason();
            if (reason == Reason.NO_SUCH_PROPERTY
                    || reason == Reason.NO_CONVERTER) {
                throw new IllegalArgumentException("the field "
                        + refusal.getName() + " cannot be bound to a "
                        + bean.getClass().getName() + ": " + reason);
            }
            refuse(refusal.getName(), wanted(refusal));
        }
    }

    /** What to say to someone whose text was not a value. */
    private static String wanted(Refusal refusal) {
        Class type = refusal.getType();
        if (refusal.getReason() == Reason.NOT_A_VALUE && type != null) {
            if (type == Integer.class || type == Integer.TYPE
                    || type == Long.class || type == Long.TYPE) {
                return "This should be a whole number.";
            }
            if (type == BigDecimal.class) {
                return "This should be a number.";
            }
            if (Date.class.isAssignableFrom(type)) {
                return "This should be a date, written like 2000-01-31.";
            }
        }
        return "This is not what was wanted here.";
    }

    /** Refuses a field that was left empty or not sent. */
    public void require(String field) {
        String text = getText(field);
        if (text == null || text.trim().length() == 0) {
            refuse(field, "This is needed.");
        }
    }

    /**
     * Refuses the text of a field, or with the name "form" the form
     * as a whole.  The first refusal of a field is the one kept.
     *
     * @param words why, for the reader
     */
    public void refuse(String field, String words) {
        if (!field.equals(WHOLE)) {
            mustBeAField(field);
        }
        if (!refusals.containsKey(field)) {
            refusals.put(field, words);
        }
    }

    /** Whether nothing in it has been refused. */
    public boolean isAcceptable() {
        return refusals.isEmpty();
    }

    /**
     * The token for the hidden field named "token".  It is kept in
     * the session, which is begun if there was none.
     */
    public String getToken() {
        Session session = request.beginSession();
        String token = session.get(TOKEN);
        if (token == null) {
            token = Secret.next();
            session.put(TOKEN, token);
        }
        return token;
    }

    /**
     * Says that the form has been acted on.  Its token is given up,
     * so that the same form sent again will be refused.
     *
     * @exception IllegalStateException if the form is not
     *            acceptable
     */
    public void accepted() {
        if (!isAcceptable()) {
            throw new IllegalStateException("a form with refusals in it"
                    + " cannot have been acted on: " + refusals);
        }
        Session session = request.getSession();
        if (session != null) {
            session.remove(TOKEN);
        }
    }

    private void mustBeAField(String name) {
        for (int i = 0; i < fields.length; i++) {
            if (fields[i].equals(name)) {
                return;
            }
        }
        throw new IllegalArgumentException("the form has no field " + name);
    }
}
