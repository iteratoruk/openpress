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

import java.io.UnsupportedEncodingException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.iterator.bind.Binder;
import com.iterator.bind.Refusal;

/**
 * Runs the statements of a statement file, taking the values they
 * need from the properties of a bean and making beans of the rows
 * that come back.  Every value goes to the database and comes from it
 * as text, which is UTF-8 there (note SQL-7).
 *
 * <p>A mapper keeps no connection.  It may be shared, and used by
 * many threads at once.
 */
public class Mapper {

    /** Every statement, a StatementText, by its name. */
    private Map statements = new HashMap();
    private Binder binder;

    public Mapper(StatementFile statements, Binder binder) {
        this(new StatementFile[] {statements}, binder);
    }

    /**
     * Makes a mapper for the statements of several files: an
     * application's own, say, and those of the libraries it uses.
     *
     * @exception IllegalArgumentException if two files use one name
     */
    public Mapper(StatementFile[] files, Binder binder) {
        for (int i = 0; i < files.length; i++) {
            String[] names = files[i].getNames();
            for (int j = 0; j < names.length; j++) {
                if (statements.containsKey(names[j])) {
                    throw new IllegalArgumentException("the name " + names[j]
                            + " is used in two statement files");
                }
                statements.put(names[j], files[i].get(names[j]));
            }
        }
        // mm: the driver makes bytes of a String with whatever
        // encoding the JVM woke up in, and has no setting for it.
        // Here that is Latin-1, and everything outside it went in as
        // "?".  So we send the UTF-8 bytes ourselves, one to a
        // character.
        if (!keepsBytes(null)) {
            throw new IllegalStateException("the Java machine's own encoding ("
                    + System.getProperty("file.encoding") + ") does not keep"
                    + " every byte as the character of the same number, which"
                    + " the sending of text to PostgreSQL relies on");
        }
        this.binder = binder;
    }

    /**
     * Runs an insert, update or delete.
     *
     * @param name the statement's name in the statement file
     * @param bean where the values for its parameters are; may be
     *             null if it has none
     * @return the number of rows changed
     */
    public int update(Connection connection, String name, Object bean)
            throws SQLException {
        PreparedStatement statement = prepare(connection, name, bean);
        try {
            return statement.executeUpdate();
        } finally {
            statement.close();
        }
    }

    /**
     * Runs a query.
     *
     * @param name the statement's name in the statement file
     * @param bean where the values for its parameters are; may be
     *             null if it has none
     * @param rowClass the class of bean to make of each row
     * @return the beans, in the order of the rows
     * @exception MappingException if a row cannot be bound to a bean
     */
    public List query(Connection connection, String name, Object bean,
                      Class rowClass) throws SQLException {
        return rows(connection, name, bean, rowClass, Integer.MAX_VALUE);
    }

    /** As query, but reading no more than so many rows. */
    private List rows(Connection connection, String name, Object bean,
                      Class rowClass, int atMost) throws SQLException {
        PreparedStatement statement = prepare(connection, name, bean);
        try {
            ResultSet rows = statement.executeQuery();
            try {
                String[] properties = propertiesOf(rows.getMetaData());
                List beans = new ArrayList();
                while (beans.size() < atMost && rows.next()) {
                    beans.add(beanOf(rows, properties, rowClass, name));
                }
                return beans;
            } finally {
                rows.close();
            }
        } finally {
            statement.close();
        }
    }

    /**
     * Runs a query that is to find one row or none.
     *
     * @return the bean made of the row; null if there was no row
     * @exception MappingException if there was more than one row, or
     *            the row cannot be bound to a bean
     */
    public Object queryOne(Connection connection, String name, Object bean,
                           Class rowClass) throws SQLException {
        // The second row is read only to learn that there is one.
        List beans = rows(connection, name, bean, rowClass, 2);
        if (beans.size() > 1) {
            throw new MappingException("statement " + name
                    + ": more than one row where one was expected");
        }
        return beans.isEmpty() ? null : beans.get(0);
    }

