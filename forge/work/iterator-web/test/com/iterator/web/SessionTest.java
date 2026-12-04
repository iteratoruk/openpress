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

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import com.iterator.commons.log.Destination;
import com.iterator.commons.log.Level;
import com.iterator.commons.log.Log;
import com.iterator.commons.log.MemoryDestination;

/**
 * Note WEB-2, section 4, as far as it can be seen without a
 * database: the session itself, the request that carries it, and
 * what the dispatcher does with it when the action has returned.
 */
public class SessionTest extends TestCase {

    public SessionTest(String name) {
        super(name);
    }

    private MemorySessions sessions = new MemorySessions();

    /** What the action in hand does with the request. */
    private abstract static class Doing implements Action {
        String saw;
        public Response answer(Request request) throws Exception {
            does(request);
            return Response.text("done");
        }
        abstract void does(Request request) throws Exception;
    }

    private Response asked(Doing doing, String cookie) {
        return asked(doing, cookie, sessions);
    }

    private static Response asked(Doing doing, String cookie,
                                  Sessions sessions) {
        Log log = new Log("web", Level.INFO, new Destination[0]);
        Route[] routes = {new Route("GET", "/:part", doing)};
        Dispatcher dispatcher = sessions == null
                ? new Dispatcher(routes, log)
                : new Dispatcher(routes, log, sessions);
        Map cookies = new HashMap();
        if (cookie != null) {
            cookies.put("session", cookie);
        }
        return dispatcher.dispatch(
                new Request("r1", "GET", "/page", null, null, cookies));
    }

    /** 4.5 */
    public void testASessionHoldsTextsByName() {
        Map texts = new HashMap();
        texts.put("notice", "Saved.");
        Session session = new Session("abc", texts, false);
        assertEquals("abc", session.getIdentifier());
        assertEquals("Saved.", session.get("notice"));
        assert(session.get("other") == null);
        assert(!session.isNew());
        assert(!session.isChanged());

        session.put("token", "t1");
        assertEquals("t1", session.get("token"));
        assert(session.isChanged());
    }

    /** 4.5: only if something was changed. */
    public void testPuttingWhatIsThereAlreadyChangesNothing() {
        Map texts = new HashMap();
        texts.put("notice", "Saved.");
        Session session = new Session("abc", texts, false);
        session.put("notice", "Saved.");
        session.remove("nothing");
        assert(!session.isChanged());
        session.remove("notice");
        assert(session.isChanged());
        assert(session.get("notice") == null);
    }

    /** 4.5: to put no text is to take the text out. */
    public void testPuttingNoTextTakesItOut() {
        Map texts = new HashMap();
        texts.put("notice", "Saved.");
        Session session = new Session("abc", texts, false);
        session.put("notice", null);
        assert(session.get("notice") == null);
        assert(!session.texts().containsKey("notice"));
    }

    /** 4.12 */
    public void testARequestMadeByHandHasNoSessionUntilOneIsBegun() {
        Request request = new Request("r1", "GET", "/works", null);
        assert(request.getSession() == null);
        Session begun = request.beginSession();
        assertNotNull("begun", begun);
        assert(begun.isNew());
        assert(request.getSession() == begun);
        assert(request.beginSession() == begun);
    }

    /** 4.12; WEB-1, 5.3: the route's copy of a request shares it. */
    public void testTheSessionIsSharedWithTheRequestItWasMadeFrom() {
        Request request = new Request("r1", "GET", "/works", null);
        Request copy = request.with(new HashMap());
        Session begun = copy.beginSession();
        assert(request.getSession() == begun);
    }

    /** 4.3 */
    public void testTheSessionOfTheCookieIsFound() {
        sessions.keep("abc", "notice", "Saved.");
        Doing doing = new Doing() {
            void does(Request request) {
                saw = request.getSession().get("notice");
            }
        };
        asked(doing, "abc");
        assertEquals("Saved.", doing.saw);
    }

    /** 4.3 */
    public void testACookieOfNoSessionIsNoSession() {
        Doing doing = new Doing() {
            void does(Request request) {
                saw = String.valueOf(request.getSession());
            }
        };
        asked(doing, "gone");
        assertEquals("null", doing.saw);
        asked(doing, null);
        assertEquals("null", doing.saw);
    }

    /** 1; 4.3: nothing is looked for until an action asks. */
    public void testAPageThatWantsNoSessionAsksNothingOfTheStore() {
        sessions.keep("abc", "notice", "Saved.");
        Response response = asked(new Doing() {
            void does(Request request) {
            }
        }, "abc");
        assertEquals(0, sessions.finds);
        assertEquals(0, sessions.stores);
        assert(response.getCookies().isEmpty());
    }

    /** 4.3: and is looked for once. */
    public void testTheSessionIsLookedForOnce() {
        sessions.keep("abc", "notice", "Saved.");
        asked(new Doing() {
            void does(Request request) {
                request.getSession();
                request.getSession();
                request.beginSession();
            }
        }, "abc");
        assertEquals(1, sessions.finds);
    }

    /** 4.4 */
    public void testASessionBegunIsStoredAndItsCookieSent() {
        Response response = asked(new Doing() {
            void does(Request request) {
                request.beginSession().put("notice", "Welcome.");
            }
        }, null);
        assertEquals(1, sessions.stores);
        assertEquals("Welcome.", sessions.text("new1", "notice"));
        assertEquals("new1", response.getCookies().get("session"));
        assertEquals("done", response.getText());
    }

