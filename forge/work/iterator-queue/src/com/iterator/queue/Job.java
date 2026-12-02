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

import java.util.List;
import java.util.Map;

import com.iterator.bind.Binder;
import com.iterator.commons.literal.ObjectLiteral;

/**
 * One piece of work to be done later.  Whoever puts a job sets its
 * correlation, content type and body; the rest of the envelope is
 * the library's to set.
 */
public class Job {

    public static final String WAITING = "waiting";
    public static final String CLAIMED = "claimed";
    public static final String DONE = "done";
    public static final String FAILED = "failed";

    /** The content type of a body that is an object literal. */
    public static final String OBJECT_LITERAL = "text/x-object-literal";

    private Integer sequence;
    private String queue;
    private String correlation;
    private String contentType;
    private String body;
    private String state;
    private int attempts;
    private String trouble;
    private boolean due;

    /** The number the database gave it; null until it has been put. */
    public Integer getSequence() {
        return sequence;
    }

    public void setSequence(Integer sequence) {
        this.sequence = sequence;
    }

    public String getQueue() {
        return queue;
    }

    public void setQueue(String queue) {
        this.queue = queue;
    }

    /** What ties the job to what caused it.  Carried, not read. */
    public String getCorrelation() {
        return correlation;
    }

    public void setCorrelation(String correlation) {
        this.correlation = correlation;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    /** What was said of the last attempt that failed; null if none. */
    public String getTrouble() {
        return trouble;
    }

    public void setTrouble(String trouble) {
        this.trouble = trouble;
    }

    /**
     * Whether the job might be attempted, by the database's clock,
     * when it was read from the table.
     */
    public boolean isDue() {
        return due;
    }

    public void setDue(boolean due) {
        this.due = due;
    }

    /**
     * Makes the body an object literal, and sets the content type
     * to say so.
     *
     * @param object what ObjectLiteral can write
     */
    public void writeBody(Map object) {
        body = ObjectLiteral.write(object);
        contentType = OBJECT_LITERAL;
    }

    /**
     * Reads the body, an object literal, into a bean.
     *
     * @return what the bean would not take, as the binder's Refusals;
     *         empty if it took everything
     * @exception IllegalStateException if the content type says the
     *            body is something else
     * @exception IllegalArgumentException if the body is not an
     *            object literal for all that
     */
    public List readBody(Binder binder, Object bean) {
        if (!OBJECT_LITERAL.equals(contentType)) {
            throw new IllegalStateException("job " + sequence
                    + ": the body is " + contentType + ", not "
                    + OBJECT_LITERAL);
        }
        Map object;
        try {
            object = ObjectLiteral.read(body == null ? "" : body);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("job " + sequence + ": body: "
                                               + e.getMessage());
        }
        return binder.bind(bean, ObjectLiteral.texts(object));
    }
}
