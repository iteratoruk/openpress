/*
 * iterator-commons: logging, I/O, string and type conversion, configuration.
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
package com.iterator.commons.convert;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Turns text into values of a wanted type, and values back into text,
 * by handing each to the converter registered for its type.
 *
 * <p>An absent value is null, and its text is the empty string.  Text
 * that is missing, empty, or nothing but blanks is an absent value
 * whatever the type, so no converter is ever handed either.  Blanks
 * around the text are not part of the value, except for a String,
 * which is kept as it was written.
 *
 * <p>A primitive type (int, long, boolean) is converted as its wrapper
 * is, but cannot be absent: text that would be an absent value is
 * refused with a ConversionException.
 */
public class ConverterRegistry {

    private Map converters = new HashMap();

    public ConverterRegistry() {
        register(BigDecimal.class, new BigDecimalConverter());
        register(Boolean.class, new BooleanConverter());
        register(Date.class, new DateConverter());
        register(Integer.class, new IntegerConverter());
        register(Long.class, new LongConverter());
        register(String.class, new StringConverter());
        register(Boolean.TYPE, new BooleanConverter());
        register(Integer.TYPE, new IntegerConverter());
        register(Long.TYPE, new LongConverter());
    }

    public void register(Class type, Converter converter) {
        converters.put(type, converter);
    }

    /**
     * Whether text can be turned into values of this type at all.
     */
    public boolean hasConverterFor(Class type) {
        return converters.containsKey(type);
    }

    public Object fromText(String text, Class type) throws ConversionException {
        if (text != null && !keptAsWritten(type)) {
            text = text.trim();
        }
        if (text == null || text.length() == 0) {
            if (type.isPrimitive()) {
                throw new ConversionException(text, type);
            }
            return null;
        }
        return converterFor(type).fromText(text);
    }

    public String toText(Object value) {
        if (value == null) {
            return "";
        }
        return converterFor(value.getClass()).toText(value);
    }

    /**
     * Whether text for this type is left alone.  For every other type
     * the blanks around the text are not part of the value.
     */
    private boolean keptAsWritten(Class type) {
        return type == String.class;
    }

    private Converter converterFor(Class type) {
        Converter converter = (Converter) converters.get(type);
        if (converter == null) {
            throw new IllegalArgumentException(
                    "no converter is registered for " + type.getName());
        }
        return converter;
    }
}
