//
// $Id$

package com.threerings.msoy.server.tests;

import org.junit.Test;

import com.samskivert.depot.PersistenceContext;

import com.threerings.user.OOOUser;
import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.MemberMailUtil;
import com.threerings.msoy.server.OOOAuthenticationDomain;
import com.threerings.msoy.server.persist.MsoyOOOUserRepository;
import com.threerings.msoy.server.util.PasswordHasher;
import com.threerings.msoy.server.util.RateLimiter;

import static org.junit.Assert.*;

/**
 * Tests the limit on failed logons of {@link OOOAuthenticationDomain}.
 */
public class OOOAuthenticationDomainUnitTest
{
    @Test public void testLimit ()
    {
        TestDomain domain = new TestDomain();
        assertNull(logon(domain, USER, RIGHT));
        failLogons(domain, USER, 3);
        assertEquals(MsoyAuthCodes.TOO_MANY_LOGONS, logon(domain, USER, WRONG));
        assertEquals(MsoyAuthCodes.TOO_MANY_LOGONS, logon(domain, USER.toUpperCase(), RIGHT));
        // this doesn't keep them from using the session they have
        assertNull(logon(domain, USER, OOOAuthenticationDomain.PASSWORD_BYPASS));
        // nor does it affect anyone else
        assertNull(logon(domain, "other@example.com", RIGHT));
    }

    @Test public void testSuccess ()
    {
        TestDomain domain = new TestDomain();
        for (int ii = 0; ii < 3; ii++) {
            failLogons(domain, USER, 2);
            assertNull(logon(domain, USER, RIGHT));
        }
    }

    @Test public void testUnknown ()
    {
        // these should act the same as ones that exist
        TestDomain domain = new TestDomain();
        failLogons(domain, UNKNOWN, 3);
        assertEquals(MsoyAuthCodes.TOO_MANY_LOGONS, logon(domain, UNKNOWN, WRONG));
    }

    @Test public void testPurgedGuest ()
    {
        // the client gets a new guest account if this fails, but only with this error
        String guest = MemberMailUtil.makePermaguestEmail("0123456789abcdef0123456789abcdef");
        failLogons(new TestDomain(), guest, 10);
    }

    @Test public void testReset ()
        throws Exception
    {
        TestDomain domain = new TestDomain();
        failLogons(domain, USER, 3);
        domain.updatePassword(USER, RIGHT);
        assertNull(logon(domain, USER, RIGHT));
    }

    protected static void failLogons (TestDomain domain, String accountName, int count)
    {
        for (int ii = 0; ii < count; ii++) {
            assertEquals(MsoyAuthCodes.INVALID_LOGON, logon(domain, accountName, WRONG));
        }
    }

    /**
     * Returns the resulting error, or null if this worked.
     */
    protected static String logon (TestDomain domain, String accountName, String password)
    {
        try {
            domain.authenticateAccount(accountName, password);
            return null;
        } catch (ServiceException se) {
            return se.getMessage();
        }
    }

    protected static class TestDomain extends OOOAuthenticationDomain
    {
        public TestDomain () {
            _logonLimit = new RateLimiter(3, 60 * 1000L);
            _authrep = new MsoyOOOUserRepository(new PersistenceContext()) {
                @Override public OOOUser loadUserByEmail (String email, boolean loadIdents) {
                    if (email.equals(UNKNOWN) || MemberMailUtil.isPermaguest(email)) {
                        return null;
                    }
                    OOOUser user = new OOOUser();
                    user.email = email;
                    user.password = HASH;
                    return user;
                }
                @Override public void changePassword (int userId, String password) {
                }
            };
        }
    }

    protected static final String USER = "someone@example.com", UNKNOWN = "nobody@example.com";
    protected static final String RIGHT = "right", WRONG = "wrong";
    protected static final String HASH = PasswordHasher.hash(RIGHT);
}
