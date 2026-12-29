//
// $Id$

package com.threerings.msoy.server.persist;

import java.sql.Date;

import com.samskivert.depot.Key;
import com.samskivert.depot.PersistentRecord;
import com.samskivert.depot.annotation.*;
import com.samskivert.depot.expression.ColumnExp;

import com.threerings.msoy.server.util.SecureTokens;

/**
 * Contains a mapping from (the hash of) a session token to a member id. Used to persist an
 * authenticated session for some period of time. Members have one for each time they logged on.
 */
@Entity
public class SessionRecord extends PersistentRecord
{
    // AUTO-GENERATED: FIELDS START
    public static final Class<SessionRecord> _R = SessionRecord.class;
    public static final ColumnExp<String> TOKEN = colexp(_R, "token");
    public static final ColumnExp<Integer> MEMBER_ID = colexp(_R, "memberId");
    public static final ColumnExp<Date> EXPIRES = colexp(_R, "expires");
    // AUTO-GENERATED: FIELDS END

    /** Increment this value if you modify the definition of this persistent
     * object in a way that will result in a change to its SQL counterpart. */
    public static final int SCHEMA_VERSION = 2;

    /** The hash of the unique session identifier, see {@link SecureTokens#hash}. The identifier
     * itself is only known to the client. */
    @Id
    public String token;

    /** The id of the member bound to this session. */
    @Index
    public int memberId;

    /** The time at which this session will be expired. */
    public Date expires;

    /** Used when unserializing. */
    public SessionRecord ()
    {
    }

    // AUTO-GENERATED: METHODS START
    /**
     * Create and return a primary {@link Key} to identify a {@link SessionRecord}
     * with the supplied key values.
     */
    public static Key<SessionRecord> getKey (String token)
    {
        return newKey(_R, token);
    }

    /** Register the key fields in an order matching the getKey() factory. */
    static { registerKeyFields(TOKEN); }
    // AUTO-GENERATED: METHODS END
}
