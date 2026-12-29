//
// $Id$

package com.threerings.msoy.server.util;

import java.security.SecureRandom;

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

    protected static final SecureRandom _random = new SecureRandom();
}
