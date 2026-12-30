//
// $Id$

package com.threerings.msoy.web.tests;

import org.junit.Test;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.admin.server.RuntimeConfig;
import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.DeploymentConfig;
import com.threerings.msoy.data.all.VisitorInfo;
import com.threerings.msoy.person.server.persist.InvitationRecord;
import com.threerings.msoy.server.AccountLogic;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.web.gwt.AccountInfo;
import com.threerings.msoy.web.gwt.RegisterInfo;
import com.threerings.msoy.web.server.WebUserServlet;

import static org.junit.Assert.*;

/**
 * Tests {@link WebUserServlet}.
 */
public class WebUserServletUnitTest
{
    @Test public void testRegisterGuest ()
        throws Exception
    {
        assertEquals(MsoyAuthCodes.SESSION_EXPIRED, register(0, 5));
        assertEquals(MsoyAuthCodes.ACCESS_DENIED, register(4, 5));
        assertEquals(SAVED, register(5, 5));
    }

    /**
     * Registers while logged in as one member (or nobody if 0) and claiming to be another.
     *
     * @return the resulting error, which is SAVED if we got as far as changing the account.
     */
    protected String register (final int callerId, int guestId)
        throws Exception
    {
        TestServlet servlet = new TestServlet();
        if (callerId != 0) {
            servlet.caller = new MemberRecord();
            servlet.caller.memberId = callerId;
        }
        RegisterInfo info = new RegisterInfo();
        info.email = "someone@example.com";
        info.permaguestId = guestId;
        info.info = new AccountInfo();
        try {
            servlet.register(DeploymentConfig.version, info, false);
            return null;
        } catch (ServiceException se) {
            return se.getMessage();
        }
    }

    protected static class TestServlet extends WebUserServlet
    {
        public MemberRecord caller;

        public TestServlet () {
            _runtime = new RuntimeConfig();
            _runtime.server.registrationEnabled = true;
            _accountLogic = new AccountLogic() {
                @Override public MemberRecord savePermaguestAccount (
                    int memberId, String email, String password, String displayName,
                    String realName, InvitationRecord invite, VisitorInfo vinfo,
                    int[] birthdayYMD) throws ServiceException {
                    throw new ServiceException(SAVED);
                }
            };
        }

        @Override protected MemberRecord getAuthedUser () {
            return caller;
        }
    }

    protected static final String SAVED = "saved";
}
