//
// $Id$

package com.threerings.msoy.facebook.server;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.inject.Inject;

import com.samskivert.servlet.util.CookieUtil;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.data.all.DeploymentConfig;
import com.threerings.msoy.facebook.gwt.FacebookGame;
import com.threerings.msoy.facebook.server.FacebookLogic.SessionInfo;
import com.threerings.msoy.server.MsoyEventLogger;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.web.gwt.ArgNames.FBParam;
import com.threerings.msoy.web.gwt.ArgNames;
import com.threerings.msoy.web.gwt.ExternalSiteId;
import com.threerings.msoy.web.gwt.SharedNaviUtil;
import com.threerings.msoy.web.gwt.WebCreds;
import com.threerings.msoy.web.server.MemberHelper;
import com.threerings.msoy.web.server.MsoyHttpServer;

import static com.threerings.msoy.Log.log;

/**
 * Handles the submission of facebook invites sent from the facebook app.
 */
// FIXME(bruno): This needs to be upgraded to the Open Graph API
public class FacebookInviteServlet extends HttpServlet
{
    @Override // from HttpServlet
    protected void doGet (HttpServletRequest req, HttpServletResponse rsp)
        throws ServletException, IOException
    {
        try {
            IDCard card = getIds(req, rsp);
            if (card.memberId == 0) {
                return;
            }

            handleSubmission(req, rsp, card);

        } catch (Exception e) {
            log.warning("Failed to handle facebook invite.", e);
            rsp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
    }

    @Override
    protected void doPost (HttpServletRequest req, HttpServletResponse rsp)
        throws ServletException, IOException
    {
        IDCard card = getIds(req, rsp);
        if (card.memberId == 0) {
            return;
        }

        handleSubmission(req, rsp, card);
    }

    protected void handleSubmission (
        HttpServletRequest req, HttpServletResponse rsp, IDCard card)
        throws IOException
    {
        FacebookGame game = _fbLogic.parseGame(req);
        if (req.getPathInfo().equals("/ndone")) {
            // this was a portal invite, either to the app or a game challenge
            trackSentInvites(req, card, game);

            String canvas = _fbLogic.getCanvasUrl(ExternalSiteId.facebookApp(card.appId));
            if (game == null) {
                // head back to the facebook app main page
                MsoyHttpServer.sendTopRedirect(rsp, canvas);

            } else if (req.getParameter(FBParam.CHALLENGE.name) != null) {
                // head back to the app and do the final phase of the challenge flow
                MsoyHttpServer.sendTopRedirect(rsp, SharedNaviUtil.buildRequest(
                    SharedNaviUtil.buildRequest(canvas, game.getCanvasArgs()),
                    ArgNames.fbChallengeArgs()));

            } else {
                // head back to the app and just view the game
                MsoyHttpServer.sendTopRedirect(rsp,
                    SharedNaviUtil.buildRequest(canvas, game.getCanvasArgs()));
            }
        } else {
            rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    protected IDCard getIds (HttpServletRequest req, HttpServletResponse rsp)
        throws IOException
    {
        // pull out session token from the request header
        String token = CookieUtil.getCookieValue(req, WebCreds.credsCookie());
        if (token == null) {
            rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return INVALID;
        }

        // make sure the user is authenticated, and pull out their record object
        MemberRecord member = _mhelper.getAuthedUser(token);
        if (member == null) {
            rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return INVALID;
        }

        String appIdStr = req.getParameter(FBParam.APP_ID.name);
        if (appIdStr == null) {
            rsp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return INVALID;
        }
        int appId;
        try {
            appId = Integer.parseInt(appIdStr);
        } catch (NumberFormatException ex) {
            rsp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return INVALID;
        }
        SessionInfo sinf = null;
        try {
            sinf = _fbLogic.loadSessionInfo(ExternalSiteId.facebookApp(appId), member);
        } catch (ServiceException ex) {
        }
        return new IDCard(appId, member.memberId, sinf == null ? 0L : sinf.fbid);
    }

    protected void trackSentInvites (HttpServletRequest req, IDCard sender, FacebookGame game)
    {
        if (DeploymentConfig.devDeployment) {
            MsoyHttpServer.dumpParameters(req);
        }

        // http://wiki.developers.facebook.com/index.php/Fb:request-form#POST_Variables
        String[] ids = req.getParameterValues("ids[]");
        log.info("Facebook invite complete", "ids", ids, "method", req.getMethod());

        // null means they pressed skip (not all that relevant for a FB connect app)
        if (ids == null) {
            return;
        }

        // fire off to Kontagent
        _tracker.trackInviteSent(sender.appId, sender.facebookID,
            req.getParameter(ArgNames.FBParam.TRACKING.name), ids);

        // TODO: record requests to mochi games too
        int gameId = (game != null && game.type == FacebookGame.Type.WHIRLED) ? game.getIntId() : 0;

        // report an invite sent for each id
        for (String id : ids) {
            _logger.gameInviteSent(gameId, sender.memberId, id, "facebook");
        }
    }

    /**
     * Pair of ids that can parsed once at the beginning of a request and passed around.
     */
    protected static class IDCard
    {
        public int memberId;
        public long facebookID;
        public int appId;

        public IDCard (int appId, int memberId, long fbUID)
        {
            this.appId = appId;
            this.memberId = memberId;
            this.facebookID = fbUID;
        }
    }

    // dependencies
    @Inject protected FacebookLogic _fbLogic;
    @Inject protected KontagentLogic _tracker;
    @Inject protected MemberHelper _mhelper;
    @Inject protected MemberRepository _memberRepo;
    @Inject protected MsoyEventLogger _logger;

    /** ID pair returned when the required parameters are not found. */
    protected static final IDCard INVALID = new IDCard(0, 0, 0L);
}
