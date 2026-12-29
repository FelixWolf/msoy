//
// $Id$

package com.threerings.msoy.facebook.tests;

import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.Test;

import com.threerings.msoy.facebook.server.FacebookAuthHandler;

import static org.junit.Assert.*;

/**
 * Tests the verification of Facebook's signed requests.
 */
public class FacebookAuthHandlerUnitTest
{
    @Test public void testSignedRequest ()
        throws Exception
    {
        String good = sign(payload("123", NOW), "secret");
        assertTrue(check(good, "123"));

        // someone else's id, the wrong secret, too old, or from the future
        assertFalse(check(good, "124"));
        assertFalse(check(sign(payload("123", NOW), "other"), "123"));
        assertFalse(check(sign(payload("123", NOW - 2 * 24 * 60 * 60), "secret"), "123"));
        assertFalse(check(sign(payload("123", NOW + 60 * 60), "secret"), "123"));

        // a valid signature with a different payload
        String other = sign(payload("124", NOW), "other");
        assertFalse(check(good.split("\\.")[0] + "." + other.split("\\.")[1], "124"));

        for (String bad : new String[] { null, "", ".", "a", "a.b", "a.b.c", good + ".x" }) {
            assertFalse(check(bad, "123"));
        }
    }

    protected static boolean check (String request, String userId)
    {
        return FacebookAuthHandler.isSignedFor(request, userId, "secret", NOW * 1000);
    }

    protected static String payload (String userId, long issued)
    {
        return "{\"algorithm\":\"HMAC-SHA256\",\"issued_at\":" + issued +
            ",\"user_id\":\"" + userId + "\"}";
    }

    protected static String sign (String payload, String secret)
        throws Exception
    {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String data = encoder.encodeToString(payload.getBytes("UTF-8"));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes("UTF-8"), "HmacSHA256"));
        return encoder.encodeToString(mac.doFinal(data.getBytes("UTF-8"))) + "." + data;
    }

    protected static final long NOW = 1700000000L;
}
