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

import java.util.List;

/**
 * One transaction in progress.  The statements of a piece of work
 * are run through it; code that is to take part in the same
 * transaction is handed it.  It belongs to the thread doing the work
 * and is finished when the work is.
 *
 * <p>The methods are those of Mapper, without the connection.  What
 * JDBC throws comes out as a DatabaseException.
 */
public interface DatabaseSession {

    int update(String name, Object bean);

    List query(String name, Object bean, Class rowClass);

    Object queryOne(String name, Object bean, Class rowClass);
}
