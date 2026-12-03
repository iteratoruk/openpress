/*
 * iterator-bind: binds text to the properties of beans.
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
package com.iterator.bind;

import java.beans.IndexedPropertyDescriptor;
import java.beans.PropertyDescriptor;
import java.beans.PropertyVetoException;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.iterator.commons.StringUtil;
import com.iterator.commons.convert.ConversionException;
import com.iterator.commons.convert.ConverterRegistry;

/**
 * Puts named texts into the properties of a bean.  See doc/binding.txt.
 */
public class Binder {

    private ConverterRegistry converters;
    private int highestSubscript = 255;
    private PropertyTable properties = new PropertyTable();

    public Binder(ConverterRegistry converters) {
        this.converters = converters;
    }

    /**
     * Sets the highest subscript a path may use; any higher is refused.
     * The sender of the text chooses the subscripts, and a bean may be
     * made to grow to hold the member asked for, so there has to be a
     * ceiling.  It is 255 unless set otherwise.
     */
    public void setHighestSubscript(int highestSubscript) {
        this.highestSubscript = highestSubscript;
    }

    /**
     * @param texts names, each with the text for the property it names;
     *              a name may be a path (doc/binding-2.txt)
     * @return a Refusal for each text that could not be bound; an empty
     *         list if the binding succeeded
     */
    public List bind(Object bean, Map texts) {
        List refusals = new ArrayList();
        for (Iterator i = texts.entrySet().iterator(); i.hasNext();) {
            Map.Entry pair = (Map.Entry) i.next();
            String name = (String) pair.getKey();
            String text = (String) pair.getValue();
            try {
                follow(bean, StringUtil.split(name, '.'), text);
            } catch (Refused refused) {
                refusals.add(new Refusal(name, text, refused.type,
                                         refused.reason));
            }
        }
        return refusals;
    }

    /**
     * Follows a path from a bean and sets what it ends at from the text.
     */
    private void follow(Object bean, String[] path, String text)
            throws Refused {
        Object reached = bean;
        for (int s = 0; s < path.length; s++) {
            boolean last = s == path.length - 1;
            String name = nameIn(path[s]);
            int index = subscriptIn(path[s]);
            PropertyDescriptor property = propertyOf(reached, name);
            if (property == null) {
                throw new Refused(null, Reason.NO_SUCH_PROPERTY);
            }
            if (index == NONE) {
                if (last) {
                    set(reached, property, text);
                } else {
                    reached = nestedBean(reached, property);
                }
            } else {
                if (last) {
                    Class type = memberType(reached, property, index);
                    writeMember(reached, property, index,
                                valueOf(text, type), type);
                } else {
                    reached = memberBean(reached, property, index);
                }
            }
        }
    }

    /** What subscriptIn answers for a segment without a subscript. */
    /**
     * The value a path leads to in a bean, or null if the value, or a
     * bean or member on the way to it, is absent.  The bean is not
     * changed.
     *
     * @exception IllegalArgumentException if the path cannot be followed
     */
    public Object read(Object bean, String path) {
        String[] segments = StringUtil.split(path, '.');
        Object reached = bean;
        try {
            for (int s = 0; s < segments.length && reached != null; s++) {
                String name = nameIn(segments[s]);
                int index = subscriptIn(segments[s]);
                if (reached instanceof Map) {
                    // A Map is read by the names of its entries.
                    if (index != NONE) {
                        throw new Refused(null, Reason.NO_SUCH_PROPERTY);
                    }
                    reached = ((Map) reached).get(name);
                    continue;
                }
                PropertyDescriptor property = propertyOf(reached, name);
                if (property == null) {
                    throw new Refused(null, Reason.NO_SUCH_PROPERTY);
                }
                if (index == NONE) {
                    reached = membersOf(reached, property);
                } else {
                    reached = readMember(reached, property, index);
                }
            }
        } catch (Refused refused) {
            throw new IllegalArgumentException(
                    "\"" + path + "\" cannot be read from a "
                    + bean.getClass().getName());
        }
        return reached;
    }

    /**
     * A value as the text its converter makes of it; null for null.
     */
    public String toText(Object value) {
        return value == null ? null : converters.toText(value);
    }

