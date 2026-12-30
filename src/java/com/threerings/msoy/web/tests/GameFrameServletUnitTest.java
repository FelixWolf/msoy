//
// $Id$

package com.threerings.msoy.web.tests;

import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLEncoder;

import com.google.common.io.ByteStreams;

import org.eclipse.jetty.ee8.servlet.ServletContextHandler;
import org.eclipse.jetty.ee8.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.threerings.msoy.web.server.GameFrameServlet;

import static org.junit.Assert.*;

/**
 * Makes sure that {@link GameFrameServlet} doesn't put just anything into its page.
 */
public class GameFrameServletUnitTest
{
    @Before public void setUp ()
        throws Exception
    {
        _server = new Server(new InetSocketAddress("127.0.0.1", 0));
        ServletContextHandler context =
            new ServletContextHandler(null, "/", ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new GameFrameServlet()), "/gameframe/*");
        _server.setHandler(context);
        _server.start();
    }

    @After public void tearDown ()
        throws Exception
    {
        _server.stop();
    }

    @Test public void testNumbers ()
        throws Exception
    {
        HttpURLConnection conn = request("12345", "67890");
        assertEquals(200, conn.getResponseCode());
        assertTrue(conn.getContentType().startsWith("text/html"));
        assertEquals("nosniff", conn.getHeaderField("X-Content-Type-Options"));
        String page = new String(ByteStreams.toByteArray(conn.getInputStream()), "UTF-8");
        assertTrue(page, page.contains("gameId=12345&vec=e.whirled.games.12345&aff=67890'"));
    }

    @Test public void testScript ()
        throws Exception
    {
        String script = "'/><script>alert(1)</script>";
        assertEquals(400, request("1", script).getResponseCode());
        assertEquals(400, request(script, "1").getResponseCode());
        assertEquals(400, request("1", "").getResponseCode());
    }

    protected HttpURLConnection request (String gameId, String aff)
        throws Exception
    {
        int port = ((ServerConnector)_server.getConnectors()[0]).getLocalPort();
        return (HttpURLConnection)new URL("http://127.0.0.1:" + port + "/gameframe/?gameId=" +
            URLEncoder.encode(gameId, "UTF-8") + "&aff=" +
            URLEncoder.encode(aff, "UTF-8")).openConnection();
    }

    protected Server _server;
}
