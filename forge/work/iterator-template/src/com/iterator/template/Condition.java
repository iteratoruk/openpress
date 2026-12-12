/*
 * iterator-template: pages and letters from templates.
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
package com.iterator.template;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The condition of an #if: a value, two values compared, or
 * conditions joined with and, or and not.
 */
abstract class Condition {

    /** What this comes to, for the values in a scope. */
    abstract Object value(Scope scope);

    boolean holds(Scope scope) {
        Object value = value(scope);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return ((Boolean) value).booleanValue();
        }
        if (value instanceof Number) {
            return number(value).signum() != 0;
        }
        if (value instanceof String) {
            return ((String) value).length() > 0;
        }
        if (value instanceof Collection) {
            return !((Collection) value).isEmpty();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) > 0;
        }
        return true;
    }

    static BigDecimal number(Object value) {
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return new BigDecimal(((Number) value).doubleValue());
        }
    }

    // The kinds of condition

    private static class Constant extends Condition {
        private Object constant;

        Constant(Object constant) {
            this.constant = constant;
        }

        Object value(Scope scope) {
            return constant;
        }
    }

    private static class Path extends Condition {
        private String path;

        Path(String path) {
            this.path = path;
        }

        Object value(Scope scope) {
            return scope.value(path);
        }
    }

    private static class Not extends Condition {
        private Condition negated;

        Not(Condition negated) {
            this.negated = negated;
        }

        Object value(Scope scope) {
            return new Boolean(!negated.holds(scope));
        }
    }

    private static class Both extends Condition {
        private Condition left;
        private Condition right;
        private boolean and;

        Both(Condition left, Condition right, boolean and) {
            this.left = left;
            this.right = right;
            this.and = and;
        }

        Object value(Scope scope) {
            boolean first = left.holds(scope);
            // The right is not looked at if the left has settled it.
            return new Boolean(first == and ? right.holds(scope) : first);
        }
    }

    private static class Comparison extends Condition {
        private Condition left;
        private String operator;
        private Condition right;

        Comparison(Condition left, String operator, Condition right) {
            this.left = left;
            this.operator = operator;
            this.right = right;
        }

        Object value(Scope scope) {
            Object a = left.value(scope);
            Object b = right.value(scope);
            if ("==".equals(operator)) {
                return new Boolean(equal(a, b, scope));
            }
            if ("!=".equals(operator)) {
                return new Boolean(!equal(a, b, scope));
            }
            if (a == null || b == null) {
                return Boolean.FALSE;
            }
            int order = order(a, b);
            if ("<".equals(operator)) {
                return new Boolean(order < 0);
            }
            if (">".equals(operator)) {
                return new Boolean(order > 0);
            }
            if ("<=".equals(operator)) {
                return new Boolean(order <= 0);
            }
            return new Boolean(order >= 0);
        }

        private static boolean equal(Object a, Object b, Scope scope) {
            if (a == null || b == null) {
                return a == b;
            }
            // dw: Condition.number, not number.  javac 1.2 will not
            // let a nested subclass call the outer class's private
            // static by its plain name.  Do not tidy it.
            if (a instanceof Number && b instanceof Number) {
                return Condition.number(a).compareTo(Condition.number(b)) == 0;
            }
            return scope.text(a).equals(scope.text(b));
        }

        private static int order(Object a, Object b) {
            if (a instanceof Number && b instanceof Number) {
                return Condition.number(a).compareTo(Condition.number(b));
            }
            if (a.getClass() == b.getClass() && a instanceof Comparable) {
                return ((Comparable) a).compareTo(b);
            }
            throw new IllegalArgumentException(shown(a) + " and " + shown(b)
                    + " cannot be put in order");
        }

        private static String shown(Object value) {
            return value instanceof String ? "\"" + value + "\""
                                           : value.toString();
        }
    }

    // Reading a condition

    /**
     * The condition a text writes.
     *
     * @exception IllegalArgumentException if it writes none; the
     *            message says what is wrong
     */
    static Condition parse(String text) {
        Reading reading = new Reading(text);
        Condition condition = reading.either();
        if (reading.next < reading.tokens.size()) {
            throw reading.unexpected();
        }
        return condition;
    }

    private static class Reading {

        /** The words and marks of the text, each a String. */
        List tokens = new ArrayList();
        int next = 0;

        Reading(String text) {
            int at = 0;
            while (at < text.length()) {
                char c = text.charAt(at);
                int from = at;
                if (c == ' ' || c == '\t') {
                    at++;
                    continue;
                }
                if (c == '"' || c == '\'') {
                    at = text.indexOf(c, from + 1) + 1;
                    if (at == 0) {
                        throw new IllegalArgumentException(
                                "the string is not ended");
                    }
                } else if (inWord(c) || (c == '-' && at + 1 < text.length()
                        && Character.isDigit(text.charAt(at + 1)))) {
                    at++;
                    while (at < text.length() && inWord(text.charAt(at))) {
                        at++;
                    }
                } else if (text.startsWith("==", at)
                        || text.startsWith("!=", at)
                        || text.startsWith("<=", at)
                        || text.startsWith(">=", at)) {
                    at += 2;
                } else {
                    at++;
                }
                tokens.add(text.substring(from, at));
            }
        }

        private static boolean inWord(char c) {
            return Character.isLetterOrDigit(c) || c == '_' || c == '.'
                    || c == '[' || c == ']';
        }

        private String peek() {
            return next < tokens.size() ? (String) tokens.get(next) : null;
        }

        private boolean take(String token) {
            if (token.equals(peek())) {
                next++;
                return true;
            }
            return false;
        }

        IllegalArgumentException unexpected() {
            return new IllegalArgumentException(peek() + " was not expected");
        }

        Condition either() {
            Condition condition = both();
            while (take("or")) {
                condition = new Both(condition, both(), false);
            }
            return condition;
        }

        private Condition both() {
            Condition condition = negation();
            while (take("and")) {
                condition = new Both(condition, negation(), true);
            }
            return condition;
        }

        private Condition negation() {
            if (take("not")) {
                return new Not(negation());
            }
            Condition left = operand();
            String operator = peek();
            if (operator != null && ("==".equals(operator)
                    || "!=".equals(operator) || "<".equals(operator)
                    || ">".equals(operator) || "<=".equals(operator)
                    || ">=".equals(operator))) {
                next++;
                return new Comparison(left, operator, operand());
            }
            return left;
        }

        private Condition operand() {
            String token = peek();
            if (token == null) {
                throw new IllegalArgumentException(
                        "a value was expected at the end");
            }
            next++;
            char first = token.charAt(0);
            if (first == '(') {
                Condition inside = either();
                if (!take(")")) {
                    if (peek() == null) {
                        throw new IllegalArgumentException(
                                "a ) was expected at the end");
                    }
                    throw unexpected();
                }
                return inside;
            }
            if (first == '"' || first == '\'') {
                return new Constant(token.substring(1, token.length() - 1));
            }
            if (first == '-' || Character.isDigit(first)) {
                try {
                    return new Constant(new BigDecimal(token));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(token
                            + " is not a number");
                }
            }
            if ("true".equals(token)) {
                return new Constant(Boolean.TRUE);
            }
            if ("false".equals(token)) {
                return new Constant(Boolean.FALSE);
            }
            if ("null".equals(token)) {
                return new Constant(null);
            }
            if (Character.isLetter(first) || first == '_') {
                return new Path(token);
            }
            next--;
            throw unexpected();
        }
    }
}