    /**
     * The value a path leads to, as the text its converter makes of
     * it; null if the value is absent.
     *
     * @exception IllegalArgumentException if the path cannot be followed
     */
    public String readText(Object bean, String path) {
        Object value = read(bean, path);
        return value == null ? null : converters.toText(value);
    }

    private static final int NONE = -1;

    /** The property name in a segment: "author" in "author[1]". */
    private String nameIn(String segment) {
        int bracket = segment.indexOf('[');
        if (bracket < 0) {
            return segment;
        }
        return segment.substring(0, bracket);
    }

    /**
     * The subscript in a segment: 1 in "author[1]", NONE in "author".
     * A segment may have one subscript, of decimal digits, at its end.
     */
    private int subscriptIn(String segment) throws Refused {
        int open = segment.indexOf('[');
        if (open < 0) {
            return NONE;
        }
        int close = segment.length() - 1;
        if (segment.charAt(close) != ']' || close == open + 1) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        for (int i = open + 1; i < close; i++) {
            if (!Character.isDigit(segment.charAt(i))) {
                throw new Refused(null, Reason.NO_SUCH_PROPERTY);
            }
        }
        int subscript;
        try {
            subscript = Integer.parseInt(segment.substring(open + 1, close));
        } catch (NumberFormatException tooLarge) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        if (subscript > highestSubscript) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        return subscript;
    }

    /** Why, and for what type, one text could not be bound. */
    private static class Refused extends Exception {
        Class type;
        Reason reason;

        Refused(Class type, Reason reason) {
            this.type = type;
            this.reason = reason;
        }
    }

    /** The bean that is the value of a property of another. */
    private Object nestedBean(Object bean, PropertyDescriptor property)
            throws Refused {
        if (property == null || property.getReadMethod() == null) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        Object nested = call(property.getReadMethod(), bean, new Object[0]);
        if (nested == null) {
            nested = create(property.getPropertyType());
            write(property.getWriteMethod(), bean, new Object[] { nested },
                  property.getPropertyType());
        }
        return nested;
    }

    /**
     * The bean that is a member of a property, created if it is absent.
     */
    private Object memberBean(Object bean, PropertyDescriptor property,
                              int index) throws Refused {
        Object member = readMember(bean, property, index);
        if (member == null) {
            Class type = memberType(bean, property, index);
            member = create(type);
            writeMember(bean, property, index, member, type);
        }
        return member;
    }

    /**
     * A member of a property, or null if it is absent.  The property may
     * have indexed methods, or its value may be an array or a List.
     */
    private Object readMember(Object bean, PropertyDescriptor property,
                              int index) throws Refused {
        Method indexedRead = indexedReadOf(property);
        if (indexedRead != null) {
            try {
                return call(indexedRead, bean,
                            new Object[] { new Integer(index) });
            } catch (IndexOutOfBoundsException noSuchMember) {
                return null;
            }
        }
        Object members = membersOf(bean, property);
        if (members instanceof List) {
            List list = (List) members;
            return index < list.size() ? list.get(index) : null;
        }
        if (members != null && members.getClass().isArray()) {
            return index < Array.getLength(members)
                    ? Array.get(members, index) : null;
        }
        if (members == null && property.getPropertyType().isArray()) {
            return null;
        }
        throw new Refused(null, Reason.NO_SUCH_PROPERTY);
    }

    /**
     * The type of a member of a property.  Indexed methods and arrays
     * declare it.  A List does not, and there the type is that of the
     * member already in place; with no member in place it is unknown,
     * which is a refusal.
     */
    private Class memberType(Object bean, PropertyDescriptor property,
                             int index) throws Refused {
        if (property instanceof IndexedPropertyDescriptor) {
            return ((IndexedPropertyDescriptor) property)
                    .getIndexedPropertyType();
        }
        if (property.getPropertyType().isArray()) {
            return property.getPropertyType().getComponentType();
        }
        Object member = readMember(bean, property, index);
        if (member == null) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        return member.getClass();
    }

