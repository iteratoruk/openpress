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
package com.iterator.commons.literal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * A structured value as a line of text, in the object literal
 * notation of JavaScript:
 *
 * <pre>
 * { work: "PREFIX/0042", revision: 3, formats: ["pdf", "ps"] }
 * </pre>
 *
 * In Java an object is a Map, an array a List, a string a String, a
 * number a Long or a BigDecimal, true and false a Boolean.  The note
 * doc/literal.txt has the whole of it.
 */
public class ObjectLiteral {

    private ObjectLiteral() {
    }

    // Reading

    /**
     * Reads one object.
     *
     * @exception IllegalArgumentException if the text is not an
     *            object in the notation; the message begins with
     *            the place, "character 14: "
     */
    public static Map read(String text) {
        return new Reading(text).whole();
    }

    /** One text being read, and how far the reading has got. */
    private static class Reading {

        private String text;
        private int at = 0;

        Reading(String text) {
            this.text = text;
        }

        Map whole() {
            skipBlank();
            if (!next('{')) {
                throw mistake(at, "an object was expected, beginning {");
            }
            Map object = object();
            skipBlank();
            if (at < text.length()) {
                throw mistake(at, "nothing was expected after the object");
            }
            return object;
        }

        /** The object whose opening brace has just been passed. */
        private Map object() {
            Map object = new HashMap();
            skipBlank();
            if (next('}')) {
                return object;
            }
            while (true) {
                skipBlank();
                int nameAt = at;
                String name = name();
                if (object.containsKey(name)) {
                    throw mistake(nameAt, "the name " + name
                                  + " is given twice");
                }
                skipBlank();
                if (!next(':')) {
                    throw mistake(at, "a colon was expected after the name "
                                  + name);
                }
                object.put(name, value());
                skipBlank();
                if (next('}')) {
                    return object;
                }
                if (!next(',')) {
                    throw mistake(at, "a comma or } was expected");
                }
            }
        }

        /** The array whose opening bracket has just been passed. */
        private List array() {
            List array = new ArrayList();
            skipBlank();
            if (next(']')) {
                return array;
            }
            while (true) {
                array.add(value());
                skipBlank();
                if (next(']')) {
                    return array;
                }
                if (!next(',')) {
                    throw mistake(at, "a comma or ] was expected");
                }
            }
        }

        private String name() {
            if (at < text.length()) {
                char c = text.charAt(at);
                if (c == '"' || c == '\'') {
                    return string();
                }
                if (beginsName(c)) {
                    int from = at;
                    while (at < text.length()
                            && continuesName(text.charAt(at))) {
                        at++;
                    }
                    return text.substring(from, at);
                }
            }
            throw mistake(at, "a name was expected");
        }

        private Object value() {
            skipBlank();
            if (at < text.length()) {
                char c = text.charAt(at);
                if (c == '{') {
                    at++;
                    return object();
                }
                if (c == '[') {
                    at++;
                    return array();
                }
                if (c == '"' || c == '\'') {
                    return string();
                }
                if (c == '-' || isDigit(c)) {
                    return number();
                }
                if (word("true")) {
                    return Boolean.TRUE;
                }
                if (word("false")) {
                    return Boolean.FALSE;
                }
                if (word("null")) {
                    return null;
                }
            }
            throw mistake(at, "a value was expected");
        }

        /** Passes a word if it is next, and is the whole of a word. */
        private boolean word(String word) {
            int end = at + word.length();
            if (!text.startsWith(word, at)
                    || (end < text.length()
                        && continuesName(text.charAt(end)))) {
                return false;
            }
            at = end;
            return true;
        }

