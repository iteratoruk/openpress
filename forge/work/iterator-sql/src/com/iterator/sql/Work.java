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

/**
 * What a program wants done in one transaction.  Commonly written
 * where it is wanted, as an anonymous class.
 *
 * @see Database#transact
 */
public interface Work {

    /**
     * Does the work, running its statements through the session.
     * To return is to ask for the transaction to be committed; to
     * throw anything is to have it rolled back.
     *
     * @return whatever the caller of transact is to be handed
     */
    Object run(DatabaseSession session);
}
