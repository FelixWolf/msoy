//
// $Id$

package com.threerings.msoy.web.tests;

import java.io.ByteArrayInputStream;
import java.sql.Timestamp;
import java.util.Collections;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;

import org.w3c.dom.Document;

import com.threerings.msoy.fora.server.persist.ForumMessageRecord;
import com.threerings.msoy.fora.server.persist.ForumThreadRecord;
import com.threerings.msoy.group.data.all.Group;
import com.threerings.msoy.web.server.RSSServlet;

import static org.junit.Assert.*;

/**
 * Makes sure that nobody can add their own XML to the feeds of {@link RSSServlet}.
 */
public class RSSServletUnitTest extends RSSServlet
{
    @Test public void testEscaping ()
        throws Exception
    {
        String script = "</title><script xmlns=\"http://www.w3.org/1999/xhtml\">alert(1)</script>";

        Group group = new Group();
        group.groupId = 1;
        group.name = "A & B" + script;
        group.blurb = "blurb" + script;
        ForumThreadRecord thread = new ForumThreadRecord();
        thread.threadId = 2;
        thread.subject = "subject" + script;
        ForumMessageRecord message = new ForumMessageRecord();
        message.message = "message]]>" + script;
        message.created = new Timestamp(0L);

        Document doc = parse(generateRSS(
            group, Collections.singletonList(thread), Collections.singletonList(message), 1));
        assertEquals(0, doc.getElementsByTagName("script").getLength());
        assertEquals(group.name, doc.getElementsByTagName("title").item(0).getTextContent());
        assertEquals(thread.subject, doc.getElementsByTagName("title").item(1).getTextContent());
        assertEquals(group.blurb, doc.getElementsByTagName("description").item(0).getTextContent());
        assertEquals(message.message,
            doc.getElementsByTagName("description").item(1).getTextContent().trim());
    }

    protected static Document parse (String xml)
        throws Exception
    {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
            new ByteArrayInputStream(xml.getBytes("UTF-8")));
    }
}