        private String string() {
            int from = at;
            char quote = text.charAt(at++);
            StringBuffer string = new StringBuffer();
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == quote) {
                    at++;
                    return string.toString();
                }
                if (c == '\n' || c == '\r') {
                    break;
                }
                if (c == '\\') {
                    string.append(escape());
                } else {
                    string.append(c);
                    at++;
                }
            }
            throw mistake(from, "the string is not ended");
        }

        /** The character an escape stands for; at is on its backslash. */
        private char escape() {
            int from = at;
            char c = at + 1 < text.length() ? text.charAt(at + 1) : ' ';
            at += 2;
            switch (c) {
            case '\\': return '\\';
            case '"': return '"';
            case '\'': return '\'';
            case 'n': return '\n';
            case 'r': return '\r';
            case 't': return '\t';
            case 'b': return '\b';
            case 'f': return '\f';
            case 'u':
                int code = 0;
                for (int i = 0; i < 4; i++) {
                    int digit = at < text.length()
                            ? Character.digit(text.charAt(at), 16) : -1;
                    if (digit < 0) {
                        throw mistake(from,
                                "\\u wants four hexadecimal digits");
                    }
                    code = code * 16 + digit;
                    at++;
                }
                return (char) code;
            default:
                throw mistake(from, "\\" + c + " is not an escape");
            }
        }

        private Object number() {
            int from = at;
            if (next('-') && !digitNext()) {
                throw mistake(at, "a digit was expected after the minus");
            }
            int digitsFrom = at;
            while (digitNext()) {
                at++;
            }
            if (at - digitsFrom > 1 && text.charAt(digitsFrom) == '0') {
                throw mistake(from, "a number of several digits may not"
                              + " begin with 0");
            }
            if (!next('.')) {
                String digits = text.substring(from, at);
                try {
                    return new Long(digits);
                } catch (NumberFormatException tooGreat) {
                    return new BigDecimal(digits);
                }
            }
            if (!digitNext()) {
                throw mistake(at, "a digit was expected after the point");
            }
            while (digitNext()) {
                at++;
            }
            return new BigDecimal(text.substring(from, at));
        }

        private boolean digitNext() {
            return at < text.length() && isDigit(text.charAt(at));
        }

        /** Passes a character if it is next. */
        private boolean next(char c) {
            if (at < text.length() && text.charAt(at) == c) {
                at++;
                return true;
            }
            return false;
        }

        /** Passes blank space and comments. */
        private void skipBlank() {
            while (at < text.length()) {
                if (" \t\r\n".indexOf(text.charAt(at)) >= 0) {
                    at++;
                } else if (text.startsWith("//", at)) {
                    while (at < text.length() && text.charAt(at) != '\n') {
                        at++;
                    }
                } else if (text.startsWith("/*", at)) {
                    int end = text.indexOf("*/", at + 2);
                    if (end < 0) {
                        throw mistake(at, "the comment is not ended");
                    }
                    at = end + 2;
                } else {
                    return;
                }
            }
        }

        private static IllegalArgumentException mistake(int at, String what) {
            return new IllegalArgumentException("character " + (at + 1)
                                                + ": " + what);
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean beginsName(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                || c == '_' || c == '$';
    }

    private static boolean continuesName(char c) {
        return beginsName(c) || isDigit(c);
    }

    /** Whether a name can be written without quotes. */
    private static boolean isBare(String name) {
        if (name.length() == 0 || !beginsName(name.charAt(0))) {
            return false;
        }
        for (int i = 1; i < name.length(); i++) {
            if (!continuesName(name.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    // Writing

    /**
     * Writes an object, on one line and in ASCII.
     *
     * @param object a Map from String to String, Boolean, Integer,
     *        Long, Short, Byte, BigInteger, BigDecimal, null, List
     *        of such or Map of such
     * @exception IllegalArgumentException if there is anything else
     *            in it
     */
    public static String write(Map object) {
        StringBuffer text = new StringBuffer();
        writeObject(object, "", text);
        return text.toString();
    }

    private static void writeObject(Map object, String path,
                                    StringBuffer text) {
        if (object.isEmpty()) {
            text.append("{}");
            return;
        }
        String between = "{ ";
        for (Iterator i = object.entrySet().iterator(); i.hasNext();) {
            Map.Entry member = (Map.Entry) i.next();
            if (!(member.getKey() instanceof String)) {
                throw new IllegalArgumentException(inside(path)
                        + "the name " + member.getKey()
                        + " is not a String");
            }
            String name = (String) member.getKey();
            text.append(between);
            if (isBare(name)) {
                text.append(name);
            } else {
                writeString(name, text);
            }
            text.append(": ");
            writeValue(member.getValue(), within(path, name), text);
            between = ", ";
        }
        text.append(" }");
    }

    private static void writeValue(Object value, String path,
                                   StringBuffer text) {
        if (value == null) {
            text.append("null");
        } else if (value instanceof String) {
            writeString((String) value, text);
        } else if (value instanceof Boolean || value instanceof Integer
                || value instanceof Long || value instanceof Short
                || value instanceof Byte || value instanceof BigInteger
                || value instanceof BigDecimal) {
            text.append(value);
        } else if (value instanceof Map) {
            writeObject((Map) value, path, text);
        } else if (value instanceof List) {
            List array = (List) value;
            text.append('[');
            for (int i = 0; i < array.size(); i++) {
                text.append(i > 0 ? ", " : "");
                writeValue(array.get(i), path + "[" + i + "]", text);
            }
            text.append(']');
        } else {
            throw new IllegalArgumentException(inside(path) + "a "
                    + value.getClass().getName() + " cannot be written");
        }
    }

    private static void writeString(String string, StringBuffer text) {
        text.append('"');
        for (int i = 0; i < string.length(); i++) {
            char c = string.charAt(i);
            switch (c) {
            case '"': text.append("\\\""); break;
            case '\\': text.append("\\\\"); break;
            case '\n': text.append("\\n"); break;
            case '\r': text.append("\\r"); break;
            case '\t': text.append("\\t"); break;
            case '\b': text.append("\\b"); break;
            case '\f': text.append("\\f"); break;
            default:
                if (c >= ' ' && c <= '~') {
                    text.append(c);
                } else {
                    String hex = Integer.toHexString(c);
                    text.append("\\u").append("0000".substring(hex.length()))
                        .append(hex);
                }
            }
        }
        text.append('"');
    }

    // Names and texts

    /**
     * What an object holds, as iterator-bind wants it: a flat Map
     * from the path of each value (author.surname, formats[1]) to
     * its text.  A null has its path and no text.
     *
     * @exception IllegalArgumentException if a name in it cannot be
     *            part of a path
     */
    public static Map texts(Map object) {
        Map texts = new HashMap();
        addTexts(object, "", texts);
        return texts;
    }

    private static void addTexts(Object value, String path, Map texts) {
        if (value instanceof Map) {
            Map object = (Map) value;
            for (Iterator i = object.entrySet().iterator(); i.hasNext();) {
                Map.Entry member = (Map.Entry) i.next();
                String name = String.valueOf(member.getKey());
                if (!isBare(name)) {
                    throw new IllegalArgumentException(inside(path)
                            + "the name \"" + name
                            + "\" cannot be part of a path");
                }
                addTexts(member.getValue(), within(path, name), texts);
            }
        } else if (value instanceof List) {
            List array = (List) value;
            for (int i = 0; i < array.size(); i++) {
                addTexts(array.get(i), path + "[" + i + "]", texts);
            }
        } else {
            texts.put(path, value == null ? null : value.toString());
        }
    }

    /** The path of a member of the object at a path. */
    private static String within(String path, String name) {
        return path.length() == 0 ? name : path + "." + name;
    }

    /** How a complaint about something at a path begins. */
    private static String inside(String path) {
        return path.length() == 0 ? "" : path + ": ";
    }
}
