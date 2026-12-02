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

import java.util.HashMap;
import java.util.Map;

/**
 * Turns text into values of a wanted type, and values back into text,
 * by handing each to the converter registered for its type.
 */
public class ConverterRegistry {

    private Map converters = new HashMap();

    public ConverterRegistry() {
        register(Integer.class, new IntegerConverter());
    }

    public void register(Class type, Converter converter) {
        converters.put(type, converter);
    }

    public Object fromText(String text, Class type) throws ConversionException {
        return converterFor(type).fromText(text);
    }

    public String toText(Object value) {
        return converterFor(value.getClass()).toText(value);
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
