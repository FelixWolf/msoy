//
// $Id$

package com.threerings.msoy.underwire.server;

import java.util.Properties;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import com.samskivert.servlet.user.AuthenticationFailedException;
import com.samskivert.servlet.user.InvalidPasswordException;
import com.samskivert.servlet.user.NoSuchUserException;

import com.samskivert.depot.PersistenceContext;

import com.threerings.sling.server.UserLogic;
import com.threerings.sling.web.client.SlingException;
import com.threerings.sling.web.data.Account;
import com.threerings.sling.web.data.AccountName;
import com.threerings.user.OOOUser;
import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.MemberName;
import com.threerings.msoy.server.AccountLogic;
import com.threerings.msoy.server.MsoyAuthenticator;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.server.persist.MsoyOOOUserRepository;
import com.threerings.msoy.underwire.gwt.MsoyAccount;

import static com.threerings.msoy.Log.log;

/**
 * Customizes the {@link UserLogic} with some MSOY bits. What Sling calls the name of an account is
 * the member id with us, and we have our own sessions and passwords.
 */
@Singleton
public class MsoyUserLogic extends UserLogic
{
    @Inject public MsoyUserLogic (PersistenceContext pctx)
    {
        // the properties are for its user manager, which we don't use
        super(new Properties(), pctx);
    }

    @Override // from UserLogic
    public Caller loadCaller (String authtok)
        throws SlingException
    {
        try {
            MemberRecord mrec = _memberRepo.loadMemberForSession(authtok);
            return (mrec == null) ? null : createCaller(mrec, authtok);

        } catch (Exception e) {
            log.warning("Failed to load caller.", e);
            throw new SlingException("m.internal_error");
        }
    }

    @Override // from UserLogic
    public Caller userLogin (String username, String password, int expireDays)
        throws AuthenticationFailedException, InvalidPasswordException, SlingException
    {
        try {
            MemberRecord mrec = _author.authenticateSession(username, password);
            return createCaller(mrec, _memberRepo.startSession(mrec.memberId, expireDays));

        } catch (ServiceException se) {
            // convert the exception into the required type
            String message = se.getMessage();
            if (message.equals(MsoyAuthCodes.NO_SUCH_USER)) {
                throw new NoSuchUserException(message);
            } else if (message.equals(MsoyAuthCodes.INVALID_PASSWORD)) {
                throw new InvalidPasswordException(message);
            } else {
                throw new AuthenticationFailedException(message);
            }
        }
    }

    @Override // from UserLogic
    public boolean refreshSession (String sessionKey, int expireDays)
    {
        // the rest of the site takes care of refreshing the session, and lets it last longer
        return sessionKey != null && _memberRepo.loadMemberForSession(sessionKey) != null;
    }

    @Override // from UserLogic
    public String getSupportUsername (String accountName)
        throws SlingException
    {
        OOOUser user = _msoyUserRepo.loadUserByAccountName(accountName);
        return (user == null) ? null : getUsername(user);
    }

    @Override // from UserLogic
    public void updateEmail (Caller caller, String email)
        throws SlingException
    {
        updateAccountName(caller.email, email);
    }

    @Override // from UserLogic
    public Account getAccountByName (int siteId, String accountName)
        throws SlingException
    {
        return getAccount(siteId, accountName);
    }

    @Override // from UserLogic
    public Account getAccount (int siteId, String name)
        throws SlingException
    {
        OOOUser user = _msoyUserRepo.loadUserByAccountName(name.trim());
        return (user == null) ? null : toAccount(siteId, user);
    }

    @Override // from UserLogic
    public void updateAccount (int accountId, String email, String password)
        throws SlingException
    {
        OOOUser user = _userRepo.loadUser(accountId);
        if (user == null) {
            throw new SlingException("m.unknown_user");
        }

        String accountName = user.email;
        if (email != null && !email.equals(accountName)) {
            updateAccountName(accountName, email);
            accountName = email;
        }
        if (password != null) {
            try {
                _accountLogic.changePassword(requireMember(accountName), password, null);
            } catch (ServiceException se) {
                throw new SlingException(se.getMessage());
            }
        }
    }

    @Override // from UserLogic
    public AccountName[] findAccountsByEmail (String query)
        throws SlingException
    {
        // Whirled downcases all email addresses, so we want our searches to be similarly oblivious
        // to case sensitivity
        return super.findAccountsByEmail(query.trim().toLowerCase());
    }

    @Override // from UserLogic
    protected String getUsername (OOOUser user)
        throws SlingException
    {
        return getUsername(user.email);
    }

    @Override // from UserLogic
    protected String getUsername (String username)
        throws SlingException
    {
        try {
            MemberName name = _memberRepo.loadMemberName(username);
            if (name == null) {
                log.warning("Unable to find member information [email=" + username + "].");
                return null;
            }
            return String.valueOf(name.getId());

        } catch (Exception e) {
            log.warning("Error looking up member", e);
            throw new SlingException("m.internal_error");
        }
    }

    @Override // from UserLogic
    protected Account createAccount ()
    {
        return new MsoyAccount();
    }

    protected Caller createCaller (MemberRecord mrec, String authtok)
    {
        Caller caller = new Caller();
        caller.authtok = authtok;
        caller.username = String.valueOf(mrec.memberId);
        caller.email = mrec.accountName;
        caller.isJrSupport = mrec.isSupport();
        caller.isSupport = mrec.isSupport();
        caller.isAdmin = mrec.isAdmin();
        caller.isMaintainer = mrec.isMaintainer();
        return caller;
    }

    protected void updateAccountName (String oldEmail, String newEmail)
        throws SlingException
    {
        try {
            _accountLogic.updateAccountName(requireMember(oldEmail), newEmail);
        } catch (ServiceException se) {
            throw new SlingException(se.getMessage());
        }
    }

    protected MemberRecord requireMember (String accountName)
        throws SlingException
    {
        MemberRecord mrec = _memberRepo.loadMember(accountName);
        if (mrec == null) {
            throw new SlingException("m.unknown_user");
        }
        return mrec;
    }

    @Inject protected AccountLogic _accountLogic;
    @Inject protected MemberRepository _memberRepo;
    @Inject protected MsoyAuthenticator _author;
    @Inject protected MsoyOOOUserRepository _msoyUserRepo;
}
