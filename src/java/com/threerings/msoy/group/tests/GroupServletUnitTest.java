//
// $Id$

package com.threerings.msoy.group.tests;

import org.junit.Test;

import com.samskivert.depot.PersistenceContext;

import com.threerings.orth.data.MediaDesc;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.all.HashMediaDesc;
import com.threerings.msoy.data.all.MediaMimeTypes;
import com.threerings.msoy.group.data.all.GroupMembership.Rank;
import com.threerings.msoy.group.data.all.Medal;
import com.threerings.msoy.group.server.GroupServlet;
import com.threerings.msoy.group.server.persist.GroupRepository;
import com.threerings.msoy.group.server.persist.MedalRecord;
import com.threerings.msoy.group.server.persist.MedalRepository;
import com.threerings.msoy.server.persist.MemberRecord;

import static org.junit.Assert.*;

/**
 * Tests {@link GroupServlet}.
 */
public class GroupServletUnitTest
{
    @Test public void testUpdateMedal ()
    {
        assertTrue(updateMedal(0, OWN_GROUP));
        assertTrue(updateMedal(OWN_MEDAL, OWN_GROUP));
        // claiming that someone else's medal is ours
        assertFalse(updateMedal(OTHER_MEDAL, OWN_GROUP));
        assertFalse(updateMedal(OTHER_MEDAL, OTHER_GROUP));
        assertFalse(updateMedal(OWN_MEDAL, OTHER_GROUP));
        assertFalse(updateMedal(99, OWN_GROUP));
    }

    protected boolean updateMedal (int medalId, int groupId)
    {
        TestServlet servlet = new TestServlet();
        Medal medal = new Medal();
        medal.medalId = medalId;
        medal.groupId = groupId;
        medal.name = "Name";
        medal.description = "Description";
        medal.icon = new HashMediaDesc(
            new byte[20], MediaMimeTypes.IMAGE_PNG, MediaDesc.NOT_CONSTRAINED);
        try {
            servlet.updateMedal(medal);
            assertEquals(medalId, servlet.stored.medalId);
            return true;
        } catch (ServiceException se) {
            assertNull(servlet.stored);
            return false;
        }
    }

    protected static class TestServlet extends GroupServlet
    {
        public MedalRecord stored;

        public TestServlet () {
            _groupRepo = new GroupRepository(new PersistenceContext()) {
                @Override public Rank getRank (int groupId, int memberId) {
                    return (groupId == OWN_GROUP) ? Rank.MANAGER : Rank.MEMBER;
                }
            };
            _medalRepo = new MedalRepository(new PersistenceContext()) {
                @Override public MedalRecord loadMedal (int medalId) {
                    if (medalId != OWN_MEDAL && medalId != OTHER_MEDAL) {
                        return null;
                    }
                    MedalRecord record = new MedalRecord();
                    record.medalId = medalId;
                    record.groupId = (medalId == OWN_MEDAL) ? OWN_GROUP : OTHER_GROUP;
                    return record;
                }
                @Override public boolean groupContainsMedalName (int groupId, String name) {
                    return false;
                }
                @Override public boolean storeMedal (MedalRecord medal) {
                    stored = medal;
                    return true;
                }
            };
        }

        @Override protected MemberRecord getAuthedUser () {
            MemberRecord mrec = new MemberRecord();
            mrec.memberId = 10; // the first member is always an admin
            mrec.accountName = "someone@example.com";
            return mrec;
        }
    }

    protected static final int OWN_GROUP = 1, OTHER_GROUP = 2;
    protected static final int OWN_MEDAL = 3, OTHER_MEDAL = 4;
}
