//
// $Id$

package com.threerings.msoy.web.server;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.inject.Singleton;

import com.samskivert.servlet.util.CookieUtil;

import com.threerings.msoy.web.gwt.CookieNames;
import com.threerings.msoy.web.gwt.SiteTheme;

/**
 * Sends the browser to the stylesheet of the site theme chosen by the user.
 */
@Singleton
public class SiteThemeServlet extends HttpServlet
{
    @Override
    protected void doGet (HttpServletRequest req, HttpServletResponse rsp)
        throws ServletException, IOException
    {
        SiteTheme theme = SiteTheme.fromId(
            CookieUtil.getCookieValue(req, CookieNames.SITE_THEME));

        // the answer changes as soon as the user picks another theme
        rsp.setHeader("Cache-Control", "no-store");
        rsp.sendRedirect(theme.getStylesheetPath());
    }
}
