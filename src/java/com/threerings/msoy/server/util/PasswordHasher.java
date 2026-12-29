//
// $Id$

package com.threerings.msoy.server.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/**
 * Hashes passwords using Argon2id for storage in the database.
 *
 * <p> Note that what our clients call a password is really the MD5 hash (in hexadecimal) of what
 * the user typed. That's just as hard to guess, so we simply treat it as the password.
 *
 * <p> Hashes are stored in the usual format, which includes the parameters that were used. Thus
 * the ones below can be changed without affecting existing passwords.
 */
public class PasswordHasher
{
    /** What all of our hashes start with. */
    public static final String PREFIX = "$argon2id$";

    /** The number of hashes that are calculated at the same time, at most. */
    public static final int MAX_CONCURRENT = 4;

    /** Thrown if there are so many people logging in that we can't get to a password in time. */
    public static class OverloadedException extends RuntimeException
    {
        public OverloadedException () {
            super("Too many passwords to hash");
        }
    }

    /**
     * Hashes a password using a random salt.
     */
    public static String hash (String password)
    {
        byte[] salt = new byte[SALT_LENGTH];
        _random.nextBytes(salt);
        byte[] hash = argon2id(password, salt, MEMORY, ITERATIONS, PARALLELISM, HASH_LENGTH);
        Base64.Encoder encoder = Base64.getEncoder().withoutPadding();
        return PREFIX + "v=19$m=" + MEMORY + ",t=" + ITERATIONS + ",p=" + PARALLELISM + "$" +
            encoder.encodeToString(salt) + "$" + encoder.encodeToString(hash);
    }

    /**
     * Returns true if the supplied value was created by {@link #hash} from the supplied password.
     * Anything that isn't one of our hashes doesn't match any password.
     */
    public static boolean matches (String stored, String password)
    {
        Matcher m = (stored == null || password == null) ? null : FORMAT.matcher(stored);
        if (m == null || !m.matches()) {
            return false;
        }
        byte[] salt = Base64.getDecoder().decode(m.group(4));
        byte[] hash = Base64.getDecoder().decode(m.group(5));
        return MessageDigest.isEqual(hash, argon2id(
            password, salt, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
            Integer.parseInt(m.group(3)), hash.length));
    }

    protected static byte[] argon2id (
        String password, byte[] salt, int memory, int iterations, int parallelism, int length)
    {
        // this is slow and needs a lot of memory by design, so don't let a flood of logins use up
        // everything we have
        try {
            if (!_permits.tryAcquire(MAX_WAIT, TimeUnit.SECONDS)) {
                throw new OverloadedException();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new OverloadedException();
        }
        try {
            Argon2BytesGenerator generator = new Argon2BytesGenerator();
            generator.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memory).withIterations(iterations).withParallelism(parallelism)
                .withSalt(salt).build());
            byte[] hash = new byte[length];
            generator.generateBytes(password.getBytes(StandardCharsets.UTF_8), hash);
            return hash;
        } finally {
            _permits.release();
        }
    }

    protected static final SecureRandom _random = new SecureRandom();
    protected static final Semaphore _permits = new Semaphore(MAX_CONCURRENT, true);

    /** Our parameters (the memory is in KiB), which are the ones recommended by OWASP. */
    protected static final int MEMORY = 19 * 1024, ITERATIONS = 2, PARALLELISM = 1;

    /** The size of our salts and hashes in bytes. */
    protected static final int SALT_LENGTH = 16, HASH_LENGTH = 32;

    /** How long (in seconds) we wait for our turn. */
    protected static final int MAX_WAIT = 10;

    protected static final Pattern FORMAT = Pattern.compile(
        "\\$argon2id\\$v=19\\$m=(\\d{1,7}),t=(\\d{1,3}),p=(\\d{1,2})" +
        "\\$([A-Za-z0-9+/]+)\\$([A-Za-z0-9+/]+)");
}
