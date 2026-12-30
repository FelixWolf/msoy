//
// $Id$

package com.threerings.msoy.server.util;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Limits how often something may be done by (or to) someone. This is kept in memory, so the counts
 * are per server and start over when it restarts.
 */
public class RateLimiter
{
    /**
     * Creates a limiter that allows an operation the specified number of times per key in a period
     * that starts with the first of them.
     */
    public RateLimiter (int limit, long period)
    {
        _limit = limit;
        _period = period;
    }

    /**
     * Counts an operation.
     *
     * @return false if the operation must be refused.
     */
    public synchronized boolean tryOp (Object key)
    {
        long now = now();

        // the periods are all equally long, so the oldest entries are the first to expire
        Iterator<Entry> iter = _entries.values().iterator();
        while (iter.hasNext()) {
            if (now - iter.next().started < _period && _entries.size() < MAX_ENTRIES) {
                break;
            }
            iter.remove();
        }

        Entry entry = _entries.get(key);
        if (entry == null) {
            _entries.put(key, entry = new Entry(now));
        }
        if (entry.count >= _limit) {
            return false;
        }
        entry.count++;
        return true;
    }

    /**
     * Forgets the operations that were counted for the supplied key.
     */
    public synchronized void clear (Object key)
    {
        _entries.remove(key);
    }

    /**
     * Returns the current time in milliseconds.
     */
    protected long now ()
    {
        return System.nanoTime() / 1000000L;
    }

    protected static class Entry
    {
        public final long started;
        public int count;

        public Entry (long started) {
            this.started = started;
        }
    }

    protected final int _limit;
    protected final long _period;

    /** In the order in which they were added. */
    protected final Map<Object, Entry> _entries = new LinkedHashMap<Object, Entry>();

    /** Keeps made up keys from using all of our memory. */
    protected static final int MAX_ENTRIES = 100000;
}
