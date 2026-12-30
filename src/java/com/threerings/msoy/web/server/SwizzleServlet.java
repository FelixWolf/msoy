//
// $Id$

package com.threerings.msoy.web.server;

import java.io.IOException;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.samskivert.util.StringUtil;

import com.threerings.msoy.server.ServerConfig;
import com.threerings.msoy.web.gwt.WebCreds;
import com.threerings.msoy.web.gwt.WebUserService;

/**
 * Swizzles a session token into a browser cookie to effect a logon from a Flash embed. URLs are of
 * the following form: /swizzle/SESSION_TOKEN/page_token_and_args
 */
public class SwizzleServlet extends HttpServlet
{
    /**
     * Configures the supplied response with an auth cookie.
     */
    public static void setCookie (HttpServletRequest req, HttpServletResponse rsp, String token)
    {
        // the token may have come straight from the URL, so ignore things that aren't tokens
        if (token != null && token.matches("[0-9A-Za-z_-]+")) {
            // this has to match what client.shell.PrivateCookie does; it's for this host only, as
            // others in our domain serve things that people uploaded
            rsp.addHeader("Set-Cookie", WebCreds.credsCookie() + "=" + token + "; Path=/; Max-Age=" +
                (WebUserService.SESSION_DAYS * 24*60*60) + "; SameSite=Lax" +
                (isSecure(req) ? "; Secure" : ""));
        }
    }

    /**
     * Returns true if the browser is using HTTPS, which ends at the proxy in front of us.
     */
    protected static boolean isSecure (HttpServletRequest req)
    {
        return req.isSecure() || "https".equalsIgnoreCase(req.getHeader("X-Forwarded-Proto")) ||
            ServerConfig.getServerURL().startsWith("https:");
    }

    @Override // from HttpServlet
    protected void doGet (HttpServletRequest req, HttpServletResponse rsp)
        throws IOException
    {
        String path = StringUtil.deNull(req.getPathInfo());
        String token = null;
        if (path.startsWith("/")) {
            int nextSlash = path.indexOf("/", 1);
            if (nextSlash == -1) {
                path = "";
            } else {
                token = path.substring(1, nextSlash);
                path = path.substring(nextSlash + 1);
            }
        }
        setCookie(req, rsp, token);
        rsp.sendRedirect("/#" + path);
    }
}
