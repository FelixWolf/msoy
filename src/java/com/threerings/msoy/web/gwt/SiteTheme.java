//
// $Id$

package com.threerings.msoy.web.gwt;

/**
 * The looks a user can choose between for the website itself. Not to be confused with
 * {@link com.threerings.msoy.data.all.Theme}, which belongs to a group and applies to anyone who
 * enters one of its rooms. While a group's theme is active it overrides the header styling chosen
 * here.
 */
public enum SiteTheme
{
    /** The white look, used unless the user chooses otherwise. */
    LIGHT("light"),

    /** The black look with blue buttons, which Whirled had until October 2009. */
    DARK("dark");

    /** The theme used when none has been chosen. */
    public static final SiteTheme DEFAULT = LIGHT;

    /** Identifies this theme in the {@link CookieNames#SITE_THEME} cookie. */
    public final String id;

    /**
     * Returns the theme with the supplied id, or the default if it's null or not one we know.
     */
    public static SiteTheme fromId (String id)
    {
        for (SiteTheme theme : values()) {
            if (theme.id.equals(id)) {
                return theme;
            }
        }
        return DEFAULT;
    }

    /**
     * Returns the path of the stylesheet that defines this theme.
     */
    public String getStylesheetPath ()
    {
        return "/css/gwt-" + id + ".css";
    }

    SiteTheme (String id)
    {
        this.id = id;
    }
}
