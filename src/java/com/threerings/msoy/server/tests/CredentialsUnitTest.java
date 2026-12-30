//
// $Id$

package com.threerings.msoy.server.tests;

import org.junit.Test;

import com.threerings.msoy.data.WorldCredentials;
import com.threerings.msoy.web.gwt.FacebookCreds;

import static org.junit.Assert.*;

/**
 * Makes sure that logging someone's credentials doesn't reveal anything one could log in with.
 */
public class CredentialsUnitTest
{
    @Test public void testWorldCredentials ()
    {
        WorldCredentials creds = new WorldCredentials() {
            { _password = SECRET; }
        };
        creds.sessionToken = SECRET;
        creds.visitorId = "visitor";
        assertFalse(creds.toString(), creds.toString().contains(SECRET));
        assertTrue(creds.toString(), creds.toString().contains("visitor"));
    }

    @Test public void testFacebookCreds ()
    {
        FacebookCreds creds = new FacebookCreds();
        creds.uid = "12345";
        creds.accessToken = SECRET;
        creds.signedRequest = SECRET;
        assertFalse(creds.toString(), creds.toString().contains(SECRET));
        assertTrue(creds.toString(), creds.toString().contains("12345"));
    }

    protected static final String SECRET = "5ebe2294ecd0e0f08eab7690d2a6ee69";
}
