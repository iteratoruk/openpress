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

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

/**
 * Days of the calendar, written year-month-day as in 2000-01-31, as
 * java.util.Date.  The Date for a day is midnight at Greenwich at the
 * start of it, whatever the time zone of the machine, so that the same
 * text is the same Date everywhere.
 *
 * <p>The format object is not safe for two threads at once, hence the
 * synchronized methods.
 */
public class DateConverter implements Converter {

    private SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");

    public DateConverter() {
        format.setTimeZone(TimeZone.getTimeZone("GMT"));
        format.setLenient(false);
    }

    public synchronized Object fromText(String text)
            throws ConversionException {
        Date day;
        try {
            day = format.parse(text);
        } catch (ParseException notADate) {
            throw new ConversionException(text, Date.class);
        }
        // The parser is forgiving: it takes 2000-1-5, and stops reading
        // where the date ends.  Only text that is exactly what we would
        // have written ourselves is a date.
        if (!format.format(day).equals(text)) {
            throw new ConversionException(text, Date.class);
        }
        return day;
    }

    public synchronized String toText(Object value) {
        return format.format((Date) value);
    }
}
