//
// $Id$

package com.threerings.msoy.web.server;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import com.google.common.collect.Lists;
import com.google.common.io.ByteStreams;
import com.google.inject.Inject;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.server.MsoyAuthenticator;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;

import static com.threerings.msoy.Log.log;

/**
 * A servlet that provides an XML-RPC interface through which other software (e.g. a Mediawiki) can
 * authenticate our users. It supports just the two methods of {@link
 * com.threerings.user.OOOXmlRpcService}, both of which take and return simple types, so we handle
 * the protocol ourselves instead of relying on Apache XML-RPC which is unmaintained and has
 * unfixed vulnerabilities.
 */
public class OOOXmlRpcServlet extends HttpServlet
{
    @Override // from HttpServlet
    protected void doPost (HttpServletRequest req, HttpServletResponse rsp)
        throws IOException
    {
        String result;
        try {
            byte[] body = ByteStreams.toByteArray(
                ByteStreams.limit(req.getInputStream(), MAX_REQUEST_SIZE + 1));
            if (body.length > MAX_REQUEST_SIZE) {
                throw new Exception("Request too large");
            }
            Call call = parseCall(body);
            result = "<params><param><value><boolean>" + (invoke(call) ? 1 : 0) +
                "</boolean></value></param></params>";

        } catch (Exception e) {
            log.info("Rejecting XML-RPC request", "error", e);
            result = "<fault><value><struct>" +
                "<member><name>faultCode</name><value><i4>0</i4></value></member>" +
                "<member><name>faultString</name><value>Invalid request</value></member>" +
                "</struct></value></fault>";
        }

        byte[] data = ("<?xml version=\"1.0\" encoding=\"UTF-8\"?><methodResponse>" + result +
                       "</methodResponse>").getBytes(StandardCharsets.UTF_8);
        rsp.setContentType("text/xml");
        rsp.setContentLength(data.length);
        rsp.getOutputStream().write(data);
    }

    protected boolean invoke (Call call)
        throws Exception
    {
        if (call.args.size() != 2) {
            throw new Exception("Wrong number of arguments");
        }
        String username = call.args.get(0), password = call.args.get(1);
        if ("user.authUser".equals(call.method)) {
            return authUser(username, password);
        } else if ("user.authUserForWiki".equals(call.method)) {
            return authUserForWiki(username, password);
        } else {
            throw new Exception("No such method");
        }
    }

    protected boolean authUser (String username, String password)
        throws Exception
    {
        try {
            // this will throw an exception if anything is wrong
            _auth.authenticateSession(username, password);
            return true;
        } catch (ServiceException se) {
            return false;
        }
    }

    /**
     * To integrate with Mediawiki in some halfway decent fashion, we authenticate using
     * permaname rather than email address. Members that don't yet have a permaname set can't
     * log into Mediawiki.
     */
    protected boolean authUserForWiki (String username, String password)
        throws Exception
    {
        MemberRecord prec = _memberRepo.loadMemberByPermaname(username);
        return (prec != null) && authUser(prec.accountName, password);
    }

    /**
     * Parses an XML-RPC method call whose arguments are all strings.
     */
    public static Call parseCall (byte[] xml)
        throws Exception
    {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // without a DTD there are no entities, and thus nothing to read our files with
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(null); // the default one prints to stderr

        Element root = builder.parse(new ByteArrayInputStream(xml)).getDocumentElement();
        if (!"methodCall".equals(root.getTagName())) {
            throw new Exception("Not a method call");
        }
        Call call = new Call();
        call.method = getOnlyChild(root, "methodName").getTextContent().trim();
        NodeList params = root.getElementsByTagName("param");
        for (int ii = 0; ii < params.getLength(); ii++) {
            // this is either <value>foo</value> or <value><string>foo</string></value>
            call.args.add(getOnlyChild((Element)params.item(ii), "value").getTextContent());
        }
        return call;
    }

    protected static Element getOnlyChild (Element parent, String name)
        throws Exception
    {
        Element found = null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (name.equals(node.getNodeName())) {
                if (found != null) {
                    throw new Exception("Too many elements: " + name);
                }
                found = (Element)node;
            }
        }
        if (found == null) {
            throw new Exception("Missing element: " + name);
        }
        return found;
    }

    /** A parsed method call. */
    public static class Call
    {
        public String method;
        public List<String> args = Lists.newArrayList();
    }

    @Inject protected MemberRepository _memberRepo;
    @Inject protected MsoyAuthenticator _auth;

    protected static final int MAX_REQUEST_SIZE = 16 * 1024;
}
