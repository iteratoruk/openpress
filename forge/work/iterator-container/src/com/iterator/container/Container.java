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
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.iterator.commons.convert.ConversionException;
import com.iterator.commons.convert.ConverterRegistry;
import com.iterator.commons.literal.ObjectLiteral;

/**
 * The components of a program, made and joined as its wiring says.
 * The wiring is an object literal, read by ObjectLiteral; each
 * member is a component:
 *
 * <pre>
 * {
 *   // Eight connections are plenty for one web server.
 *   pool: { class: "com.iterator.sql.ConnectionPool",
 *           args: ["jdbc:postgresql://db/openpress", "openpress",
 *                  "password", 8],
 *           stop: "close" },
 *   database: { class: "com.iterator.sql.Database",
 *               args: [{ ref: "pool" }, { ref: "mapper" }] },
 *   ...
 * }
 * </pre>
 *
 * A component is given what it needs in its constructor.  It need
 * know nothing of the container, and no class has to be written in
 * any special way to be a component.  The note doc/container.txt
 * has the whole of it.
 */
public class Container {

    /** Marks an argument that a parameter will not take. */
    private static final Object NO_FIT = new Object();

    private Map wiring;
    private ConverterRegistry converters;

    /** The components that have names, by name. */
    private Map made = new HashMap();

    /** Every component, a Component, in the order they were made. */
    private List order = new ArrayList();

    /** How many of them starting has got to. */
    private int reached = 0;

    /**
     * Makes every component of a wiring.
     *
     * @exception WiringException if the wiring is mistaken or a
     *            component cannot be made
     */
    public Container(Map wiring) {
        this(wiring, new ConverterRegistry());
    }

    /**
     * @param converters what turns the text of the wiring into the
     *        numbers, dates and so on that constructors take
     */
    public Container(Map wiring, ConverterRegistry converters) {
        this.wiring = wiring;
        this.converters = converters;
        // In the order of their names, so that the same wiring is
        // always made in the same order.
        for (Iterator i = new TreeSet(wiring.keySet()).iterator();
                i.hasNext();) {
            named((String) i.next(), new ArrayList());
        }
    }

    /**
     * Makes the components of the wiring in a file.  They are not
     * started.
     *
     * @exception WiringException if the file cannot be read or the
     *            wiring is mistaken; the message begins with the
     *            name of the file
     */
    public static Container read(File wiring) {
        try {
            return new Container(ObjectLiteral.read(text(wiring)));
        } catch (IOException e) {
            throw new WiringException(wiring.getPath() + ": " + e);
        } catch (IllegalArgumentException e) {
            throw new WiringException(wiring.getPath() + ": "
                                      + e.getMessage());
        } catch (WiringException e) {
            throw new WiringException(wiring.getPath() + ": "
                                      + e.getMessage());
        }
    }

    private static String text(File file) throws IOException {
        Reader in = new FileReader(file);
        try {
            StringBuffer text = new StringBuffer();
            char[] some = new char[4096];
            for (int n = in.read(some); n >= 0; n = in.read(some)) {
                text.append(some, 0, n);
            }
            return text.toString();
        } finally {
            in.close();
        }
    }

    /**
     * The component of that name.
     *
     * @exception IllegalArgumentException if there is none
     */
    public Object get(String name) {
        if (!made.containsKey(name)) {
            throw new IllegalArgumentException("there is no component "
                                               + name);
        }
        return made.get(name);
    }

    /**
     * Starts the components that are to be started, each after
     * those it needs.  If one will not start, those already started
     * are stopped again.
     *
     * @exception WiringException if one will not start
     */
    public void start() {
        while (reached < order.size()) {
            Component next = (Component) order.get(reached);
            try {
                next.call(next.start, "started");
            } catch (WiringException e) {
                try {
                    stop();
                } catch (WiringException alreadyInTrouble) {
                }
                throw e;
            }
            reached++;
        }
    }

    /**
     * Stops the components that are to be stopped, in the opposite
     * order to that of starting.  One that will not stop does not
     * keep the rest from being stopped.
     *
     * @exception WiringException if any would not stop; the first
     */
    public void stop() {
        WiringException first = null;
        while (reached > 0) {
            reached--;
            Component last = (Component) order.get(reached);
            try {
                last.call(last.stop, "stopped");
            } catch (WiringException e) {
                if (first == null) {
                    first = e;
                }
            }
        }
        if (first != null) {
            throw first;
        }
    }

    /** One component, and how it is started and stopped. */
    private static class Component {

