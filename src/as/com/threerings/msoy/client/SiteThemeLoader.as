//
// $Id$

package com.threerings.msoy.client {

import flash.events.IEventDispatcher;

import mx.core.Application;
import mx.events.StyleEvent;
import mx.styles.StyleManager;

import com.threerings.util.Log;

/**
 * Applies the site theme chosen by the user, which the web client passes to us as a parameter.
 * Our own styles are those of the light theme. Those of others are in a separate SWF next to ours,
 * and override them.
 */
public class SiteThemeLoader
{
    /**
     * Loads the styles of the theme specified in our parameters, if there are any, and then calls
     * the supplied function. That happens even if they can't be loaded; it's better to have a light
     * client than none.
     */
    public static function load (app :Application, thenRun :Function) :void
    {
        if (MsoyParameters.get()["siteTheme"] != DARK) {
            thenRun();
            return;
        }

        // replace the last part of our own URL, leaving out any parameters
        const url :String = app.loaderInfo.url.replace(/[?#].*$/, "").replace(
            /[^\/]*$/, "world-client-dark.swf");
        var loader :IEventDispatcher = StyleManager.loadStyleDeclarations(url);
        loader.addEventListener(StyleEvent.COMPLETE, function (event :StyleEvent) :void {
            thenRun();
        });
        loader.addEventListener(StyleEvent.ERROR, function (event :StyleEvent) :void {
            Log.getLog(SiteThemeLoader).warning("Failed to load site theme", "url", url,
                "error", event.errorText);
            thenRun();
        });
    }

    /** The id of the dark theme, see SiteTheme.java. */
    protected static const DARK :String = "dark";
}
}
