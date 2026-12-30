//
// $Id$

package com.threerings.msoy.fora.tests;

import org.junit.Test;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.fora.server.IssueServlet;
import com.threerings.msoy.server.persist.MemberRecord;

import static org.junit.Assert.*;

/**
 * Makes sure that only support can load things from {@link IssueServlet}, which includes messages
 * from any group's forum.
 */
public class IssueServletUnitTest
{
    @Test public void testAccess ()
    {
        assertDenied(null, MsoyAuthCodes.SESSION_EXPIRED);
        assertDenied(new MemberRecord(), MsoyAuthCodes.ACCESS_DENIED);
    }

    protected void assertDenied (MemberRecord caller, String error)
    {
        IssueServlet servlet = createServlet(caller);
        for (int ii = 0; ii < 4; ii++) {
            try {
                switch (ii) {
                case 0: servlet.loadMessage(1); break;
                case 1: servlet.loadMessages(1, 1); break;
                case 2: servlet.loadOwners(); break;
                case 3: servlet.loadIssue(1); break;
                }
                fail("Allowed call " + ii);
            } catch (ServiceException se) {
                assertEquals(error, se.getMessage());
            }
        }
    }

    protected static IssueServlet createServlet (final MemberRecord caller)
    {
        return new IssueServlet() {
            @Override protected MemberRecord getAuthedUser () {
                return caller;
            }
        };
    }
}
