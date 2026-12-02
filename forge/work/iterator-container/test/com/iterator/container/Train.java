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

/** For the tests: a component that takes an array and a list. */
public class Train {

    private Part[] parts;
    private List names;
    private long[] weights;

    public Train(Part[] parts, List names, long[] weights) {
        this.parts = parts;
        this.names = names;
        this.weights = weights;
    }

    public Part[] getParts() {
        return parts;
    }

    public List getNames() {
        return names;
    }

    public long[] getWeights() {
        return weights;
    }
}
