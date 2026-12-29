//
// $Id$

package com.threerings.msoy.server.tests;

import java.io.File;
import java.io.StringWriter;

import org.apache.velocity.VelocityContext;
import org.junit.Test;

import com.threerings.msoy.server.util.VelocityUtil;

import static org.junit.Assert.*;

/**
 * Makes sure that all of our templates can be parsed and expanded.
 */
public class VelocityUtilUnitTest
{
    @Test public void testTemplates ()
        throws Exception
    {
        File root = new File(getClass().getClassLoader().getResource("rsrc/email").toURI());
        assertTrue(expandAll(root.getParentFile(), "rsrc") > 0);
    }

    protected int expandAll (File dir, String path)
    {
        int count = 0;
        for (File file : dir.listFiles()) {
            String name = path + "/" + file.getName();
            if (file.isDirectory()) {
                count += expandAll(file, name);
            } else if (name.endsWith(".tmpl")) {
                StringWriter out = new StringWriter();
                VelocityUtil.merge(name, new VelocityContext(), out);
                assertFalse(name, out.toString().trim().isEmpty());
                assertFalse(name, out.toString().contains("#if"));
                count++;
            }
        }
        return count;
    }
}