        String label;
        Object object;
        Method start;
        Method stop;

        void call(Method method, String done) {
            if (method == null) {
                return;
            }
            try {
                method.invoke(object, new Object[0]);
            } catch (InvocationTargetException e) {
                throw new WiringException(label + ": could not be " + done
                        + ": " + e.getTargetException());
            } catch (IllegalAccessException e) {
                throw new WiringException(label + ": could not be " + done
                        + ": " + e);
            }
        }
    }

    // Making

    /**
     * The component of that name, made now if it has not been.
     *
     * @param neededBy the names of the components being made that
     *        led here, outermost first
     */
    private Object named(String name, List neededBy) {
        if (made.containsKey(name)) {
            return made.get(name);
        }
        if (neededBy.contains(name)) {
            StringBuffer circle = new StringBuffer("components ");
            for (int i = neededBy.indexOf(name); i < neededBy.size(); i++) {
                circle.append(neededBy.get(i)).append(" -> ");
            }
            throw new WiringException(circle + name + " need each other");
        }
        String label = "component " + name;
        if (!wiring.containsKey(name)) {
            throw new WiringException("component "
                    + neededBy.get(neededBy.size() - 1)
                    + ": there is no component " + name);
        }
        Object description = wiring.get(name);
        if (!(description instanceof Map)) {
            throw new WiringException(label + ": an object was expected,"
                                      + " with a class");
        }
        List chain = new ArrayList(neededBy);
        chain.add(name);
        Object object = described((Map) description, label, chain);
        made.put(name, object);
        return object;
    }

    /** Makes the component a description describes. */
    private Object described(Map description, String label, List chain) {
        for (Iterator i = description.keySet().iterator(); i.hasNext();) {
            Object key = i.next();
            if (!"class".equals(key) && !"args".equals(key)
                    && !"method".equals(key) && !"start".equals(key)
                    && !"stop".equals(key)) {
                throw new WiringException(label + ": \"" + key
                                          + "\" is not understood");
            }
        }
        Object className = description.get("class");
        if (!(className instanceof String)) {
            throw new WiringException(label + ": it has no class");
        }
        Class named;
        try {
            named = Class.forName((String) className);
        } catch (ClassNotFoundException e) {
            throw new WiringException(label + ": there is no class "
                                      + className);
        }
        Object args = description.get("args");
        if (args != null && !(args instanceof List)) {
            throw new WiringException(label + ": args is not an array");
        }
        List arguments = args == null ? new ArrayList()
                : resolved((List) args, label, chain);

        Component component = new Component();
        component.label = label;
        component.object = description.get("method") == null
                ? constructed(named, arguments, label)
                : produced(named, String.valueOf(description.get("method")),
                           arguments, label);
        component.start = lifecycle(component, description.get("start"));
        component.stop = lifecycle(component, description.get("stop"));
        order.add(component);
        return component.object;
    }

    /**
     * The arguments of a description with every reference followed
     * and every component written in place made.  What is left is
     * text, numbers, truth values, nulls, components (each in a
     * Made) and Lists of the same.
     */
    private List resolved(List args, String label, List chain) {
        List resolved = new ArrayList();
        for (int i = 0; i < args.size(); i++) {
            Object arg = args.get(i);
            String place = "argument " + (i + 1);
            if (arg instanceof List) {
                resolved.add(resolved((List) arg, label + ", " + place,
                                      chain));
            } else if (arg instanceof Map) {
                Map object = (Map) arg;
                if (object.size() == 1 && object.get("ref") instanceof String) {
                    resolved.add(new Made(named((String) object.get("ref"),
                                                chain)));
                } else if (object.containsKey("class")) {
                    resolved.add(new Made(described(object,
                            label + ", " + place, chain)));
                } else {
                    throw new WiringException(label + ": " + place
                            + " is an object with neither a ref nor a"
                            + " class");
                }
            } else {
                resolved.add(arg);
            }
        }
        return resolved;
    }

    /** An argument that is a component, as against text. */
    private static class Made {

        Object object;

        Made(Object object) {
            this.object = object;
        }
    }

