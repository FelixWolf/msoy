//
// $Id: AppInserterServlet.java 18229 2009-10-01 18:19:09Z jamie $

package com.threerings.msoy.web.server;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import org.apache.velocity.VelocityContext;
import org.apache.velocity.exception.ResourceNotFoundException;

import com.samskivert.io.StreamUtil;
import com.samskivert.util.StringUtil;

import com.threerings.msoy.data.all.Theme;
import com.threerings.msoy.group.server.ThemeLogic;
import com.threerings.msoy.group.server.persist.ThemeRecord;
import com.threerings.msoy.group.server.persist.ThemeRepository;
import com.threerings.msoy.server.util.VelocityUtil;
import com.threerings.msoy.web.gwt.ArgNames;

import static com.threerings.msoy.Log.log;

@Singleton
public class ThemedTemplateServlet extends HttpServlet
{
    @Override
    protected void doGet (HttpServletRequest req, HttpServletResponse rsp)
        throws ServletException, IOException
    {
        String themeIdStr = req.getParameter(ArgNames.THEME);
        int themeId = (themeIdStr != null) ? Integer.parseInt(themeIdStr) : 0;
        ThemeRecord themeRec = (themeId != 0) ? _themeRepo.loadTheme(themeId) : null;

        Theme theme = (themeRec != null) ? themeRec.toTheme(null) : Theme.DEFAULT_THEME;

        Map<String, Object> configuration = ImmutableMap.<String, Object>builder()
            .put("logoUrl", theme.getLogo().getMediaPath())
            .put("fblogoUrl", theme.getFacebookLogo().getMediaPath())
            .put("navUrl", theme.getNavButton().getMediaPath())
            .put("navCol", cssColor(theme.navColor))
            .put("navSelUrl", theme.getNavSelButton().getMediaPath())
            .put("navSelCol", cssColor(theme.navSelColor))
            .put("statusLinksCol", cssColor(theme.statusLinksColor))
            .put("statusLevelsCol", cssColor(theme.statusLevelsColor))
            .put("backgroundColor", cssColor(theme.backgroundColor))
            .put("titleBackgroundColor", cssColor(theme.titleBackgroundColor))
            // the user's choice of site theme only applies outside of group themes
            .put("useSiteTheme", themeRec == null)
            .build();

        // templates need to be able to set variables (#foreach does), so give them a mutable copy
        VelocityContext ctx = new VelocityContext(Maps.newHashMap(configuration));

        try {
            PrintWriter pout = new PrintWriter(rsp.getOutputStream());
            // use the decoded and canonicalized path; the raw URI may contain anything
            String URI = req.getServletPath() + StringUtil.deNull(req.getPathInfo());
            rsp.setContentType(getServletContext().getMimeType(URI));
            VelocityUtil.merge("rsrc" + URI + ".tmpl", ctx, pout);
            StreamUtil.close(pout);

        } catch (ResourceNotFoundException rnfe) {
            rsp.sendError(HttpServletResponse.SC_NOT_FOUND);

        } catch (Exception ex) {
            log.warning("Failed to expand template", "uri", req.getRequestURI(), ex);
            rsp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    protected static String cssColor (int rgb)
    {
        String str = ("000000" + Integer.toHexString(rgb));
        return "#" + str.substring(str.length() - 6);
    }

    @Inject ThemeRepository _themeRepo;
    @Inject ThemeLogic _themeLogic;

}
