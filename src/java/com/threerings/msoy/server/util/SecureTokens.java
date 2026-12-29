//
// $Id$

package com.threerings.msoy.server.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.samskivert.util.StringUtil;

/**
 * Generates values that must not be guessable, which rules out <code>Math.random()</code>: its
 * future output can be calculated from its past output.
 */
public class SecureTokens
{
    /**
     * Returns 128 random bits in the form of 32 hexadecimal digits.
     */
    public static String generate ()
    {
        byte[] data = new byte[16];
        _random.nextBytes(data);
        return StringUtil.hexlate(data);
    }

    /**
     * Returns a string of the specified length that consists of randomly chosen characters.
     */
    public static String generate (String characters, int length)
    {
        StringBuilder buf = new StringBuilder(length);
        for (int ii = 0; ii < length; ii++) {
            buf.append(characters.charAt(_random.nextInt(characters.length())));
        }
        return buf.toString();
    }

    /**
     * Returns the hash (64 hexadecimal digits) of a token, for when we only need to recognize it
     * later on. This is not suitable for anything that can be guessed, like passwords.
     */
    public static String hash (String token)
    {
        try {
            return StringUtil.hexlate(MessageDigest.getInstance("SHA-256").digest(
                token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException gse) {
            throw new RuntimeException(gse); // every JVM is required to support it
        }
    }

    /**
     * Returns a code (64 hexadecimal digits) for the supplied data that can only be calculated by
     * those who know the secret.
     */
    public static String sign (String secret, String data)
    {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return StringUtil.hexlate(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException gse) {
            throw new RuntimeException(gse); // every JVM is required to support it
        }
    }

    protected static final SecureRandom _random = new SecureRandom();
}
