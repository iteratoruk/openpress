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

/**
 * Decimal numbers, written with digits and a full stop, as
 * java.math.BigDecimal.  The digits after the point are kept exactly
 * as written: 10.50 does not become 10.5.
 */
public class BigDecimalConverter implements Converter {

    public Object fromText(String text) throws ConversionException {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException notANumber) {
            throw new ConversionException(text, BigDecimal.class);
        }
    }

    public String toText(Object value) {
        return value.toString();
    }
}
