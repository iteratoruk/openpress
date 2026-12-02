/*
 * iterator-sql: statements of SQL, written by hand, bound to objects.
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
package com.iterator.sql;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.TimeZone;

import com.iterator.commons.convert.ConversionException;
import com.iterator.commons.convert.Converter;

/**
 * Instants as PostgreSQL writes a datetime under the date style ISO:
 * "2000-01-31 12:34:56+00", "2000-07-01 13:34:56.50+01".  The value
 * is a java.sql.Timestamp.  It is written at Greenwich.
 */
public class PostgresTimestampConverter implements Converter {

    private static final TimeZone GREENWICH = TimeZone.getTimeZone("GMT");

    /** As far as the seconds; the rest is added by hand. */
    private SimpleDateFormat seconds;

    public PostgresTimestampConverter() {
        seconds = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        seconds.setTimeZone(GREENWICH);
    }

    public Object fromText(String text) throws ConversionException {
        try {
            return read(text);
        } catch (IllegalArgumentException notOne) {
            // Not digits where digits belong (NumberFormatException is
            // one of these), or a date or time that does not exist.
            throw new ConversionException(text, Timestamp.class);
        } catch (StringIndexOutOfBoundsException tooShort) {
            throw new ConversionException(text, Timestamp.class);
        }
    }

    private Timestamp read(String text) {
        // 0123456789012345678
        // 2000-01-31 12:34:56
        expect(text, 4, '-');
        expect(text, 7, '-');
        expect(text, 10, ' ');
        expect(text, 13, ':');
        expect(text, 16, ':');
        Calendar calendar = new GregorianCalendar(GREENWICH);
        calendar.setLenient(false);
        calendar.clear();
        calendar.set(digits(text, 0, 4), digits(text, 5, 7) - 1,
                     digits(text, 8, 10), digits(text, 11, 13),
                     digits(text, 14, 16), digits(text, 17, 19));
        long millis = calendar.getTime().getTime();

        int at = 19;
        int nanos = 0;
        if (text.charAt(at) == '.') {
            int end = at + 1;
            while (end < text.length() && Character.isDigit(text.charAt(end))) {
                end++;
            }
            nanos = nanosIn(text.substring(at + 1, end));
            at = end;
        }

        char sign = text.charAt(at);
        if (sign != '+' && sign != '-') {
            throw new IllegalArgumentException();
        }
        int ahead = digits(text, at + 1, at + 3) * 60;
        at = at + 3;
        if (at < text.length()) {
            expect(text, at, ':');
            int minutes = digits(text, at + 1, at + 3);
            if (minutes > 59) {
                throw new IllegalArgumentException();
            }
            ahead = ahead + minutes;
            at = at + 3;
        }
        if (at != text.length() || ahead >= 24 * 60) {
            throw new IllegalArgumentException();
        }
        // A clock that is ahead of Greenwich shows a later time for the
        // same instant.
        millis = millis - (sign == '+' ? 1 : -1) * ahead * 60000L;

        Timestamp instant = new Timestamp(millis);
        instant.setNanos(nanos);
        return instant;
    }

    private static void expect(String text, int at, char c) {
        if (text.charAt(at) != c) {
            throw new IllegalArgumentException();
        }
    }

    /** The number written in digits, and only digits, from..to. */
    private static int digits(String text, int from, int to) {
        String written = text.substring(from, to);
        for (int i = 0; i < written.length(); i++) {
            if (!Character.isDigit(written.charAt(i))) {
                throw new IllegalArgumentException();
            }
        }
        return Integer.parseInt(written);
    }

    /** The fraction of a second after the point, in thousand-millionths. */
    private static int nanosIn(String fraction) {
        if (fraction.length() == 0) {
            throw new IllegalArgumentException();
        }
        StringBuffer nine = new StringBuffer(fraction);
        while (nine.length() < 9) {
            nine.append('0');
        }
        return Integer.parseInt(nine.toString().substring(0, 9));
    }

    public synchronized String toText(Object value) {
        Timestamp instant = (Timestamp) value;
        // Whether getTime() counts the fraction of a second depends on
        // the JDK; take the whole seconds from it and the rest from
        // getNanos(), which is right either way.
        long whole = instant.getTime() / 1000 * 1000;
        String thousandths = String.valueOf(1000 + instant.getNanos() / 1000000);
        return seconds.format(new Date(whole)) + "."
                + thousandths.substring(1) + "+00";
    }
}
