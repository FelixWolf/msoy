//
// $Id$

package com.threerings.msoy.web.tests;

import java.util.List;

import com.google.common.collect.Lists;

import org.junit.Test;

import com.samskivert.depot.PersistenceContext;
import com.samskivert.util.Lifecycle;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.admin.server.RuntimeConfig;
import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.DeploymentConfig;
import com.threerings.msoy.data.all.VisitorInfo;
import com.threerings.msoy.person.server.persist.InvitationRecord;
import com.threerings.msoy.server.AccountLogic;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.server.util.MailSender;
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

    @Test public void testForgotPassword ()
        throws Exception
    {
        TestServlet servlet = new TestServlet();
        // this must not tell whether someone is registered
        servlet.sendForgotPasswordEmail("nobody@example.com");
        assertEquals(0, servlet.sent.size());
        for (int ii = 0; ii < 10; ii++) {
            servlet.sendForgotPasswordEmail((ii % 2 == 0) ? REGISTERED : REGISTERED.toUpperCase());
        }
        assertEquals(3, servlet.sent.size());
        assertEquals(REGISTERED, servlet.sent.get(0));
    }

    @Test public void testValidationLimit ()
        throws Exception
    {
        TestServlet servlet = new TestServlet();
        servlet.caller = new MemberRecord();
        servlet.caller.memberId = 5;
        servlet.caller.accountName = REGISTERED;
        for (int ii = 0; ii < 10; ii++) {
            servlet.resendValidationEmail();
        }
        try {
            servlet.resendValidationEmail();
            fail();
        } catch (ServiceException se) {
            assertEquals("e.too_many_mails", se.getMessage());
        }
        assertEquals(10, servlet.validations);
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
        public List<String> sent = Lists.newArrayList();
        public int validations;

        public TestServlet () {
            _runtime = new RuntimeConfig();
            _runtime.server.registrationEnabled = true;
            _mailer = new MailSender(new Lifecycle()) {
                @Override public void sendTemplateEmail (
                    By initer, String recip, String sender, String template, Object ... params) {
                    sent.add(recip);
                }
            };
            _memberRepo = new MemberRepository(new PersistenceContext()) {
                @Override public MemberRecord loadMember (String accountName) {
                    MemberRecord mrec = new MemberRecord();
                    mrec.accountName = accountName;
                    return mrec;
                }
            };
            _accountLogic = new AccountLogic() {
                @Override public String generatePasswordResetCode (String email) {
                    return email.equalsIgnoreCase(REGISTERED) ? "code" : null;
                }
                @Override public void sendValidationEmail (MemberRecord mrec) {
                    validations++;
                }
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

    protected static final String REGISTERED = "someone@example.com";
    protected static final String SAVED = "saved";
}
