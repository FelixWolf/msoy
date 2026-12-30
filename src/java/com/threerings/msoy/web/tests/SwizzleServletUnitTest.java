//
// $Id$

package com.threerings.msoy.web.tests;

import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;

import org.eclipse.jetty.ee8.servlet.ServletContextHandler;
import org.eclipse.jetty.ee8.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.threerings.msoy.web.gwt.WebCreds;
import com.threerings.msoy.web.server.SwizzleServlet;

import static org.junit.Assert.*;

/**
 * Tests the session cookie of {@link SwizzleServlet}.
 */
public class SwizzleServletUnitTest
{
    @Before public void setUp ()
        throws Exception
    {
        _server = new Server(new InetSocketAddress("127.0.0.1", 0));
        ServletContextHandler context =
            new ServletContextHandler(null, "/", ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new SwizzleServlet()), "/swizzle/*");
        _server.setHandler(context);
        _server.start();
    }

    @After public void tearDown ()
        throws Exception
    {
        _server.stop();
    }

    @Test public void testCookie ()
        throws Exception
    {
        String cookie = request("token123", null);
        assertTrue(cookie, cookie.startsWith(WebCreds.credsCookie() + "=token123; Path=/; "));
        assertTrue(cookie, cookie.contains("; SameSite=Lax"));
        assertFalse(cookie, cookie.contains("Secure"));
        assertFalse(cookie, cookie.contains("Domain"));
        assertTrue(request("token123", "https").contains("; Secure"));
        assertNull(request("a%3Bb", null));
    }

    protected String request (String token, String proto)
        throws Exception
    {
        int port = ((ServerConnector)_server.getConnectors()[0]).getLocalPort();
        HttpURLConnection conn = (HttpURLConnection)new URL(
            "http://127.0.0.1:" + port + "/swizzle/" + token + "/world-s1").openConnection();
        conn.setInstanceFollowRedirects(false);
        if (proto != null) {
            conn.setRequestProperty("X-Forwarded-Proto", proto);
        }
        assertEquals(302, conn.getResponseCode());
        assertTrue(conn.getHeaderField("Location").endsWith("/#world-s1"));
        return conn.getHeaderField("Set-Cookie");
    }

    protected Server _server;
}
