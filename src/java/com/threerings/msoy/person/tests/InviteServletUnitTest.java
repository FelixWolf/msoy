//
// $Id$

package com.threerings.msoy.person.tests;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;

import org.junit.Before;
import org.junit.Test;

import com.samskivert.depot.PersistenceContext;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.DeploymentConfig;
import com.threerings.msoy.data.all.MemberMailUtil;
import com.threerings.msoy.game.server.persist.GameInfoRecord;
import com.threerings.msoy.game.server.persist.MsoyGameRepository;
import com.threerings.msoy.mail.gwt.MailPayload;
import com.threerings.msoy.mail.server.MailLogic;
import com.threerings.msoy.person.gwt.InvitationResults;
import com.threerings.msoy.person.server.InviteServlet;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.web.gwt.EmailContact;
import com.threerings.msoy.web.gwt.Invitation;

import static org.junit.Assert.*;

/**
 * Tests who {@link InviteServlet} lets send what to whom.
 */
public class InviteServletUnitTest
{
    @Before public void setUp ()
    {
        _servlet = new TestServlet();
        _servlet.caller = new MemberRecord();
        _servlet.caller.memberId = 1;
        _servlet.caller.accountName = "someone@example.com";
        _servlet.caller.setFlag(MemberRecord.Flag.VALIDATED, true);
    }

    @Test public void testValidated ()
        throws Exception
    {
        _servlet.caller.setFlag(MemberRecord.Flag.VALIDATED, false);
        try {
            _servlet.sendInvites(contacts(1), "Me", "Subject", "Message", false);
            fail();
        } catch (ServiceException se) {
            assertEquals(InvitationResults.NOT_VALIDATED, se.getMessage());
        }
        assertEquals(InvitationResults.NOT_VALIDATED, gameInvite(GAME_URL));
        assertEquals(0, _servlet.sent.size());
    }

    @Test public void testInviterLimit ()
        throws Exception
    {
        InvitationResults results =
            _servlet.sendInvites(contacts(60), "Me", "Subject", "Message", false);
        assertEquals(50, _servlet.sent.size());
        assertNull(results.results[49]);
        assertEquals(InvitationResults.TOO_MANY_INVITES, results.results[50]);

        // someone else can still send them
        _servlet.caller.memberId = 2;
        _servlet.sendInvites(contacts(1), "Me", "Subject", "Message", false);
        assertEquals(51, _servlet.sent.size());
    }

    @Test public void testInviteeLimit ()
        throws Exception
    {
        for (int ii = 0; ii < 10; ii++) {
            _servlet.caller.memberId = ii + 1;
            gameInvite(GAME_URL);
        }
        assertEquals(5, _servlet.sent.size());
    }

    @Test public void testText ()
        throws Exception
    {
        _servlet.sendInvites(
            contacts(1), "Me\nBcc: x", "Subject\r\n\r\nBody\u2028", "Message\nline", false);
        assertEquals("Me Bcc: x|Subject Body|Message\nline", _servlet.sent.get(0));

        char[] message = new char[2001];
        Arrays.fill(message, 'x');
        try {
            _servlet.sendInvites(contacts(1), "Me", "Subject", new String(message), false);
            fail();
        } catch (ServiceException se) {
            assertEquals(InvitationResults.MESSAGE_TOO_LONG, se.getMessage());
        }
    }

    @Test public void testGameURL ()
        throws Exception
    {
        assertNull(gameInvite(GAME_URL));
        assertNotNull(gameInvite(null));
        assertNotNull(gameInvite("http://evil.example/friend/1/world-game"));
        assertNotNull(gameInvite(GAME_URL + "\nhttp://evil.example/"));
        assertNotNull(gameInvite(DeploymentConfig.serverURL + "swizzle/token/"));
        assertEquals(1, _servlet.sent.size());
    }

    @Test public void testWhirledMail ()
        throws Exception
    {
        _servlet.sendWhirledMailGameInvites(Sets.newHashSet(2, 3, 4), 1, "Subject", "Body", "");
        assertEquals(Sets.newHashSet(2, 4), _servlet.recipients);

        _servlet.recipients = null;
        _servlet.caller.accountName = MemberMailUtil.makePermaguestEmail(
            "0123456789abcdef0123456789abcdef");
        assertTrue(_servlet.caller.isPermaguest());
        try {
            _servlet.sendWhirledMailGameInvites(Sets.newHashSet(2), 1, "Subject", "Body", "");
            fail();
        } catch (ServiceException se) {
            assertEquals(MsoyAuthCodes.ACCESS_DENIED, se.getMessage());
        }
        assertNull(_servlet.recipients);
    }

    /**
     * Sends a game invitation to an address that's always the same.
     *
     * @return the resulting error, if the entire request was refused.
     */
    protected String gameInvite (String url)
    {
        try {
            _servlet.sendGameInvites(contacts(1), 1, "Me", url, "Message");
            return null;
        } catch (ServiceException se) {
            return se.getMessage();
        }
    }

    protected static List<EmailContact> contacts (int count)
    {
        List<EmailContact> contacts = Lists.newArrayList();
        for (int ii = 0; ii < count; ii++) {
            EmailContact contact = new EmailContact();
            contact.name = "Friend";
            contact.email = "friend" + ii + "@example.com";
            contacts.add(contact);
        }
        return contacts;
    }

    protected static class TestServlet extends InviteServlet
    {
        public MemberRecord caller;
        public List<String> sent = Lists.newArrayList();
        public Set<Integer> recipients;

        public TestServlet () {
            _memberRepo = new MemberRepository(new PersistenceContext()) {
                @Override public Set<Integer> loadFriendIds (int memberId) {
                    return Sets.newHashSet(2, 4, 5);
                }
            };
            _mgameRepo = new MsoyGameRepository(new PersistenceContext()) {
                @Override public GameInfoRecord loadGame (int gameId) {
                    return new GameInfoRecord();
                }
            };
            _mailLogic = new MailLogic() {
                @Override public void startBulkConversation (
                    MemberRecord sender, Set<Integer> recipientIds, String subject, String body,
                    MailPayload payload, boolean checkMuteList) {
                    recipients = recipientIds;
                }
            };
        }

        @Override protected MemberRecord getAuthedUser () {
            return caller;
        }

        @Override protected Invitation sendInvite (
            MemberRecord inviter, String email, String toName, String fromName, String subject,
            String customMessage) {
            sent.add(fromName + "|" + subject + "|" + customMessage);
            return new Invitation();
        }

        @Override protected void sendGameInvite (
            String gameName, int gameId, MemberRecord inviter, String email, String toName,
            String fromName, String url, String customMessage) {
            sent.add(url);
        }
    }

    protected TestServlet _servlet;

    protected static final String GAME_URL =
        DeploymentConfig.serverURL + "friend/1/world-game_j_1_1__";
}
