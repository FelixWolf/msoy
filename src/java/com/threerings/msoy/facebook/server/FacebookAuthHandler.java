//
// $Id$

package com.threerings.msoy.facebook.server;

import java.io.IOException;
import java.security.MessageDigest;
import java.sql.Date;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.json.JSONObject;

import com.restfb.DefaultFacebookClient;
import com.restfb.types.User;

import com.google.common.collect.Lists;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import com.samskivert.util.StringUtil;

import com.threerings.orth.data.MediaDescSize;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.MsoyAuthCodes;
import com.threerings.msoy.facebook.server.persist.FacebookInfoRecord;
import com.threerings.msoy.profile.gwt.Profile;
import com.threerings.msoy.server.ExternalAuthHandler;
import com.threerings.msoy.web.gwt.ExternalCreds;
import com.threerings.msoy.web.gwt.ExternalSiteId;
import com.threerings.msoy.web.gwt.FacebookCreds;
import com.threerings.msoy.web.gwt.ServiceCodes;
import com.threerings.msoy.web.server.RemoteUploadFile;
import com.threerings.msoy.web.server.UploadUtil;
import com.threerings.msoy.web.server.UploadUtil.PublishingResult;

import static com.threerings.msoy.Log.log;

/**
 * Handles Facebook authentication.
 */
@Singleton
public class FacebookAuthHandler extends ExternalAuthHandler
{
    // trophy bundle: 48939637184

    public static ExternalAuthHandler getInstance ()
    {
        return new FacebookAuthHandler();
    }

    @Override // from ExternalAuthHandler
    public void validateCredentials (ExternalCreds creds)
        throws ServiceException
    {
        // only trust the secrets of our own apps; those of games are known by whoever created the
        // game, and accounts are shared between all of the sites
        ExternalSiteId site = creds.getSite();
        FacebookInfoRecord info = null;
        if (site != null && site.auther == ExternalSiteId.Auther.FACEBOOK &&
                site.getFacebookAppId() != null) {
            try {
                info = _faceLogic.loadSiteInfo(site);
            } catch (RuntimeException re) {
                // there's no such app, handled below
            }
        }

        boolean valid = false;
        if (info != null && !StringUtil.isBlank(info.appSecret)) {
            if (creds instanceof FacebookCreds) {
                valid = isSignedFor(((FacebookCreds)creds).signedRequest, creds.getUserId(),
                                    info.appSecret, System.currentTimeMillis());
            } else if (creds instanceof FacebookAppCreds) {
                // FacebookCallbackServlet checks the signature of these, just make sure that they
                // really came from there
                valid = info.appSecret.equals(((FacebookAppCreds)creds).appSecret);
            }
        }
        if (!valid) {
            log.warning("Rejecting invalid Facebook credentials", "site", site,
                        "uid", creds.getUserId());
            throw new ServiceException(MsoyAuthCodes.INVALID_LOGON);
        }
    }

    /**
     * Checks whether a "signed request" was recently created by Facebook, using our app's secret,
     * for the specified user. It looks like <code>signature.payload</code>, both of which are
     * encoded using the URL-safe variant of base 64.
     */
    public static boolean isSignedFor (String request, String userId, String secret, long now)
    {
        try {
            String[] parts = request.split("\\.", -1);
            if (parts.length != 2) {
                return false;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes("UTF-8"), "HmacSHA256"));
            byte[] expected = mac.doFinal(parts[1].getBytes("UTF-8"));
            if (!MessageDigest.isEqual(expected, Base64.getUrlDecoder().decode(parts[0]))) {
                return false;
            }
            JSONObject data = new JSONObject(
                new String(Base64.getUrlDecoder().decode(parts[1]), "UTF-8"));
            long age = now / 1000 - data.getLong("issued_at");
            return "HMAC-SHA256".equalsIgnoreCase(data.getString("algorithm")) &&
                userId.equals(data.get("user_id").toString()) &&
                age > -MAX_CLOCK_SKEW && age < MAX_REQUEST_AGE;

        } catch (Exception e) {
            return false; // it's malformed
        }
    }

    @Override // from ExternalAuthHandler
    public Info getInfo (ExternalCreds creds)
        throws ServiceException
    {
        DefaultFacebookClient client;
        if (creds instanceof FacebookCreds) {
            client = new DefaultFacebookClient(((FacebookCreds)creds).accessToken);
        } else if (creds instanceof FacebookAppCreds) {
            throw new IllegalArgumentException("Canvas apps are unimplemented!");
        } else {
            throw new IllegalArgumentException("Invalid creds: " + creds);
        }

        Info info = new Info();
        try {
            // Lookup information from this user's Facebook profile
            User user = client.fetchObject("me", User.class);
            info.displayName = user.getFirstName();
            if ("male".equalsIgnoreCase(user.getGender())) {
                info.profile.sex = Profile.SEX_MALE;
            } else if ("female".equalsIgnoreCase(user.getGender())) {
                info.profile.sex = Profile.SEX_FEMALE;
            }
            info.profile.realName = user.getName();
            info.profile.location = (user.getLocation() != null) ?
                user.getLocation().getName() : "";

            java.util.Date bday = user.getBirthdayAsDate();
            info.profile.birthday = bday != null ? new Date(bday.getTime()) : null;
            info.friendIds = _faceLogic.fetchFriends(client);

            try {
                PublishingResult result = UploadUtil.publishThumbnail(new RemoteUploadFile(
                    "http://graph.facebook.com/" + user.getId() + "/picture"));
                log.info("Got photo", "media", result.getMediaDesc());
                info.profile.setPhoto(result.getMediaDesc());
            } catch (IOException e) {
                log.warning("Failed to copy profile photo from Facebook", e);
            }

            return info;

        } catch (Exception e) {
            log.warning("Facebook getInfo() failed", "creds", creds, e);
            throw new ServiceException(ServiceCodes.E_INTERNAL_ERROR);
        }
    }

    @Inject protected FacebookLogic _faceLogic;

    /** How old (in seconds) a signed request can be, and how far ahead Facebook's clock. */
    protected static final long MAX_REQUEST_AGE = 24 * 60 * 60, MAX_CLOCK_SKEW = 5 * 60;
}
