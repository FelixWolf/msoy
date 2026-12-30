//
// $Id$

package com.threerings.msoy.server.tests;

import org.junit.Test;

import com.threerings.msoy.server.util.RateLimiter;

import static org.junit.Assert.*;

/**
 * Tests {@link RateLimiter}.
 */
public class RateLimiterUnitTest
{
    @Test public void testLimit ()
    {
        TestLimiter limiter = new TestLimiter();
        assertTrue(limiter.tryOp("a"));
        limiter.time += 600;
        assertTrue(limiter.tryOp("a"));
        assertFalse(limiter.tryOp("a"));
        assertTrue(limiter.tryOp("b"));

        // being refused doesn't extend the period
        limiter.time += 399;
        assertFalse(limiter.tryOp("a"));
        limiter.time += 1;
        assertTrue(limiter.tryOp("a"));
    }

    @Test public void testClear ()
    {
        TestLimiter limiter = new TestLimiter();
        limiter.tryOp("a");
        limiter.tryOp("a");
        limiter.clear("a");
        assertTrue(limiter.tryOp("a"));
    }

    @Test public void testBounded ()
    {
        TestLimiter limiter = new TestLimiter();
        for (int ii = 0; ii < 250000; ii++) {
            limiter.tryOp(ii);
        }
        assertTrue(limiter.size() <= 100000);
        limiter.time += 1000;
        limiter.tryOp("a");
        assertEquals(1, limiter.size());
    }

    protected static class TestLimiter extends RateLimiter
    {
        public long time = 5000;

        public TestLimiter () {
            super(2, 1000);
        }

        public int size () {
            return _entries.size();
        }

        @Override protected long now () {
            return time;
        }
    }
}
