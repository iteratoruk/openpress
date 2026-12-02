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

/**
 * What a claimer records of an attempt that failed.  Public only so
 * that iterator-bind can read it.
 */
public class FailedAttempt {

    private Integer sequence;
    private String trouble;
    private String retryAfter;

    FailedAttempt(Integer sequence, String trouble, int secondsBeforeRetry) {
        this.sequence = sequence;
        this.trouble = trouble;
        this.retryAfter = secondsBeforeRetry + " seconds";
    }

    public Integer getSequence() {
        return sequence;
    }

    public String getTrouble() {
        return trouble;
    }

    /** How long before the job may be tried again, as a timespan. */
    public String getRetryAfter() {
        return retryAfter;
    }
}
