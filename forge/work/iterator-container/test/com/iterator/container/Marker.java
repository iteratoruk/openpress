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

import java.io.FileWriter;
import java.io.IOException;

/**
 * For the tests: a component that shows it was started and stopped
 * by making files.
 */
public class Marker {

    private String path;

    public Marker(String path) {
        this.path = path;
    }

    public void start() throws IOException {
        new FileWriter(path + ".started").close();
    }

    public void stop() throws IOException {
        new FileWriter(path + ".stopped").close();
    }

    /** Writes the text to a file of that name beside the others. */
    public void note(String name, String text) throws IOException {
        FileWriter writer = new FileWriter(path + "." + name);
        writer.write(text);
        writer.close();
    }
}
