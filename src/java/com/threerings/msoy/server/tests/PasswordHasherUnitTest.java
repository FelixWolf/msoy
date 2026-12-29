//
// $Id$

package com.threerings.msoy.server.tests;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.google.common.collect.Lists;

import org.junit.Test;

import com.threerings.msoy.server.util.PasswordHasher;

import static org.junit.Assert.*;

/**
 * Tests {@link PasswordHasher}.
 */
public class PasswordHasherUnitTest
{
    @Test public void testReference ()
    {
        // this was created by the reference implementation of Argon2
        assertTrue(PasswordHasher.matches(REFERENCE, PASSWORD));
        assertFalse(PasswordHasher.matches(REFERENCE, PASSWORD.toUpperCase()));
    }

    @Test public void testHash ()
    {
        String hash = PasswordHasher.hash(PASSWORD);
        assertTrue(hash, hash.startsWith(PasswordHasher.PREFIX + "v=19$m=19456,t=2,p=1$"));
        assertEquals(REFERENCE.length(), hash.length());
        assertTrue(PasswordHasher.matches(hash, PASSWORD));
        assertFalse(PasswordHasher.matches(hash, ""));
        // the point of having a salt
        assertFalse(hash.equals(PasswordHasher.hash(PASSWORD)));
    }

    @Test public void testNotHashed ()
    {
        // most importantly, knowing what's in the database doesn't help
        for (String stored : new String[] { null, "", PASSWORD, "$argon2id$", REFERENCE + "$" }) {
            assertFalse(PasswordHasher.matches(stored, stored));
        }
        assertFalse(PasswordHasher.matches(REFERENCE, REFERENCE));
        assertFalse(PasswordHasher.matches(REFERENCE, null));
    }

    @Test public void testConcurrent ()
        throws Exception
    {
        ExecutorService executor = Executors.newFixedThreadPool(16);
        List<Future<Boolean>> results = Lists.newArrayList();
        for (int ii = 0; ii < 32; ii++) {
            final boolean valid = (ii % 2 == 0);
            results.add(executor.submit(new Callable<Boolean>() {
                public Boolean call () {
                    return valid == PasswordHasher.matches(REFERENCE, valid ? PASSWORD : "no");
                }
            }));
        }
        for (Future<Boolean> result : results) {
            assertTrue(result.get());
        }
        executor.shutdown();
    }

    /** What our clients send if the password is "monkey". */
    protected static final String PASSWORD = "d0763edaa9d9bd2a9516280e9044d885";

    protected static final String REFERENCE =
        "$argon2id$v=19$m=19456,t=2,p=1$MDEyMzQ1Njc4OWFiY2RlZg$" +
        "FTIwEGep87Ih/0EgKZesfZNFFchlDUCILuwfc0g5FKQ";
}
