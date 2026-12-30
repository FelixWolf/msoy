//
// $Id$

package com.threerings.msoy.game.tests;

import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.util.Collections;
import java.util.List;

import com.google.common.io.ByteStreams;

import org.eclipse.jetty.ee8.servlet.ServletContextHandler;
import org.eclipse.jetty.ee8.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.samskivert.depot.PersistenceContext;

import com.threerings.msoy.game.server.GameTraceLogServlet;
import com.threerings.msoy.game.server.persist.GameInfoRecord;
import com.threerings.msoy.game.server.persist.GameTraceLogEnumerationRecord;
import com.threerings.msoy.game.server.persist.GameTraceLogRecord;
import com.threerings.msoy.game.server.persist.MsoyGameRepository;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.web.gwt.WebCreds;
import com.threerings.msoy.web.server.MemberHelper;

import static org.junit.Assert.*;

/**
 * Makes sure that {@link GameTraceLogServlet} only shows logs to those who may see them.
 */
public class GameTraceLogServletUnitTest
{
    @Before public void setUp ()
        throws Exception
    {
        _server = new Server(new InetSocketAddress("127.0.0.1", 0));
        ServletContextHandler context =
            new ServletContextHandler(null, "/", ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new TestServlet()), "/gamelogs/*");
        _server.setHandler(context);
        _server.start();
    }

    @After public void tearDown ()
        throws Exception
    {
        _server.stop();
    }

    @Test public void testCreator ()
        throws Exception
    {
        HttpURLConnection conn = request("5", "gameId=7&logId=1");
        assertEquals(200, conn.getResponseCode());
        assertTrue(conn.getContentType().startsWith("text/plain"));
        assertEquals("nosniff", conn.getHeaderField("X-Content-Type-Options"));
        assertEquals(LOG, new String(
            ByteStreams.toByteArray(conn.getInputStream()), "UTF-8").trim());

        assertEquals(200, request("5", "gameId=7").getResponseCode());
        assertEquals(200, request("5", "gameId=-7").getResponseCode());
    }

    @Test public void testOthers ()
        throws Exception
    {
        assertEquals(403, request("2", "gameId=7&logId=1").getResponseCode());
        assertEquals(403, request("2", "gameId=7").getResponseCode());
        assertEquals(403, request("0", "gameId=7").getResponseCode());
        assertEquals(200, request("support", "gameId=7&logId=1").getResponseCode());
        // the creator of one game can't use it to get at the logs of others
        assertEquals(403, request("5", "gameId=7&logId=2").getResponseCode());
        assertEquals(404, request("5", "gameId=8").getResponseCode());
    }

    protected HttpURLConnection request (String token, String query)
        throws Exception
    {
        int port = ((ServerConnector)_server.getConnectors()[0]).getLocalPort();
        HttpURLConnection conn = (HttpURLConnection)new URL(
            "http://127.0.0.1:" + port + "/gamelogs/?" + query).openConnection();
        conn.setRequestProperty("Cookie", WebCreds.credsCookie() + "=" + token);
        return conn;
    }

    protected static class TestServlet extends GameTraceLogServlet
    {
        public TestServlet () {
            _mhelper = new MemberHelper() {
                @Override public MemberRecord getAuthedUser (String token) {
                    if ("0".equals(token)) {
                        return null;
                    }
                    MemberRecord mrec = new MemberRecord();
                    if ("support".equals(token)) {
                        mrec.memberId = 3;
                        mrec.setFlag(MemberRecord.Flag.SUPPORT, true);
                    } else {
                        mrec.memberId = Integer.parseInt(token);
                    }
                    return mrec;
                }
            };
            _mgameRepo = new MsoyGameRepository(new PersistenceContext()) {
                @Override public GameInfoRecord loadGame (int gameId) {
                    if (Math.abs(gameId) != 7) {
                        return null;
                    }
                    GameInfoRecord grec = new GameInfoRecord();
                    grec.gameId = 7;
                    grec.creatorId = 5;
                    return grec;
                }
                @Override public GameTraceLogRecord loadTraceLog (int logId) {
                    GameTraceLogRecord record = new GameTraceLogRecord();
                    record.gameId = (logId == 1) ? 7 : 8;
                    record.logData = LOG;
                    return record;
                }
                @Override public List<GameTraceLogEnumerationRecord> enumerateTraceLogs (
                    int gameId) {
                    return Collections.emptyList();
                }
            };
        }
    }

    protected Server _server;

    protected static final String LOG = "<script>alert(1)</script> \u2603";
}
