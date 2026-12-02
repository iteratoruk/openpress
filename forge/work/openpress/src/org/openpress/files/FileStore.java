/*
 * Open Press: scholarly journals published on the web.
 * Copyright (C) 2000 The Open Press Project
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
package org.openpress.files;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The directory tree in which files are kept: manuscripts now, and
 * in time typeset output.  The database holds no file, only what
 * this says of each: where it is, how long, and its digest.
 *
 * <p>A file is never written over.  It is written under another
 * name and given its own when it is complete and on the disk (note
 * WORK-1, section 5).
 */
public class FileStore {

    private static final String PLAIN =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789._-";

    /** What a file is called while it is being written. */
    private static final String PARTIAL = ".partial";

    private File root;

    public FileStore(File root) {
        this.root = root;
    }

    /**
     * Whether a name may be that of a file in the store: parts
     * joined by "/", each of letters, digits, ".", "_" and "-" and
     * not beginning with ".".
     */
    public static boolean isName(String name) {
        int start = 0;
        for (int i = 0; i <= name.length(); i++) {
            if (i == name.length() || name.charAt(i) == '/') {
                if (i == start || name.charAt(start) == '.') {
                    return false;
                }
                start = i + 1;
            } else if (PLAIN.indexOf(name.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }

    /** The file of that path, which need not be there. */
    public File file(String path) {
        if (!isName(path)) {
            throw new FileStoreException("\"" + path + "\" cannot be the"
                    + " name of a file in the file store");
        }
        return new File(root, path);
    }

    /**
     * Stores a copy of a file.
     *
     * @param path where it is to be, below the root
     * @param from the file to copy, which is left as it is
     * @exception FileStoreException if there is a file of that path
     *            already, or the copy could not be made; nothing of
     *            it is then left
     */
    public synchronized StoredFile store(String path, File from) {
        File file = file(path);
        if (file.exists()) {
            throw new FileStoreException(path + " is in the file store"
                                         + " already");
        }
        File directory = new File(file.getParent());
        directory.mkdirs();
        // No name in the store begins with a dot, so this is nobody's.
        File partial = new File(directory, PARTIAL);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            long length = copy(from, partial, digest);
            if (!partial.renameTo(file)) {
                throw new IOException("it could not be given its name");
            }
            return new StoredFile(path, length, hex(digest.digest()));
        } catch (IOException e) {
            partial.delete();
            throw new FileStoreException(path + " could not be stored: "
                                         + e.getMessage());
        } catch (NoSuchAlgorithmException e) {
            throw new FileStoreException("this Java has no SHA-1: " + e);
        }
    }

    private static long copy(File from, File to, MessageDigest digest)
            throws IOException {
        InputStream in = new FileInputStream(from);
        try {
            FileOutputStream out = new FileOutputStream(to);
            try {
                long length = 0;
                byte[] some = new byte[8192];
                for (int n = in.read(some); n >= 0; n = in.read(some)) {
                    out.write(some, 0, n);
                    digest.update(some, 0, n);
                    length += n;
                }
                // On the disk, not merely handed to the system.
                out.getFD().sync();
                return length;
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private static String hex(byte[] bytes) {
        StringBuffer hex = new StringBuffer();
        for (int i = 0; i < bytes.length; i++) {
            hex.append(Character.forDigit((bytes[i] >> 4) & 15, 16));
            hex.append(Character.forDigit(bytes[i] & 15, 16));
        }
        return hex.toString();
    }

    /**
     * Removes a directory and all in it.  This is for what was
     * written for a revision that then failed to be stored, and for
     * nothing else: what a revision owns is never removed.
     */
    public synchronized void discard(String directory) {
        remove(file(directory));
    }

    private static void remove(File file) {
        String[] within = file.list();
        for (int i = 0; within != null && i < within.length; i++) {
            remove(new File(file, within[i]));
        }
        file.delete();
    }
}
