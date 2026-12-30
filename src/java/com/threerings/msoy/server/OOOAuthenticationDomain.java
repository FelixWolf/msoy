//
// $Id$

package com.threerings.msoy.server;

import java.util.Arrays;

import com.google.inject.Inject;

import com.samskivert.net.MailUtil;
import com.samskivert.util.StringUtil;

import com.samskivert.servlet.user.InvalidUsernameException;
import com.samskivert.servlet.user.UserExistsException;
import com.samskivert.servlet.user.Username;

import com.samskivert.depot.DuplicateKeyException;

import com.threerings.user.OOOUser;
import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.data.all.MemberMailUtil;
import com.threerings.msoy.server.persist.MsoyOOOUserRepository;
import com.threerings.msoy.server.util.PasswordHasher;
import com.threerings.msoy.server.util.RateLimiter;
import com.threerings.msoy.server.util.SecureTokens;
import com.threerings.msoy.underwire.server.SupportLogic;

import static com.threerings.msoy.Log.log;

/**
 * Implements account authentication against the OOO global user database.
 */
public class OOOAuthenticationDomain
    implements AuthenticationDomain
{
    // from interface AuthenticationDomain
    public Account createAccount (String accountName, String password)
        throws ServiceException
    {
        // make sure this account is not already in use
        if (_authrep.loadUserByEmail(accountName, false) != null) {
            throw new ServiceException(MsoyAuthCodes.DUPLICATE_EMAIL);
        }

        // create a new account record
        int userId;
        try {
            userId = _authrep.createUser(new MsoyUsername(accountName), password, accountName,
                                         OOOUser.METASOY_SITE_ID);
        } catch (InvalidUsernameException iue) {
            throw new ServiceException(MsoyAuthCodes.INVALID_EMAIL);
        } catch (UserExistsException uee) {
            throw new ServiceException(MsoyAuthCodes.DUPLICATE_EMAIL);
        }

        // load up our newly created record
        OOOUser user = _authrep.loadUser(userId);
        if (user == null) {
            throw new ServiceException(MsoyAuthCodes.SERVER_ERROR);
        }

        // create and return an account metadata record
        OOOAccount account = new OOOAccount();
        account.accountName = user.email;
        account.user = user;
        return account;
    }

    // from interface AuthenticationDomain
    public void uncreateAccount (String accountName)
    {
        OOOUser user = _authrep.loadUserByEmail(accountName, false);
        if (user != null) {
            _authrep.uncreateUser(user.userId);
        }
    }

    // from interface AuthenticationDomain
    public void updateAccountName (String accountName, String newAccountName)
        throws ServiceException
    {
        OOOUser user = requireUser(accountName, false);

        // if they have not yet set their permaname, change their account name to their new email
        // address to keep things in sync
        if (user.username.equals(accountName)) {
            try {
                _authrep.changeUsername(user.userId, newAccountName);
            } catch (UserExistsException uee) {
                throw new ServiceException(MsoyAuthCodes.DUPLICATE_EMAIL);
            }
        }

        try {
            _authrep.changeEmail(user.userId, newAccountName);
        } catch (DuplicateKeyException dke) {
            // this should not be possible, but impossible shit happens all the goddamned time
            // around these parts, so we'll just be extra thorough and revert our username change
            try {
                _authrep.changeUsername(user.userId, accountName);
            } catch (UserExistsException uee) {
                log.info("Someone shoot me now.", "uid", user.userId, "oname", accountName,
                         "nname", newAccountName);
            }
            throw new ServiceException(MsoyAuthCodes.DUPLICATE_EMAIL);
        }
    }

    // from interface AuthenticationDomain
    public void updatePermaName (String accountName, String newPermaName)
        throws ServiceException
    {
        OOOUser user = requireUser(accountName, false);
        try {
            _authrep.changeUsername(user.userId, newPermaName);
        } catch (UserExistsException uee) {
            throw new ServiceException(MsoyAuthCodes.DUPLICATE_PERMANAME);
        }
    }

    // from interface AuthenticationDomain
    public void updatePassword (String accountName, String newPassword)
        throws ServiceException
    {
        OOOUser user = requireUser(accountName, false);
        _authrep.changePassword(user.userId, newPassword);
        // whoever was guessing the old one shouldn't keep them from using this one
        _logonLimit.clear(accountName.toLowerCase());
    }

    // from interface AuthenticationDomain
    public Account authenticateAccount (String accountName, String password)
        throws ServiceException
    {
        // Don't let people guess passwords endlessly. This happens before we look at the password as
        // many attempts can be made at once, and also for accounts that don't exist as this would
        // otherwise tell which ones do. Guests have no password, so there's nothing to guess.
        boolean limited = (PASSWORD_BYPASS != password) && !MemberMailUtil.isPermaguest(accountName);
        String limitKey = accountName.toLowerCase();
        if (limited && !_logonLimit.tryOp(limitKey)) {
            log.info("Refusing logon, too many failed attempts", "accountName", accountName);
            throw new ServiceException(MsoyAuthCodes.TOO_MANY_LOGONS);
        }

        OOOUser user;
        try {
            user = requireUser(accountName, true);
        } catch (ServiceException se) {
            if (PASSWORD_BYPASS != password) {
                // take as long as we would have if the account did exist
                checkPassword("", DUMMY_HASH, password);
            }
            throw se;
        }

        // now check their password
        // Note that PASSWORD_BYPASS is compared with object equality, to prevent someone
        // from hacking their credentials and passing the contents of the constant.
        if (PASSWORD_BYPASS != password && !checkPassword(user.email, user.password, password)) {
            throw new ServiceException(MsoyAuthCodes.INVALID_LOGON);
        }
        if (limited) {
            _logonLimit.clear(limitKey);
        }

        // create and return an account record
        OOOAccount account = new OOOAccount();
        account.accountName = user.email;
        account.user = user;
        return account;
    }

    // from interface AuthenticationDomain
    public void validateAccount (
            Account account, String machIdent, boolean newIdent)
        throws ServiceException
    {
        OOOAccount oooacc = (OOOAccount)account;
        OOOUser user = oooacc.user;

        // if they gave us an invalid machIdent, ban them
        if (!newIdent && !StringUtil.isBlank(machIdent) &&
                !AuthLogic.isValidIdent(machIdent)) {
            if (_authrep.ban(OOOUser.METASOY_SITE_ID, user.username)) {
                _supportLogic.reportAutoBan(user, "AUTO-BAN: supplied invalid machIdent");
            }

        // otherwire add the ident if necessary
        } else {
            String[] machIdents = _authrep.loadMachineIdents(user.userId);

            // if we have never seen them before...
            if (machIdents == null) {
                _authrep.addUserIdent(user.userId, machIdent);

            } else if (Arrays.binarySearch(machIdents, machIdent) < 0) {
                // and slap it in the db
                _authrep.addUserIdent(user.userId, machIdent);
            }
        }

        // if this is a banned user, mark that ident
        if (user.holdsToken(OOOUser.MSOY_BANNED) ||
                _authrep.isBannedIdent(machIdent, OOOUser.METASOY_SITE_ID)) {
            _authrep.addTaintedIdent(machIdent);
            throw new ServiceException(MsoyAuthCodes.BANNED);
        }

        // don't let those bastards grief us
        if (account.firstLogon && (_authrep.isTaintedIdent(machIdent)) ) {
            throw new ServiceException(MsoyAuthCodes.MACHINE_TAINTED);
        }

        // if the user has bounced a check or reversed payment, let them know
        if (user.holdsToken(OOOUser.MSOY_DEADBEAT)) {
            throw new ServiceException(MsoyAuthCodes.DEADBEAT);
        }

        // you're all clear kid...
    }

    // from interface AuthenticationDomain
    public void validateAccount (Account account)
        throws ServiceException
    {
        OOOAccount oooacc = (OOOAccount)account;
        if (oooacc.user.holdsToken(OOOUser.MSOY_BANNED)) {
            throw new ServiceException(MsoyAuthCodes.BANNED);
        }
        // TODO: do we care about other badness like DEADBEAT?
    }

    // from interface AuthenticationDomain
    public String generatePasswordResetCode (String accountName)
        throws ServiceException
    {
        OOOUser user = _authrep.loadUserByEmail(accountName, false);
        // this needs to include a secret that's not in the database, otherwise getting hold of a copy
        // of the database would be enough to reset everyone's password
        return (user == null) ? null : SecureTokens.sign(
            ServerConfig.sharedSecret, "reset:" + user.username + ":" + user.password);
    }

    // from interface AuthenticationDomain
    public boolean validatePasswordResetCode (String accountName, String code)
        throws ServiceException
    {
        return code.equals(generatePasswordResetCode(accountName));
    }

    // from interface AuthenticationDomain
    public boolean isUniqueIdent (String machIdent)
    {
        return _authrep.getMachineIdentCount(machIdent) == 0;
    }

    /**
     * @param isForLogon if true, throw a ServiceException that doesn't indicate
     * that the account wasn't found.
     */
    protected OOOUser requireUser (String accountName, boolean isForLogon)
        throws ServiceException
    {
        OOOUser user = _authrep.loadUserByEmail(accountName, false);
        if (user == null) {
            throw new ServiceException(
                isForLogon ? MsoyAuthCodes.INVALID_LOGON : MsoyAuthCodes.NO_SUCH_USER);
        }
        return user;
    }

    /**
     * Checks a password against the one stored in the database.
     */
    protected static boolean checkPassword (String email, String stored, String password)
        throws ServiceException
    {
        if (StringUtil.isBlank(stored)) {
            // permaguests have no password, their unguessable email address is all they need;
            // others without one (e.g. those that use Facebook) have to log in some other way
            return MemberMailUtil.isPermaguest(email) && "".equals(password);
        }
        try {
            return PasswordHasher.matches(stored, password);
        } catch (PasswordHasher.OverloadedException oe) {
            log.warning("Too many people logging in, turning one away");
            throw new ServiceException(MsoyAuthCodes.SERVER_UNAVAILABLE);
        }
    }

    protected static class OOOAccount extends Account
    {
        public OOOUser user;
    }

    protected static class MsoyUsername extends Username
    {
        public MsoyUsername (String username) throws InvalidUsernameException {
            super(username);
        }
        @Override
        protected void validateName (String username) throws InvalidUsernameException {
            if (!MailUtil.isValidAddress(username)) {
                throw new InvalidUsernameException("");
            }
        }
    }

    /** Limits how many times in a row one can get the password of an account wrong. This is shared by
     * everything that takes a password. */
    protected static RateLimiter _logonLimit = new RateLimiter(20, 15 * 60 * 1000L);

    /** The hash of something random. */
    protected static final String DUMMY_HASH = PasswordHasher.hash(SecureTokens.generate());

    @Inject protected MsoyOOOUserRepository _authrep;
    @Inject protected SupportLogic _supportLogic;
}