    /**
     * Whether an encoding keeps every byte as the character of the
     * same number, both ways (note SQL-7, 3.6).
     *
     * @param encoding its name, or null for the Java machine's own
     */
    static boolean keepsBytes(String encoding) {
        byte[] bytes = new byte[256];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) i;
        }
        try {
            String text = encoding == null ? new String(bytes)
                                           : new String(bytes, encoding);
            if (text.length() != bytes.length) {
                return false;
            }
            for (int i = 0; i < bytes.length; i++) {
                if (text.charAt(i) != i) {
                    return false;
                }
            }
            byte[] back = encoding == null ? text.getBytes()
                                           : text.getBytes(encoding);
            return Arrays.equals(bytes, back);
        } catch (UnsupportedEncodingException e) {
            return false;
        }
    }

    private static boolean isAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) > 127) {
                return false;
            }
        }
        return true;
    }

    /**
     * A text as it is sent: written in UTF-8, each byte a character
     * (note SQL-7, 3.1).
     */
    static String sent(String text) {
        if (isAscii(text)) {
            return text;
        }
        try {
            return new String(text.getBytes("UTF8"), "ISO8859_1");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e.toString());
        }
    }

    /**
     * A text as it was meant, from one the driver read: its
     * characters taken as bytes and those read as UTF-8 (note SQL-7,
     * 3.2).
     */
    static String read(String text) {
        if (text == null || isAscii(text)) {
            return text;
        }
        try {
            return new String(text.getBytes("ISO8859_1"), "UTF8");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e.toString());
        }
    }

    /** The statement of that name, with its values in place. */
    private PreparedStatement prepare(Connection connection, String name,
                                      Object bean) throws SQLException {
        StatementText text = (StatementText) statements.get(name);
        if (text == null) {
            throw new IllegalArgumentException("no statement named " + name);
        }
        String[] parameters = text.getParameterNames();
        PreparedStatement statement =
                connection.prepareStatement(text.getJdbcText());
        try {
            for (int i = 0; i < parameters.length; i++) {
                String value = binder.readText(bean, parameters[i]);
                if (value == null) {
                    statement.setNull(i + 1, Types.VARCHAR);
                } else {
                    statement.setString(i + 1, sent(value));
                }
            }
        } catch (SQLException e) {
            statement.close();
            throw e;
        } catch (RuntimeException e) {
            statement.close();
            throw e;
        }
        return statement;
    }

    /** For each column of a result, the name of its property. */
    private String[] propertiesOf(ResultSetMetaData columns)
            throws SQLException {
        String[] properties = new String[columns.getColumnCount()];
        for (int i = 0; i < properties.length; i++) {
            properties[i] = propertyFor(columns.getColumnLabel(i + 1));
        }
        return properties;
    }

    /**
     * The property a column is bound to: its name with each underscore
     * dropped and the letter after it made a capital.
     */
    static String propertyFor(String column) {
        StringBuffer property = new StringBuffer(column.length());
        boolean capital = false;
        for (int i = 0; i < column.length(); i++) {
            char c = column.charAt(i);
            if (c == '_') {
                capital = true;
            } else {
                property.append(capital ? Character.toUpperCase(c) : c);
                capital = false;
            }
        }
        return property.toString();
    }

    private Object beanOf(ResultSet row, String[] properties, Class rowClass,
                          String name) throws SQLException {
        Map texts = new HashMap();
        for (int i = 0; i < properties.length; i++) {
            texts.put(properties[i], read(row.getString(i + 1)));
        }
        Object bean;
        try {
            bean = rowClass.newInstance();
        } catch (Exception e) {
            throw new MappingException("statement " + name + ": cannot make a "
                                       + rowClass.getName() + ": " + e);
        }
        List refusals = binder.bind(bean, texts);
        if (!refusals.isEmpty()) {
            Refusal first = (Refusal) refusals.get(0);
            throw new MappingException("statement " + name + ": "
                    + first.getName() + " of " + rowClass.getName()
                    + " would not take \"" + first.getText() + "\": "
                    + first.getReason());
        }
        return bean;
    }
}
