//
// $Id$

package com.threerings.msoy.web.tests;

import org.junit.Test;

import com.threerings.orth.data.MediaDescSize;

import com.threerings.msoy.data.all.HashMediaDesc;
import com.threerings.msoy.web.gwt.MessageUtil;

import static org.junit.Assert.*;

/**
 * Tests {@link MessageUtil}.
 */
public class MessageUtilUnitTest
{
    @Test public void testNameCantAddHTML ()
    {
        for (String name : new String[] {
                "x</box><img src=x onerror=alert(1)>",
                "x</box><img src=x onerror=alert(1)><box>\t\t0\t",
                "<img src=x onerror=alert(1)>" }) {
            String message = "before " + makeBox(name) + " after";
            assertFalse(message, message.contains("<img"));

            String html = MessageUtil.expandMessage(message);
            assertFalse(html, html.contains("<img src=x"));
            assertTrue(html, html.contains("&lt;img src=x onerror=alert(1)&gt;"));
            assertTrue(html, html.startsWith("before") && html.endsWith("after"));

            String edit = MessageUtil.preEditMessage(message);
            assertFalse(edit, edit.contains("<img"));
        }
    }

    @Test public void testNameIsEscapedOnce ()
    {
        assertTrue(MessageUtil.expandMessage(makeBox("Tom & \"Jerry\" &lt;3")).contains(
            "<div class='Name'>Tom &amp; &quot;Jerry&quot; &amp;lt;3</div>"));
    }

    @Test public void testOldMessage ()
    {
        // these were stored without escaping the name
        String message = makeBox("NAME").replace("NAME", "Tom & <b>Jerry");
        assertTrue(MessageUtil.expandMessage(message).contains(
            "<div class='Name'>Tom &amp; &lt;b&gt;Jerry</div>"));
    }

    protected static String makeBox (String name)
    {
        return MessageUtil.makeBox("world-s5", HashMediaDesc.stringToHMD(
            "0123456789abcdef0123456789abcdef01234567:20:0"), MediaDescSize.THUMBNAIL_SIZE, name);
    }
}
