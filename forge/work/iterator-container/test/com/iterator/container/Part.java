/*
 * iterator-container: makes the parts of a program and joins them up.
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
package com.iterator.container;

import java.util.List;

/** For the tests: a component that keeps a journal of its life. */
public class Part {

    private String name;
    private List journal;

    public Part(String name, List journal) {
        if ("unmakeable".equals(name)) {
            throw new IllegalArgumentException("no such part");
        }
        this.name = name;
        this.journal = journal;
    }

    public static Part spare(String name, List journal) {
        return new Part("spare " + name, journal);
    }

    public String getName() {
        return name;
    }

    public List getJournal() {
        return journal;
    }

    public void start() {
        if ("stuck".equals(name)) {
            throw new IllegalStateException("will not turn");
        }
        journal.add("start " + name);
    }

    public void stop() {
        journal.add("stop " + name);
        if ("jammed".equals(name)) {
            throw new IllegalStateException("will not let go");
        }
    }
}
