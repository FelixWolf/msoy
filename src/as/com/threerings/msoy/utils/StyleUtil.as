//
// $Id$

package com.threerings.msoy.utils {

import mx.styles.CSSStyleDeclaration;
import mx.styles.StyleManager;

/**
 * Lets code use colors defined in our style sheets, so that site themes can change them.
 */
public class StyleUtil
{
    /**
     * Returns a color from the declaration with the supplied selector, or black if there is none.
     */
    public static function getColor (selector :String, name :String) :uint
    {
        var style :CSSStyleDeclaration = StyleManager.getStyleDeclaration(selector);
        return (style == null) ? 0x000000 : uint(style.getStyle(name));
    }
}
}
