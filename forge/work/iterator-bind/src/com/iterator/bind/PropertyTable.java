/*
 * iterator-bind: binds text to the properties of beans.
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
package com.iterator.bind;

import java.beans.BeanInfo;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.HashMap;
import java.util.Map;

/**
 * The properties of classes of bean, by name.
 *
 * <p>Introspection is slow, and what it finds cannot change while the
 * program runs, so each class is introspected once and the result kept.
 * A table lasts as long as the Binder that owns it and no longer; it is
 * deliberately not static, so that classes loaded afresh (as a servlet
 * engine does when it reloads an application) are not held on to by a
 * table that outlives them.
 */
class PropertyTable {

    /** For each Class seen, a Map from property name to descriptor. */
    private Map tables = new HashMap();

    /** The property of that name, or null if the class has none. */
    synchronized PropertyDescriptor propertyOf(Class beanClass, String name) {
        Map table = (Map) tables.get(beanClass);
        if (table == null) {
            table = introspect(beanClass);
            tables.put(beanClass, table);
        }
        return (PropertyDescriptor) table.get(name);
    }

    private Map introspect(Class beanClass) {
        Map table = new HashMap();
        if (beanClass == Object.class) {
            // The Introspector will not stop at Object when asked to
            // start there, and an Object has no properties anyway.
            return table;
        }
        BeanInfo info;
        try {
            info = Introspector.getBeanInfo(beanClass, Object.class);
        } catch (Exception e) {
            throw new IllegalArgumentException(e.toString());
        }
        PropertyDescriptor[] properties = info.getPropertyDescriptors();
        for (int i = 0; i < properties.length; i++) {
            table.put(properties[i].getName(), properties[i]);
        }
        return table;
    }
}
