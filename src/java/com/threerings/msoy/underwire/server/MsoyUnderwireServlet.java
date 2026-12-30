//
// $Id$

package com.threerings.msoy.underwire.server;

import javax.servlet.http.HttpServletRequest;

import com.google.common.collect.Iterables;
import com.google.inject.Inject;

import com.threerings.sling.server.UserLogic.Caller;
import com.threerings.sling.web.client.SlingException;
import com.threerings.sling.web.data.Account;
import com.threerings.sling.web.data.AccountName;
import com.threerings.sling.web.data.Event;
import com.threerings.sling.web.data.UserPetition;
import com.threerings.sling.web.server.SlingServlet;
import com.threerings.user.OOOUser;

import com.threerings.msoy.server.MemberNodeActions;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.underwire.gwt.MsoyAccount.SocialStatus;
import com.threerings.msoy.underwire.gwt.SupportService;
import com.threerings.msoy.web.gwt.Pages;
import com.threerings.msoy.web.gwt.WebCreds;

/**
 * Connects the Sling support system with our accounts and sessions.
 */
public class MsoyUnderwireServlet extends SlingServlet
    implements SupportService
{
    // from SupportService
    public void setSocialStatus (int memberId, SocialStatus status)
        throws SlingException
    {
        Caller caller = requireAuthedSupport();
        MemberRecord memberRec = _memberRepo.loadMember(memberId);
        boolean greeter = status == SocialStatus.GREETER;
        boolean troublemaker = status == SocialStatus.TROUBLEMAKER;
        boolean greeterChanged = greeter != memberRec.isGreeter();
        if (greeterChanged || troublemaker != memberRec.isTroublemaker()) {
            memberRec.setFlag(MemberRecord.Flag.GREETER, greeter);
            memberRec.setFlag(MemberRecord.Flag.TROUBLEMAKER, troublemaker);
            _memberRepo.storeFlags(memberRec);
            recordEvent(Event.Type.SUPPORT_ACTION, caller.username, String.valueOf(memberId),
                        "Changed social status to " + status);

            if (greeterChanged) {
                // let the world servers know about the info change
                MemberNodeActions.tokensChanged(memberRec.memberId, memberRec.toTokenRing());
            }
        }
    }

    @Override // from SlingServlet
    public AuthInfo login (String username, String passwordHash)
        throws SlingException
    {
        // people log on using the rest of the site
        throw new SlingException("m.access_denied");
    }

    @Override // from SlingServlet
    public void updateEmail (String email)
        throws SlingException
    {
        // people change their address on their account page
        throw new SlingException("m.access_denied");
    }

    @Override // from SlingServlet
    public int registerPetition (UserPetition petition, String gameName, String message)
        throws SlingException
    {
        // don't take the client's word for what its member is called
        AccountName name = _userLogic.resolveName(requireAuthedUser().username);
        return super.registerPetition(
            petition, Iterables.getFirst(name.gameNames, name.accountName), message);
    }

    @Override // from SlingServlet
    public void registerAnonymousPetition (String email, UserPetition petition, String message)
        throws SlingException
    {
        // our contact page is for members only
        throw new SlingException("m.access_denied");
    }

    @Override // from SlingServlet
    public Account createSupportAccount (String name, String password, String email)
        throws SlingException
    {
        // this would create an account without a member; support staff registers like everyone else
        // and is then given their role on our admin pages
        throw new SlingException("m.access_denied");
    }

    @Override // from SlingServlet
    public int updateFlags (String accountName, int setFlags, int clearFlags)
        throws SlingException
    {
        // we keep roles in the member record and don't use the other flags
        throw new SlingException("m.access_denied");
    }

    @Override // from SlingServlet
    protected AuthInfo createAuthInfo (Caller caller)
        throws SlingException
    {
        AuthInfo ainfo = super.createAuthInfo(caller);
        if (ainfo.isSupport) {
            ainfo.setUrl(AuthUrl.GAME, Pages.ADMINZ.makeLink("info", ""));
            ainfo.setUrl(AuthUrl.BILLING, Pages.ME.makeLink("transactions", "2", ""));
        }
        return ainfo;
    }

    @Override // from SlingServlet
    protected String getSessionCookieName ()
    {
        return WebCreds.credsCookie();
    }

    @Override // from SlingServlet
    protected String getSessionLanguage (HttpServletRequest req)
    {
        return getDefaultLanguage(); // Sling would look in the servlet session, which we don't have
    }

    @Override // from SlingServlet
    protected int getSiteId ()
    {
        return OOOUser.METASOY_SITE_ID;
    }

    // our dependencies
    @Inject protected MemberRepository _memberRepo;
}