    private Object constructed(Class named, List arguments, String label) {
        Constructor[] all = named.getConstructors();
        Constructor chosen = null;
        Object[] fitted = null;
        for (int i = 0; i < all.length; i++) {
            Object[] fit = fit(arguments, all[i].getParameterTypes());
            if (fit != null) {
                if (chosen != null) {
                    throw new WiringException(label + ": more than one"
                            + " public constructor of " + named.getName()
                            + " takes these " + arguments.size()
                            + " arguments");
                }
                chosen = all[i];
                fitted = fit;
            }
        }
        if (chosen == null) {
            throw new WiringException(label + ": no public constructor of "
                    + named.getName() + " takes these " + arguments.size()
                    + " arguments");
        }
        try {
            return chosen.newInstance(fitted);
        } catch (InvocationTargetException e) {
            throw new WiringException(label + ": " + e.getTargetException());
        } catch (Exception e) {
            throw new WiringException(label + ": " + e);
        }
    }

    /** What a public static method of a class returns. */
    private Object produced(Class named, String method, List arguments,
                            String label) {
        Method[] all = named.getMethods();
        Method chosen = null;
        Object[] fitted = null;
        for (int i = 0; i < all.length; i++) {
            if (!all[i].getName().equals(method)
                    || !Modifier.isStatic(all[i].getModifiers())) {
                continue;
            }
            Object[] fit = fit(arguments, all[i].getParameterTypes());
            if (fit != null) {
                if (chosen != null) {
                    throw new WiringException(label + ": more than one"
                            + " public static method " + method + " of "
                            + named.getName() + " takes these "
                            + arguments.size() + " arguments");
                }
                chosen = all[i];
                fitted = fit;
            }
        }
        if (chosen == null) {
            throw new WiringException(label + ": no public static method "
                    + method + " of " + named.getName() + " takes these "
                    + arguments.size() + " arguments");
        }
        try {
            return chosen.invoke(null, fitted);
        } catch (InvocationTargetException e) {
            throw new WiringException(label + ": " + e.getTargetException());
        } catch (Exception e) {
            throw new WiringException(label + ": " + e);
        }
    }

    private Method lifecycle(Component component, Object method) {
        if (method == null) {
            return null;
        }
        try {
            return component.object.getClass().getMethod(
                    String.valueOf(method), new Class[0]);
        } catch (NoSuchMethodException e) {
            throw new WiringException(component.label + ": "
                    + component.object.getClass().getName()
                    + " has no public method " + method + "()");
        }
    }

    // Fitting arguments to parameters

    /**
     * The arguments as the parameters want them; null if there are
     * not as many of the one as of the other, or any will not fit.
     */
    private Object[] fit(List arguments, Class[] parameters) {
        if (arguments.size() != parameters.length) {
            return null;
        }
        Object[] fitted = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            fitted[i] = fit(arguments.get(i), parameters[i]);
            if (fitted[i] == NO_FIT) {
                return null;
            }
        }
        return fitted;
    }

    /** One argument as a parameter wants it, or NO_FIT. */
    private Object fit(Object argument, Class parameter) {
        if (argument == null) {
            return parameter.isPrimitive() ? NO_FIT : null;
        }
        if (argument instanceof Made) {
            Object object = ((Made) argument).object;
            return parameter.isInstance(object) ? object : NO_FIT;
        }
        if (argument instanceof List) {
            return fit((List) argument, parameter);
        }
        if (parameter.isInstance(argument)) {
            return argument;
        }
        // Text may become whatever there is a converter for.  A
        // number or a truth value is not text for a String: write
        // it in quotes if a String is meant.
        if (parameter == String.class
                || !converters.hasConverterFor(parameter)) {
            return NO_FIT;
        }
        if (argument instanceof Boolean && parameter != boolean.class) {
            return NO_FIT;
        }
        try {
            return converters.fromText(argument.toString(), parameter);
        } catch (ConversionException e) {
            return NO_FIT;
        }
    }

    /** A list of arguments as an array or a List, or NO_FIT. */
    private Object fit(List arguments, Class parameter) {
        if (parameter.isArray()) {
            Class member = parameter.getComponentType();
            Object array = Array.newInstance(member, arguments.size());
            for (int i = 0; i < arguments.size(); i++) {
                Object fitted = fit(arguments.get(i), member);
                if (fitted == NO_FIT) {
                    return NO_FIT;
                }
                Array.set(array, i, fitted);
            }
            return array;
        }
        if (!parameter.isAssignableFrom(ArrayList.class)) {
            return NO_FIT;
        }
        List list = new ArrayList();
        for (int i = 0; i < arguments.size(); i++) {
            Object fitted = fit(arguments.get(i), Object.class);
            if (fitted == NO_FIT) {
                return NO_FIT;
            }
            list.add(fitted);
        }
        return list;
    }
}
