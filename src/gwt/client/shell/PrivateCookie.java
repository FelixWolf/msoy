//
// $Id$

package client.shell;

import com.google.gwt.user.client.Window;

/**
 * Sets cookies whose contents are nobody else's business. They aren't sent along with requests that
 * other sites make to us, and if the page was loaded via HTTPS they're never sent without it. Use
 * CookieUtil to read and clear them.
 *
 * <p> These can't be HttpOnly: we have to be able to read the session token in order to pass it on
 * to the Flash client.
 */
public class PrivateCookie
{
    /**
     * Sets a cookie for just the current host.
     *
     * @param expires the number of days in which the cookie should expire.
     */
    public static void set (int expires, String name, String value)
    {
        doSet(name, value, expires, "https:".equals(Window.Location.getProtocol()));
    }

    protected static native void doSet (
        String name, String value, int expires, boolean secure) /*-{
        var date = new Date();
        date.setTime(date.getTime() + (expires*24*60*60*1000));
        $doc.cookie = name + "=" + escape(value) + "; path=/; expires=" + date.toUTCString() +
            "; SameSite=Lax" + (secure ? "; Secure" : "");
    }-*/;
}
