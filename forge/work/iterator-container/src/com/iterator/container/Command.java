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

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * One thing done by one component of a wiring, and then an end: for
 * what is done from the shell or from cron with the program's own
 * parts.
 *
 * <pre>
 *     java com.iterator.container.Command /etc/openpress/web \
 *             migrator migrate
 * </pre>
 *
 * The components are made and none is started; the method, which
 * takes no arguments, is called on the one named.
 */
public class Command {

    private File wiring;
    private String component;
    private String method;

    public Command(File wiring, String component, String method) {
        this.wiring = wiring;
        this.component = component;
        this.method = method;
    }

    /**
     * @exception WiringException if the wiring cannot be made, has
     *            no such component, the component no such method,
     *            or the method throws; the message begins with the
     *            name of the file
     */
    public void run() {
        Container container = Container.read(wiring);
        Object called;
        try {
            called = container.get(component);
        } catch (IllegalArgumentException e) {
            throw new WiringException(wiring.getPath() + ": "
                                      + e.getMessage());
        }
        String label = wiring.getPath() + ": component " + component;
        try {
            Method found = called.getClass().getMethod(method, new Class[0]);
            found.invoke(called, new Object[0]);
        } catch (NoSuchMethodException e) {
            throw new WiringException(label + " has no public method "
                                      + method + "()");
        } catch (IllegalAccessException e) {
            throw new WiringException(label + ": " + method + "(): " + e);
        } catch (InvocationTargetException e) {
            throw new WiringException(label + ": " + method + "(): "
                                      + e.getTargetException());
        }
    }

    /**
     * The arguments are the file of the wiring, the name of a
     * component and the name of a method.  The exit status is 0
     * when the method returned and 1 when anything went wrong,
     * which is said on the standard error.
     */
    public static void main(String[] arguments) {
        if (arguments.length != 3) {
            System.err.println("usage: java " + Command.class.getName()
                               + " WIRING-FILE COMPONENT METHOD");
            System.exit(1);
        }
        try {
            new Command(new File(arguments[0]), arguments[1], arguments[2])
                    .run();
        } catch (WiringException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
        System.exit(0);
    }
}
