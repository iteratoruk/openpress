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
package org.openpress.typeset;

import java.sql.SQLException;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.commons.literal.ObjectLiteral;

import org.openpress.files.FileStore;
import org.openpress.work.Manuscript;
import org.openpress.work.Scratch;
import org.openpress.work.Work;
import org.openpress.work.Works;

/**
 * The record of typesettings, and the queue of what is to be typeset,
 * against the scratch database (note doc/typesetting.txt, TYPESET-1).
 */
public class TypesettingsTest extends TestCase {

    private Scratch scratch;
    private Works works;
    private Typesettings typesettings;
    private Work work;

    public TypesettingsTest(String name) {
        super(name);
    }

    protected void setUp() {
        try {
            scratch = new Scratch();
            works = new Works(scratch.database(),
                              new FileStore(scratch.root()), "1999.1");
            typesettings = new Typesettings(scratch.database(), works);
            Manuscript manuscript = new Manuscript();
            manuscript.setTitle("Medieval People");
            manuscript.addAuthor("Eileen Power", null);
            manuscript.addFile("medieval.tex", scratch.written("medieval.tex",
                    "\\documentclass{article}\n"));
            work = works.submit(manuscript);
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    protected void tearDown() {
        try {
            scratch.close();
        } catch (Exception e) {
            throw new RuntimeException(e.toString());
        }
    }

    private Typesetting typesetting(String outcome, String reason,
                                    String proof, Integer pages) {
        Typesetting typesetting = new Typesetting();
        typesetting.setTypesettingNo(typesettings.next());
        typesetting.setWorkNo(work.getWorkNo());
        typesetting.setRevisionNo(1);
        typesetting.setOutcome(outcome);
        typesetting.setReason(reason);
        typesetting.setProof(proof);
        typesetting.setPages(pages);
        return typesetting;
    }

    /** 6.2 */
    public void testATypesettingIsRecorded() throws Exception {
        Typesetting made = typesetting(Typesetting.TYPESET, null,
                                       "medieval.pdf", new Integer(3));
        typesettings.record(made);
        Typesetting found = typesettings.numbered(made.getTypesettingNo());
        assertEquals(made.getTypesettingNo(), found.getTypesettingNo());
        assertEquals(work.getWorkNo(), found.getWorkNo());
        assertEquals(1, found.getRevisionNo());
        assertEquals(Typesetting.TYPESET, found.getOutcome());
        assert(found.getReason() == null);
        assertEquals("medieval.pdf", found.getProof());
        assertEquals(new Integer(3), found.getPages());
        assert(found.getTypesetAt() != null);
        assert(typesettings.numbered(made.getTypesettingNo() + 1) == null);
    }

    /** 6.2, 6.3 */
    public void testTheLatestOfARevisionIsTheOneShown() throws Exception {
        assert(typesettings.latest(work.getWorkNo(), 1) == null);
        typesettings.record(typesetting(Typesetting.FAILED,
                "TeX stopped at an error: ! Undefined control sequence.",
                null, null));
        Typesetting second = typesetting(Typesetting.TYPESET, null,
                                         "medieval.pdf", new Integer(1));
        typesettings.record(second);
        assertEquals(second.getTypesettingNo(),
                     typesettings.latest(work.getWorkNo(), 1)
                             .getTypesettingNo());
        assert(typesettings.latest(work.getWorkNo(), 2) == null);
    }

    /** 6.2: a record is never changed. */
    public void testATypesettingCannotBeChanged() throws Exception {
        typesettings.record(typesetting(Typesetting.TYPESET, null,
                                        "medieval.pdf", new Integer(3)));
        try {
            scratch.run("update op_typesetting set outcome = 'failed'");
            fail("changed");
        } catch (SQLException e) {
        }
        try {
            scratch.run("delete from op_typesetting");
            fail("deleted");
        } catch (SQLException e) {
        }
        assertEquals("typeset", scratch.found("select outcome from op_typesetting"));
    }

    /** 3.2 */
    public void testARevisionIsQueuedFromTheShell() throws Exception {
        scratch.run("delete from job");
        typesettings.queue(work.getHandle(), "1");
        Map job = ObjectLiteral.read(scratch.found(
                "select body from job where queue = 'typeset'"));
        assertEquals(work.getHandle(), job.get("work"));
        assertEquals(new Long(1), job.get("revision"));
    }

    /** 3.2 */
    public void testOnlyARevisionThereIsCanBeQueued() throws Exception {
        scratch.run("delete from job");
        String[][] wrong = { { "1999.1/0002", "1" }, { work.getHandle(), "2" },
                             { work.getHandle(), "one" } };
        for (int i = 0; i < wrong.length; i++) {
            try {
                typesettings.queue(wrong[i][0], wrong[i][1]);
                fail("queued " + wrong[i][0] + " " + wrong[i][1]);
            } catch (IllegalArgumentException e) {
            }
        }
        assertEquals("0", scratch.found("select count(*) from job"));
    }
}
