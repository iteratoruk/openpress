/*
 * iterator-web: answering requests from the web.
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
package com.iterator.web;

import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;

import javax.servlet.RequestDispatcher;
import javax.servlet.Servlet;
import javax.servlet.ServletContext;

/**
 * An engine that listens to what a servlet logs and does nothing
 * else.
 */
class FakeContext implements ServletContext {

    public void log(String message) { }
    public void log(Exception thrown, String message) { }
    public void log(String message, Throwable thrown) { }

    public ServletContext getContext(String path) { return null; }
    public int getMajorVersion() { return 2; }
    public int getMinorVersion() { return 2; }
    public String getMimeType(String file) { return null; }
    public URL getResource(String path) { return null; }
    public InputStream getResourceAsStream(String path) { return null; }
    public RequestDispatcher getRequestDispatcher(String path) { return null; }
    public RequestDispatcher getNamedDispatcher(String name) { return null; }
    public Servlet getServlet(String name) { return null; }
    public Enumeration getServlets() { return null; }
    public Enumeration getServletNames() { return null; }
    public String getRealPath(String path) { return null; }
    public String getServerInfo() { return "fake"; }
    public String getInitParameter(String name) { return null; }
    public Enumeration getInitParameterNames() { return null; }
    public Object getAttribute(String name) { return null; }
    public Enumeration getAttributeNames() { return null; }
    public void setAttribute(String name, Object value) { }
    public void removeAttribute(String name) { }
}
