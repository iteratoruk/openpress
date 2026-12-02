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
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.beans.PropertyVetoException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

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
     * @param texts property names, each with the text for that property
     * @return a Refusal for each text that could not be bound; an empty
     *         list if the binding succeeded
     */
    public List bind(Object bean, Map texts) {
        List refusals = new ArrayList();
        for (Iterator i = texts.entrySet().iterator(); i.hasNext();) {
            Map.Entry pair = (Map.Entry) i.next();
            String name = (String) pair.getKey();
            String text = (String) pair.getValue();
            PropertyDescriptor property = propertyOf(bean, name);
            if (property == null) {
                refusals.add(new Refusal(name, text, null,
                                         Reason.NO_SUCH_PROPERTY));
                continue;
            }
            Object value;
            try {
                value = converters.fromText(text, property.getPropertyType());
            } catch (ConversionException refused) {
                refusals.add(new Refusal(name, text,
                                         property.getPropertyType(),
                                         Reason.NOT_A_VALUE));
                continue;
            }
            try {
                property.getWriteMethod().invoke(bean, new Object[] { value });
            } catch (InvocationTargetException thrown) {
                if (thrown.getTargetException() instanceof PropertyVetoException) {
                    refusals.add(new Refusal(name, text,
                                             property.getPropertyType(),
                                             Reason.VETOED));
                    continue;
                }
                throw failureOf(thrown.getTargetException());
            } catch (IllegalAccessException e) {
                throw new IllegalArgumentException(e.toString());
            }
        }
        return refusals;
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

    /**
     * The property of that name, or null if the bean has none that can
     * be written.
     */
    private PropertyDescriptor propertyOf(Object bean, String name) {
        BeanInfo info;
        try {
            info = Introspector.getBeanInfo(bean.getClass());
        } catch (Exception e) {
            throw new IllegalArgumentException(e.toString());
        }
        PropertyDescriptor[] properties = info.getPropertyDescriptors();
        for (int i = 0; i < properties.length; i++) {
            if (properties[i].getName().equals(name)
                    && properties[i].getWriteMethod() != null) {
                return properties[i];
            }
        }
        return null;
    }
}
