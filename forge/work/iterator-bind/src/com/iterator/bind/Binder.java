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

import java.beans.BeanInfo;
import java.beans.IndexedPropertyDescriptor;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.beans.PropertyVetoException;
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

    public Binder(ConverterRegistry converters) {
        this.converters = converters;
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
        int last = path.length - 1;
        int s = 0;
        while (true) {
            PropertyDescriptor property = propertyOf(reached, path[s]);
            if (property instanceof IndexedPropertyDescriptor) {
                IndexedPropertyDescriptor indexed =
                        (IndexedPropertyDescriptor) property;
                if (s == last) {
                    throw new Refused(null, Reason.NO_SUCH_PROPERTY);
                }
                int index = number(path[s + 1]);
                if (s + 1 == last) {
                    setMember(reached, indexed, index, text);
                    return;
                }
                reached = member(reached, indexed, index);
                s = s + 2;
            } else {
                if (s == last) {
                    set(reached, property, text);
                    return;
                }
                reached = nestedBean(reached, property);
                s = s + 1;
            }
        }
    }

    /** The number a segment is, which selects a member. */
    private int number(String segment) throws Refused {
        for (int i = 0; i < segment.length(); i++) {
            if (!Character.isDigit(segment.charAt(i))) {
                throw new Refused(null, Reason.NO_SUCH_PROPERTY);
            }
        }
        try {
            return Integer.parseInt(segment);
        } catch (NumberFormatException noNumber) {
            throw new Refused(null, Reason.NO_SUCH_PROPERTY);
        }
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

    /** The numbered member of an indexed property of a bean. */
    private Object member(Object bean, IndexedPropertyDescriptor property,
                          int index) throws Refused {
        Object[] number = { new Integer(index) };
        Object member;
        try {
            member = call(property.getIndexedReadMethod(), bean, number);
        } catch (IndexOutOfBoundsException noSuchMember) {
            member = null;
        }
        if (member == null) {
            Class type = property.getIndexedPropertyType();
            member = create(type);
            write(property.getIndexedWriteMethod(), bean,
                  new Object[] { number[0], member }, type);
        }
        return member;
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

    /** Sets a member of an indexed property of a bean from text. */
    private void setMember(Object bean, IndexedPropertyDescriptor property,
                           int index, String text) throws Refused {
        Class type = property.getIndexedPropertyType();
        write(property.getIndexedWriteMethod(), bean,
              new Object[] { new Integer(index), valueOf(text, type) }, type);
    }

    /** The text as a value of a type. */
    private Object valueOf(String text, Class type) throws Refused {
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
        BeanInfo info;
        try {
            info = Introspector.getBeanInfo(bean.getClass());
        } catch (Exception e) {
            throw new IllegalArgumentException(e.toString());
        }
        PropertyDescriptor[] properties = info.getPropertyDescriptors();
        for (int i = 0; i < properties.length; i++) {
            if (properties[i].getName().equals(name)) {
                return properties[i];
            }
        }
        return null;
    }
}
