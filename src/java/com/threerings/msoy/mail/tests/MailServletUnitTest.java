//
// $Id$

package com.threerings.msoy.mail.tests;

import java.sql.Timestamp;

import org.junit.Before;
import org.junit.Test;

import com.samskivert.depot.PersistenceContext;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.mail.gwt.FriendInvitePayload;
import com.threerings.msoy.mail.gwt.GroupInvitePayload;
import com.threerings.msoy.mail.gwt.MailPayload;
import com.threerings.msoy.mail.server.MailServlet;
import com.threerings.msoy.mail.server.persist.ConvMessageRecord;
import com.threerings.msoy.mail.server.persist.ConversationRecord;
import com.threerings.msoy.mail.server.persist.MailRepository;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.util.JSONMarshaller;

import static org.junit.Assert.*;

/**
 * Tests {@link MailServlet}.
 */
public class MailServletUnitTest
{
    @Before public void setUp ()
        throws Exception
    {
        _servlet = new TestServlet();
        _servlet.setMessage(new GroupInvitePayload(5, false));
    }

    @Test public void testRespond ()
    {
        assertTrue(update(RECIPIENT, SENT, new GroupInvitePayload(5, true)));
        // also if the one who was invited is the one who started the conversation
        _servlet.conversation.initiatorId = RECIPIENT;
        _servlet.conversation.targetId = SENDER;
        assertTrue(update(RECIPIENT, SENT, new GroupInvitePayload(5, true)));
    }

    @Test public void testOthers ()
    {
        assertFalse(update(3, SENT, new GroupInvitePayload(5, true)));
        assertFalse(update(SENDER, SENT, new GroupInvitePayload(5, true)));
        assertFalse(update(RECIPIENT, SENT + 1, new GroupInvitePayload(5, true)));
    }

    @Test public void testPayload ()
        throws Exception
    {
        assertFalse(update(RECIPIENT, SENT, new GroupInvitePayload(6, true)));
        assertFalse(update(RECIPIENT, SENT, new GroupInvitePayload(5, false)));
        assertFalse(update(RECIPIENT, SENT, new FriendInvitePayload()));
        assertFalse(update(RECIPIENT, SENT, null));
        _servlet.setMessage(new FriendInvitePayload());
        assertFalse(update(RECIPIENT, SENT, new GroupInvitePayload(5, true)));
        _servlet.setMessage(null);
        assertFalse(update(RECIPIENT, SENT, new GroupInvitePayload(5, true)));
    }

    protected boolean update (int callerId, long sent, MailPayload payload)
    {
        _servlet.caller.memberId = callerId;
        _servlet.updated = false;
        try {
            _servlet.updatePayload(1, sent, payload);
            assertTrue(_servlet.updated);
            return true;
        } catch (ServiceException se) {
            assertFalse(_servlet.updated);
            return false;
        }
    }

    protected static class TestServlet extends MailServlet
    {
        public MemberRecord caller = new MemberRecord();
        public ConversationRecord conversation = new ConversationRecord();
        public ConvMessageRecord message;
        public boolean updated;

        public TestServlet () {
            caller.accountName = "someone@example.com";
            conversation.initiatorId = SENDER;
            conversation.targetId = RECIPIENT;
            _mailRepo = new MailRepository(new PersistenceContext()) {
                @Override public ConversationRecord loadConversation (int conversationId) {
                    return conversation;
                }
                @Override public ConvMessageRecord loadMessage (int conversationId, long sent) {
                    return (sent == SENT) ? message : null;
                }
                @Override public void updatePayloadState (
                    int conversationId, long sent, byte[] state) {
                    updated = true;
                }
            };
        }

        public void setMessage (MailPayload payload)
            throws Exception
        {
            message = new ConvMessageRecord();
            message.authorId = SENDER;
            message.sent = new Timestamp(SENT);
            if (payload != null) {
                message.payloadType = payload.getType();
                message.payloadState =
                    JSONMarshaller.getMarshaller(payload.getClass()).getStateBytes(payload);
            }
        }

        @Override protected MemberRecord getAuthedUser () {
            return caller;
        }
    }

    protected TestServlet _servlet;

    protected static final int SENDER = 1, RECIPIENT = 2;
    protected static final long SENT = 1000000L;
}
