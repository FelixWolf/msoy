//
// $Id$

package com.threerings.msoy.server.tests;

import org.junit.Test;

import com.threerings.msoy.server.util.HTMLSanitizer;

import static org.junit.Assert.*;

/**
 * Makes sure that {@link HTMLSanitizer} likes our policy file and that it does its job.
 */
public class HTMLSanitizerUnitTest
{
    @Test public void testKeepsHarmless ()
    {
        assertContains("<b>bold</b>", "<b>bold</b>");
        assertContains("<i>it</i>", "<p>some <i>it</i></p>");
        assertContains("href=\"http://www.example.com/\"",
                       "<a href=\"http://www.example.com/\">hi</a>");
        assertContains("src=\"http://www.example.com/a.png\"",
                       "<img src=\"http://www.example.com/a.png\">");
        for (String url : new String[] { "#groups-d_12_3", "/#people-1", "index.html", "/a/b.png",
                                         "/x?a=1&amp;b=http://foo", "https://foo.example.com/" }) {
            assertContains("href=\"" + url + "\"", "<a href=\"" + url + "\">x</a>");
        }
    }

    @Test public void testRemovesHarmful ()
    {
        for (String html : new String[] {
                "<script>alert(1)</script>",
                "<img src=x onerror=alert(1)>",
                "<a href=\"javascript:alert(1)\">x</a>",
                "<a href=\"&#106;avascript:alert(1)\">x</a>",
                "<a href=\" javascript:alert(1)\">x</a>",
                "<a href=\"JavaScript:alert(1)\">x</a>",
                "<a href=\"data:text/html,alert(1)\">x</a>",
                "<img src=\"javascript:alert(1)\">",
                "<a href=\"java\tscript:alert(1)\">x</a>",
                "<svg onload=alert(1)>",
                "<svg><style><img src=x onerror=alert(1)></style></svg>",
                "<iframe src=\"javascript:alert(1)\"></iframe>",
                "<body onload=alert(1)>",
                "<div style=\"background: url(javascript:alert(1))\">x</div>",
                "<div style=\"width: expression(alert(1))\">x</div>",
                "<style>@import 'http://evil.example.com/alert.css';</style>",
                "<noscript><p title=\"</noscript><img src=x onerror=alert(1)>\">",
                "<b onmouseover=alert(1)>x</b>",
            }) {
            String clean = HTMLSanitizer.sanitize(html);
            // escaped text is fine, tags and attributes aren't
            assertFalse(html + " -> " + clean, clean.matches("(?s).*<[^>]*alert.*"));
            assertFalse(html + " -> " + clean, clean.matches("(?si).*<(script|svg|iframe|style).*"));
        }
    }

    protected static void assertContains (String expect, String html)
    {
        String clean = HTMLSanitizer.sanitize(html);
        assertTrue(html + " -> " + clean, clean.contains(expect));
    }
}
