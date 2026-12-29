//
// $Id$

package com.threerings.msoy.web.server;

import java.io.IOException;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.inject.Inject;

import com.samskivert.servlet.util.CookieUtil;

import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.web.gwt.WebCreds;

/**
 * Rejects requests that aren't made by a logged in member of the support team.
 */
public class SupportOnlyFilter
    implements Filter
{
    // from interface Filter
    public void init (FilterConfig config)
    {
    }

    // from interface Filter
    public void doFilter (ServletRequest req, ServletResponse rsp, FilterChain chain)
        throws IOException, ServletException
    {
        if (isSupport((HttpServletRequest)req)) {
            chain.doFilter(req, rsp);
        } else {
            ((HttpServletResponse)rsp).sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    // from interface Filter
    public void destroy ()
    {
    }

    /**
     * Returns true if the request was made by a logged in member of the support team.
     */
    public boolean isSupport (HttpServletRequest req)
    {
        String token = CookieUtil.getCookieValue(req, WebCreds.credsCookie());
        MemberRecord member = (token == null) ? null : _mhelper.getAuthedUser(token);
        return (member != null) && member.isSupport();
    }

    @Inject protected MemberHelper _mhelper;
}