    /** 4.4: beginning where there is one gives the one there is. */
    public void testBeginningWhereThereIsASessionGivesThatOne() {
        sessions.keep("abc", "notice", "Saved.");
        Doing doing = new Doing() {
            void does(Request request) {
                saw = request.beginSession().getIdentifier();
            }
        };
        Response response = asked(doing, "abc");
        assertEquals("abc", doing.saw);
        assertEquals(0, sessions.stores);
        assert(response.getCookies().isEmpty());
    }

    /** 4.5 */
    public void testWhatAnActionChangesIsStoredOnce() {
        sessions.keep("abc", "notice", "Saved.");
        Response response = asked(new Doing() {
            void does(Request request) {
                Session session = request.getSession();
                session.remove("notice");
                session.put("token", "t1");
                session.put("page", "2");
            }
        }, "abc");
        assertEquals(1, sessions.stores);
        assertEquals("t1", sessions.text("abc", "token"));
        assert(sessions.text("abc", "notice") == null);
        assert("the browser has the cookie already",
               response.getCookies().isEmpty());
    }

    /** 4.5 */
    public void testASessionOnlyReadIsNotStored() {
        sessions.keep("abc", "notice", "Saved.");
        asked(new Doing() {
            void does(Request request) {
                request.getSession().get("notice");
            }
        }, "abc");
        assertEquals(0, sessions.stores);
    }

    /** 4.6 */
    public void testASessionEndedIsRemovedAndItsCookieForgotten() {
        sessions.keep("abc", "notice", "Saved.");
        Doing doing = new Doing() {
            void does(Request request) {
                request.getSession().end();
                saw = String.valueOf(request.getSession());
            }
        };
        Response response = asked(doing, "abc");
        assertEquals("null", doing.saw);
        assert(!sessions.kept.containsKey("abc"));
        assert(response.getCookies().containsKey("session"));
        assert(response.getCookies().get("session") == null);
    }

    /** 4.6: one begun and ended by the same action never was. */
    public void testASessionBegunAndEndedAtOnceIsNeverStored() {
        Response response = asked(new Doing() {
            void does(Request request) {
                request.beginSession().end();
            }
        }, null);
        assertEquals(0, sessions.stores);
        assert(response.getCookies().isEmpty());
    }

    /** 4.7 */
    public void testWhenTheActionFailsNothingIsStored() {
        sessions.keep("abc", "notice", "Saved.");
        Response response = asked(new Doing() {
            void does(Request request) {
                request.getSession().put("notice", "Changed.");
                throw new IllegalStateException("the disc is full");
            }
        }, "abc");
        assertEquals(500, response.getStatus());
        assertEquals(0, sessions.stores);
        assertEquals("Saved.", sessions.text("abc", "notice"));

        response = asked(new Doing() {
            void does(Request request) {
                request.beginSession();
                throw new IllegalStateException("the disc is full");
            }
        }, null);
        assertEquals(0, sessions.stores);
        assert(response.getCookies().isEmpty());
    }

    /**
     * 4.4: a dispatcher that was given no sessions cannot keep one,
     * and says so; it does not let the reader think it was kept.
     */
    public void testADispatcherWithoutSessionsCannotKeepOne() {
        Response response = asked(new Doing() {
            void does(Request request) {
                request.beginSession();
            }
        }, null, null);
        assertEquals(500, response.getStatus());
        assert(response.getCookies().isEmpty());

        response = asked(new Doing() {
            void does(Request request) {
                saw = String.valueOf(request.getSession());
            }
        }, "abc", null);
        assertEquals(200, response.getStatus());
    }

    /** 4.13 */
    public void testRenewingEndsTheSessionAndBeginsAnother() {
        sessions.keep("abc", "notice", "Saved.");
        Doing doing = new Doing() {
            void does(Request request) {
                Session renewed = request.renewSession();
                saw = renewed.getIdentifier() + " " + renewed.get("notice")
                        + " " + (request.getSession() == renewed);
                renewed.put("account", "42");
            }
        };
        Response response = asked(doing, "abc");
        assertEquals("new1 null true", doing.saw);
        assert("the old session is still kept", !sessions.kept.containsKey("abc"));
        assertEquals("42", sessions.text("new1", "account"));
        assertEquals("new1", response.getCookies().get("session"));
    }

    /** 4.13 */
    public void testRenewingWhereThereIsNoSessionBeginsOne() {
        Response response = asked(new Doing() {
            void does(Request request) {
                request.renewSession().put("account", "42");
            }
        }, null);
        assertEquals(1, sessions.stores);
        assertEquals("42", sessions.text("new1", "account"));
        assertEquals("new1", response.getCookies().get("session"));
    }

    /** 4.13, 4.7 */
    public void testWhenTheActionFailsAfterRenewingTheOldSessionStays() {
        sessions.keep("abc", "notice", "Saved.");
        Response response = asked(new Doing() {
            void does(Request request) {
                request.renewSession().put("account", "42");
                throw new IllegalStateException("for the test");
            }
        }, "abc");
        assertEquals(500, response.getStatus());
        assertEquals("Saved.", sessions.text("abc", "notice"));
        assert(!sessions.kept.containsKey("new1"));
        assert(response.getCookies().isEmpty());
    }

    /** 4.13, 4.12 */
    public void testARequestMadeByHandCanRenewItsSession() {
        Request request = new Request("r1", "GET", "/page", null);
        Session first = request.beginSession();
        first.put("token", "abc");
        Session renewed = request.renewSession();
        assert(renewed != first);
        assert(first.isEnded());
        assert(renewed.get("token") == null);
        assert(request.getSession() == renewed);
    }
}
