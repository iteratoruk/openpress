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

/** For the tests: a component that needs another, and a number. */
public class Engine {

    private Part pump;
    private int rate;

    public Engine(Part pump, int rate) {
        this.pump = pump;
        this.rate = rate;
    }

    public Part getPump() {
        return pump;
    }

    public int getRate() {
        return rate;
    }

    public void begin() {
        pump.getJournal().add("begin engine");
    }

    public void end() {
        pump.getJournal().add("end engine");
    }
}
