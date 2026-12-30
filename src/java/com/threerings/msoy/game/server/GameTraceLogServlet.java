//
// $Id$

package com.threerings.msoy.game.server;

import java.io.IOException;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.inject.Inject;

import com.samskivert.io.StreamUtil;

import com.samskivert.servlet.util.CookieUtil;

import com.threerings.msoy.game.server.persist.GameInfoRecord;
import com.threerings.msoy.game.server.persist.GameTraceLogEnumerationRecord;
import com.threerings.msoy.game.server.persist.GameTraceLogRecord;
import com.threerings.msoy.game.server.persist.MsoyGameRepository;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.web.gwt.WebCreds;
import com.threerings.msoy.web.server.MemberHelper;

import static com.threerings.msoy.Log.log;

/**
 * Exports trace logs for server-side game components to the creator of the game and to support.
 */
public class GameTraceLogServlet extends HttpServlet
{
    @Override // from HttpServlet
    protected void doGet (HttpServletRequest req, HttpServletResponse rsp)
        throws IOException
    {
        try {
            // pull out session token from the request header
            String token = CookieUtil.getCookieValue(req, WebCreds.credsCookie());
            if (token == null) {
                rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            // make sure the user is authenticated, and pull out their record object
            MemberRecord member = _mhelper.getAuthedUser(token);
            if (member == null) {
                rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            String gameIdStr = req.getParameter("gameId");
            if (gameIdStr == null) {
                rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            int gameId;
            try {
                gameId = Integer.parseInt(gameIdStr);
            } catch (NumberFormatException nfe) {
                rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            // this is the same thing that GameServlet.loadGameLogs() requires
            GameInfoRecord grec = _mgameRepo.loadGame(gameId);
            if (grec == null) {
                rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (grec.creatorId != member.memberId && !member.isSupport()) {
                rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            // games can write anything they like to their logs, so don't let browsers guess
            rsp.setHeader("X-Content-Type-Options", "nosniff");

            String logIdStr = req.getParameter("logId");
            if (logIdStr == null) {
                enumerateLogs(rsp, gameId);
                return;
            }
            int logId;
            try {
                logId = Integer.parseInt(logIdStr);
                exportLog(rsp, logId, gameId);
            } catch (NumberFormatException nfe) {
                rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

        } catch (Exception e) {
            log.warning("Failed to export game trace log.", e);
            rsp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
    }

    protected void exportLog (HttpServletResponse rsp, int logId, int gameId)
        throws IOException
    {
        GameTraceLogRecord record = _mgameRepo.loadTraceLog(logId);
        if (record == null) {
            rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (record.gameId != gameId) {
            rsp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        rsp.setContentType("text/plain; charset=UTF-8");
        rsp.getWriter().println(record.logData);
        StreamUtil.close(rsp.getWriter());
    }

    protected void enumerateLogs (HttpServletResponse rsp, int gameId)
        throws IOException
    {
        rsp.setContentType("text/html");
        rsp.getOutputStream().println("Logs for game [id=" + gameId + "]: ");
        for (GameTraceLogEnumerationRecord record : _mgameRepo.enumerateTraceLogs(gameId)) {
            rsp.getOutputStream().print(
                "<a href='/gamelogs?gameId=" + gameId + "&logId=" + record.logId + "'>" +
                record.logId + "</a>&nbsp;");
        }
        StreamUtil.close(rsp.getOutputStream());
    }

    // our dependencies
    @Inject protected MemberHelper _mhelper;
    @Inject protected MsoyGameRepository _mgameRepo;
}
