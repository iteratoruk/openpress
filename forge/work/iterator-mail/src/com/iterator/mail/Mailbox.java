/*
 * iterator-mail: a message, and the sending of it by mail.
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
package com.iterator.mail;

/**
 * One correspondent: a mail address and, usually, the name of the
 * person or office.  Note MAIL-1, section 3.
 */
public final class Mailbox {

    private final String name;

    private final String address;

    /** A mailbox known by its address alone. */
    public Mailbox(String address) {
        this(null, address);
    }

    /**
     * @param name     as it is to be read; may be null
     * @param address  as mail is sent to it
     * @throws IllegalArgumentException  if the address could not
     *         be one (3.2)
     */
    public Mailbox(String name, String address) {
        if (!couldBeAnAddress(address)) {
            throw new IllegalArgumentException("not a mail address: " + address);
        }
        String cleaned = name == null ? "" : Written.onOneLine(name).trim();
        this.name = cleaned.length() == 0 ? null : cleaned;
        this.address = address;
    }

    /** The name, or null when there is only an address. */
    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    private static boolean couldBeAnAddress(String address) {
        if (address == null || address.indexOf('@') < 1 || address.endsWith("@")) {
            return false;
        }
        for (int i = 0; i < address.length(); i++) {
            char c = address.charAt(i);
            if (c <= ' ' || c >= 127 || c == '<' || c == '>') {
                return false;
            }
        }
        return true;
    }

    public String toString() {
        return name == null ? address : name + " <" + address + ">";
    }
}
