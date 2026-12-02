/*
 * iterator-queue: work to be done later, kept in a table.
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
package com.iterator.queue;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import junit.framework.TestCase;

import com.iterator.bind.Binder;
import com.iterator.bind.Refusal;
import com.iterator.commons.convert.ConverterRegistry;

/**
 * The body of a job.  Section numbers are those of the note
 * doc/queue.txt.
 */
public class JobTest extends TestCase {

    private Binder binder = new Binder(new ConverterRegistry());

    public JobTest(String name) {
        super(name);
    }

    private static Job typeset(String body) {
        Job job = new Job();
        job.setContentType(Job.OBJECT_LITERAL);
        job.setBody(body);
        return job;
    }

    /** 6.1, 6.2 */
    public void testABodyIsWrittenFromAMapAndItsContentTypeSet() {
        Map request = new TreeMap();
        request.put("work", "PREFIX/0042");
        request.put("revision", new Integer(3));
        Job job = new Job();

        job.writeBody(request);

        assertEquals("{ revision: 3, work: \"PREFIX/0042\" }", job.getBody());
        assertEquals("text/x-object-literal", job.getContentType());
    }

    /** 6.3 */
    public void testABodyIsReadIntoABean() {
        Job job = typeset("{ work: \"PREFIX/0042\", revision: 3,"
                          + " formats: [\"pdf\", \"ps\"],"
                          + " editor: { surname: \"Hale\" } }");
        TypesetRequest request = new TypesetRequest();

        List refusals = job.readBody(binder, request);

        assertEquals(0, refusals.size());
        assertEquals("PREFIX/0042", request.getWork());
        assertEquals(3, request.getRevision());
        assertEquals(2, request.getFormats().length);
        assertEquals("ps", request.getFormats()[1]);
        assertEquals("Hale", request.getEditor().getSurname());
    }

    /** 6.3 */
    public void testWhatTheBeanWillNotTakeIsReturnedAsRefusals() {
        Job job = typeset("{ work: \"PREFIX/0042\", revision: \"three\" }");
        TypesetRequest request = new TypesetRequest();

        List refusals = job.readBody(binder, request);

        assertEquals(1, refusals.size());
        assertEquals("revision", ((Refusal) refusals.get(0)).getName());
        assertEquals("PREFIX/0042", request.getWork());
    }

    /** 6.4 */
    public void testABodyOfAnotherContentTypeIsNotRead() {
        Job job = typeset("{ work: \"PREFIX/0042\" }");
        job.setContentType("text/plain");
        job.setSequence(new Integer(7));
        try {
            job.readBody(binder, new TypesetRequest());
            fail("a body that is text/plain was read");
        } catch (IllegalStateException e) {
            assertEquals("job 7: the body is text/plain, not"
                         + " text/x-object-literal", e.getMessage());
        }
    }

    /** 6.4 */
    public void testABodyThatIsNotInTheNotationIsAMistake() {
        Job job = typeset("{ work: }");
        job.setSequence(new Integer(7));
        try {
            job.readBody(binder, new TypesetRequest());
            fail("a body that is not an object was read");
        } catch (IllegalArgumentException e) {
            assertEquals("job 7: body: character 9: a value was expected",
                         e.getMessage());
        }
    }
}
