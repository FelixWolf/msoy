//
// $Id$

package com.threerings.msoy.server.util;

import java.io.Writer;

import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.VelocityEngine;
import org.apache.velocity.runtime.RuntimeConstants;
import org.apache.velocity.runtime.resource.loader.ClasspathResourceLoader;
import org.apache.velocity.util.introspection.SecureUberspector;

/**
 * Handles the expansion of our Velocity templates, which live in the classpath under
 * <code>rsrc/</code>.
 */
public class VelocityUtil
{
    /**
     * Expands the template with the supplied (classpath) path.
     *
     * @throws org.apache.velocity.exception.ResourceNotFoundException if there is no such
     * template.
     */
    public static void merge (String path, VelocityContext ctx, Writer out)
    {
        _engine.mergeTemplate(path, "UTF-8", ctx, out);
    }

    /** Parsed templates are cached by the engine, which is safe for use by multiple threads. */
    protected static final VelocityEngine _engine = new VelocityEngine();
    static {
        _engine.setProperty(RuntimeConstants.RESOURCE_LOADERS, "classpath");
        _engine.setProperty("resource.loader.classpath.class",
                            ClasspathResourceLoader.class.getName());
        _engine.setProperty("resource.loader.classpath.cache", true);
        _engine.setProperty(RuntimeConstants.VM_LIBRARY, "");
        // templates have no business getting at classes and class loaders
        _engine.setProperty(RuntimeConstants.UBERSPECT_CLASSNAME,
                            SecureUberspector.class.getName());
        // our templates were written for Velocity 1.x, stick to its rules
        _engine.setProperty(RuntimeConstants.SPACE_GOBBLING, "bc");
        _engine.setProperty(RuntimeConstants.CHECK_EMPTY_OBJECTS, false);
        _engine.setProperty(RuntimeConstants.PARSER_HYPHEN_ALLOWED, true);
        _engine.init();
    }
}