    /**
     * Puts a member into a property: by its indexed write method if
     * that will take it; else, as the JavaBeans specification has it,
     * by giving the array write method an array with the member in it,
     * longer than the old one if need be; else into the List that is
     * the property's value, where a member is already in that place.
     */
    private void writeMember(Object bean, PropertyDescriptor property,
                             int index, Object member, Class type)
            throws Refused {
        Method indexedWrite = indexedWriteOf(property);
        if (indexedWrite != null) {
            try {
                write(indexedWrite, bean,
                      new Object[] { new Integer(index), member }, type);
                return;
            } catch (IndexOutOfBoundsException noRoom) {
                // The array methods, if there are any, can make room.
            }
        }
        Class propertyType = property.getPropertyType();
        if (propertyType != null && propertyType.isArray()
                && property.getReadMethod() != null
                && property.getWriteMethod() != null) {
            Object old = call(property.getReadMethod(), bean, new Object[0]);
            int length = old == null ? 0 : Array.getLength(old);
            Object members = old;
            if (index >= length) {
                members = Array.newInstance(propertyType.getComponentType(),
                                            index + 1);
                if (old != null) {
                    System.arraycopy(old, 0, members, 0, length);
                }
            }
            Array.set(members, index, member);
            write(property.getWriteMethod(), bean, new Object[] { members },
                  type);
            return;
        }
        Object members = indexedWrite == null ? membersOf(bean, property) : null;
        if (members instanceof List && index < ((List) members).size()) {
            ((List) members).set(index, member);
            return;
        }
        throw new Refused(type, Reason.NO_SUCH_PROPERTY);
    }

    /** The value of a property that is to be subscripted. */
    private Object membersOf(Object bean, PropertyDescriptor property)
            throws Refused {
        if (property.getReadMethod() == null) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        return call(property.getReadMethod(), bean, new Object[0]);
    }

    private Method indexedReadOf(PropertyDescriptor property) {
        if (property instanceof IndexedPropertyDescriptor) {
            return ((IndexedPropertyDescriptor) property).getIndexedReadMethod();
        }
        return null;
    }

    private Method indexedWriteOf(PropertyDescriptor property) {
        if (property instanceof IndexedPropertyDescriptor) {
            return ((IndexedPropertyDescriptor) property)
                    .getIndexedWriteMethod();
        }
        return null;
    }

    /** A new object, made by the constructor without arguments. */
    private Object create(Class type) {
        try {
            return type.newInstance();
        } catch (Exception e) {
            throw new IllegalArgumentException(e.toString());
        }
    }

    /** Sets a property of a bean from text. */
    private void set(Object bean, PropertyDescriptor property, String text)
            throws Refused {
        if (property == null || property.getWriteMethod() == null) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
        Class type = property.getPropertyType();
        write(property.getWriteMethod(), bean,
              new Object[] { valueOf(text, type) }, type);
    }

    /** The text as a value of a type. */
    private Object valueOf(String text, Class type) throws Refused {
        if (!converters.hasConverterFor(type)) {
            throw new Refused(type, Reason.NO_CONVERTER);
        }
        try {
            return converters.fromText(text, type);
        } catch (ConversionException notAValue) {
            throw new Refused(type, Reason.NOT_A_VALUE);
        }
    }

    /** Calls a write method; a veto is a refusal. */
    private void write(Method method, Object bean, Object[] arguments,
                       Class type) throws Refused {
        try {
            method.invoke(bean, arguments);
        } catch (InvocationTargetException thrown) {
            if (thrown.getTargetException() instanceof PropertyVetoException) {
                throw new Refused(type, Reason.VETOED);
            }
            throw failureOf(thrown.getTargetException());
        } catch (IllegalAccessException e) {
            throw new IllegalArgumentException(e.toString());
        }
    }

    /** Calls a read method. */
    private Object call(Method method, Object bean, Object[] arguments) {
        try {
            return method.invoke(bean, arguments);
        } catch (InvocationTargetException thrown) {
            throw failureOf(thrown.getTargetException());
        } catch (IllegalAccessException e) {
            throw new IllegalArgumentException(e.toString());
        }
    }

    /**
     * What to throw when a write method has failed: the failure itself
     * where the language lets it through, since it is the bean's own and
     * its trace shows where; otherwise an account of it.
     */
    private RuntimeException failureOf(Throwable failure) {
        if (failure instanceof RuntimeException) {
            return (RuntimeException) failure;
        }
        if (failure instanceof Error) {
            throw (Error) failure;
        }
        return new IllegalArgumentException(failure.toString());
    }

    /** The property of that name, or null if the bean has none. */
    private PropertyDescriptor propertyOf(Object bean, String name) {
        return properties.propertyOf(bean.getClass(), name);
    }
}
