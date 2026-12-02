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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * One template, taken apart: the pieces of text, the places for
 * values and the directives, as a tree.
 */
class Template {

    private String name;
    private boolean html;
    private List pieces;

    /**
     * Takes a template apart.
     *
     * @exception TemplateException if its form is mistaken
     */
    Template(String name, String text) {
        this.name = name;
        this.html = name.endsWith(".html");
        this.pieces = new Parsing(text).pieces;
    }

    /**
     * Renders the template onto the end of a text.
     *
     * @param including the names of the templates being rendered
     *        that led here by #include, outermost first
     */
    void render(Scope scope, StringBuffer out, Templates all,
                List including) {
        List chain = new ArrayList(including);
        chain.add(name);
        render(pieces, scope, out, all, chain);
    }

    private void render(List pieces, Scope scope, StringBuffer out,
                        Templates all, List chain) {
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = (Piece) pieces.get(i);
            try {
                piece.render(scope, out, all, chain);
            } catch (IllegalArgumentException e) {
                throw mistake(piece.line, e.getMessage());
            }
        }
    }

    private TemplateException mistake(int line, String what) {
        return new TemplateException("template " + name + ", line " + line
                                     + ": " + what);
    }

    // The pieces

    private abstract class Piece {
        int line;

        /**
         * @exception IllegalArgumentException if it cannot be done
         *            with these values; the message says why
         */
        abstract void render(Scope scope, StringBuffer out, Templates all,
                             List chain);
    }

    private class Text extends Piece {
        String text;

        void render(Scope scope, StringBuffer out, Templates all,
                    List chain) {
            out.append(text);
        }
    }

    private class Value extends Piece {
        String path;
        boolean asItIs;

        void render(Scope scope, StringBuffer out, Templates all,
                    List chain) {
            String text = scope.text(scope.value(path));
            if (html && !asItIs) {
                escape(text, out);
            } else {
                out.append(text);
            }
        }
    }

    private class Choice extends Piece {
        /** Conditions, and for each the pieces to render if it holds. */
        List conditions = new ArrayList();
        List branches = new ArrayList();
        /** The pieces after #else; null if there is none. */
        List otherwise;

        void render(Scope scope, StringBuffer out, Templates all,
                    List chain) {
            for (int i = 0; i < conditions.size(); i++) {
                if (((Condition) conditions.get(i)).holds(scope)) {
                    Template.this.render((List) branches.get(i), scope, out,
                                         all, chain);
                    return;
                }
            }
            if (otherwise != null) {
                Template.this.render(otherwise, scope, out, all, chain);
            }
        }
    }

    private class Repetition extends Piece {
        String member;
        String path;
        List body = new ArrayList();

        void render(Scope scope, StringBuffer out, Templates all,
                    List chain) {
            Object list = scope.value(path);
            if (list == null) {
                return;
            }
            Iterator members;
            if (list instanceof Collection) {
                members = ((Collection) list).iterator();
            } else if (list.getClass().isArray()) {
                List copied = new ArrayList();
                for (int i = 0; i < Array.getLength(list); i++) {
                    copied.add(Array.get(list, i));
                }
                members = copied.iterator();
            } else {
                throw new IllegalArgumentException(path
                        + " is not a list or an array");
            }
            while (members.hasNext()) {
                Map one = new HashMap();
                one.put(member, members.next());
                Template.this.render(body, new Scope(one, scope,
                        scope.getBinder()), out, all, chain);
            }
        }
    }

    private class Inclusion extends Piece {
        String included;

        void render(Scope scope, StringBuffer out, Templates all,
                    List chain) {
            int before = chain.indexOf(included);
            if (before >= 0) {
                StringBuffer way = new StringBuffer();
                for (int i = before + 1; i < chain.size(); i++) {
                    way.append(way.length() == 0 ? ", by way of " : " and ")
                       .append(chain.get(i));
                }
                throw new IllegalArgumentException(included
                        + " includes itself" + way);
            }
            Template template;
            try {
                template = all.template(included);
            } catch (TemplateException e) {
                if (e.getMessage().startsWith("template ")) {
                    // A mistake in the included template itself.
                    throw e;
                }
                throw new IllegalArgumentException(e.getMessage());
            }
            template.render(scope, out, all, chain);
        }
    }

    private static void escape(String text, StringBuffer out) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
            case '&': out.append("&amp;"); break;
            case '<': out.append("&lt;"); break;
            case '>': out.append("&gt;"); break;
            case '"': out.append("&quot;"); break;
            case '\'': out.append("&#39;"); break;
            default:
                if (c > '~') {
                    out.append("&#").append((int) c).append(';');
                } else {
                    out.append(c);
                }
            }
        }
    }

    // Taking a template apart

    private class Parsing {

        List pieces = new ArrayList();

        /** The directives not yet ended, innermost last. */
        private List open = new ArrayList();
        /** For each of them, where pieces were going before it. */
        private List outer = new ArrayList();
        private List current = pieces;
        private int line = 0;

        Parsing(String text) {
            int from = 0;
            while (from < text.length()) {
                int end = text.indexOf('\n', from);
                end = end < 0 ? text.length() : end + 1;
                line++;
                line(text.substring(from, end));
                from = end;
            }
            if (!open.isEmpty()) {
                Piece unended = (Piece) open.get(open.size() - 1);
                throw mistake(unended.line, (unended instanceof Choice
                        ? "#if" : "#each") + " is not ended");
            }
        }

        private void line(String whole) {
            String trimmed = whole.trim();
            if (trimmed.startsWith("##")) {
                int hash = whole.indexOf('#');
                text(whole.substring(0, hash) + whole.substring(hash + 1));
                return;
            }
            if (trimmed.startsWith("#")) {
                int end = 1;
                while (end < trimmed.length()
                        && Character.isLetter(trimmed.charAt(end))) {
                    end++;
                }
                String word = trimmed.substring(1, end);
                String rest = trimmed.substring(end).trim();
                boolean alone = end == trimmed.length()
                        || trimmed.charAt(end) == ' '
                        || trimmed.charAt(end) == '\t';
                if (alone && directive(word, rest)) {
                    return;
                }
            }
            text(whole);
        }

        /** Takes a directive; false if the word is not one. */
        private boolean directive(String word, String rest) {
            if (word.equals("if")) {
                Choice choice = new Choice();
                choice.conditions.add(condition("#if", rest));
                choice.branches.add(new ArrayList());
                begin(choice, (List) choice.branches.get(0));
            } else if (word.equals("elseif") || word.equals("else")) {
                Choice choice = innermostChoice("#" + word);
                if (choice.otherwise != null) {
                    throw mistake(line, word.equals("else")
                            ? "a second #else" : "#elseif after #else");
                }
                if (word.equals("else")) {
                    choice.otherwise = new ArrayList();
                    current = choice.otherwise;
                } else {
                    choice.conditions.add(condition("#elseif", rest));
                    current = new ArrayList();
                    choice.branches.add(current);
                }
            } else if (word.equals("end")) {
                if (open.isEmpty()) {
                    throw mistake(line, "#end has nothing to end");
                }
                open.remove(open.size() - 1);
                current = (List) outer.remove(outer.size() - 1);
            } else if (word.equals("each")) {
                int in = rest.indexOf(" in ");
                Repetition repetition = new Repetition();
                if (in > 0) {
                    repetition.member = rest.substring(0, in).trim();
                    repetition.path = rest.substring(in + 4).trim();
                }
                if (in <= 0 || repetition.path.length() == 0
                        || repetition.member.indexOf(' ') >= 0
                        || repetition.path.indexOf(' ') >= 0) {
                    throw mistake(line, "#each is written \"#each NAME in"
                                  + " PATH\"");
                }
                begin(repetition, repetition.body);
            } else if (word.equals("include")) {
                if (rest.length() == 0) {
                    throw mistake(line, "#include wants the name of a"
                                  + " template");
                }
                Inclusion inclusion = new Inclusion();
                inclusion.included = rest;
                add(inclusion);
            } else {
                return false;
            }
            return true;
        }

        private Condition condition(String directive, String text) {
            if (text.length() == 0) {
                throw mistake(line, directive + " wants a condition");
            }
            try {
                return Condition.parse(text);
            } catch (IllegalArgumentException e) {
                throw mistake(line, "\"" + text + "\": " + e.getMessage());
            }
        }

        private Choice innermostChoice(String directive) {
            if (open.isEmpty()
                    || !(open.get(open.size() - 1) instanceof Choice)) {
                throw mistake(line, directive + " belongs to no #if");
            }
            return (Choice) open.get(open.size() - 1);
        }

        private void add(Piece piece) {
            piece.line = line;
            current.add(piece);
        }

        /** Adds a directive that has lines of its own, and enters it. */
        private void begin(Piece piece, List body) {
            add(piece);
            open.add(piece);
            outer.add(current);
            current = body;
        }

        /** Takes a line that is text, with its places for values. */
        private void text(String whole) {
            StringBuffer plain = new StringBuffer();
            int at = 0;
            while (at < whole.length()) {
                boolean asItIs = whole.startsWith("$!{", at);
                if (whole.startsWith("$${", at)) {
                    plain.append("${");
                    at += 3;
                } else if (asItIs || whole.startsWith("${", at)) {
                    int from = at + (asItIs ? 3 : 2);
                    int end = whole.indexOf('}', from);
                    if (end < 0) {
                        throw mistake(line, (asItIs ? "$!{" : "${")
                                      + " is not closed");
                    }
                    Value value = new Value();
                    value.path = whole.substring(from, end).trim();
                    value.asItIs = asItIs;
                    if (value.path.length() == 0) {
                        throw mistake(line, "${} names nothing");
                    }
                    plain(plain);
                    add(value);
                    at = end + 1;
                } else {
                    plain.append(whole.charAt(at));
                    at++;
                }
            }
            plain(plain);
        }

        private void plain(StringBuffer plain) {
            if (plain.length() > 0) {
                Text text = new Text();
                text.text = plain.toString();
                add(text);
                plain.setLength(0);
            }
        }
    }
}
