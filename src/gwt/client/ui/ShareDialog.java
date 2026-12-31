//
// $Id$

package client.ui;

import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.http.client.URL;
import com.google.gwt.user.client.Window;

import com.threerings.orth.data.MediaDesc;

import com.threerings.gwt.ui.SmartTable;

import com.threerings.msoy.data.all.DeploymentConfig;
import com.threerings.msoy.web.gwt.Args;
import com.threerings.msoy.web.gwt.Pages;

import client.shell.CShell;
import client.shell.ShellMessages;

/**
 * A wee dialog that pops up to allow the user to share whirled content on other
 * sites.
 */
public class ShareDialog extends BorderedDialog
{
    public static class Info
    {
        public Pages page;
        public Args args;
        public String what;
        public String title;
        public String descrip;
        public MediaDesc image;
    }

    public ShareDialog (Info info)
    {
        super(true); // autohide
        setHeaderTitle(_cmsgs.shareTitle(info.what));

        SmartTable panel = new SmartTable();
        panel.setCellPadding(20);

        String token = info.page.makeToken(info.args);
        String welcURL = URL.encodeComponent(DeploymentConfig.serverURL + "welcome/" +
            (CShell.isGuest() ? "0" : CShell.getMemberId()) + "/" + token);
        String eTitle = URL.encodeComponent(info.title);

        // facebook
        final String facebookURL = "http://www.facebook.com/sharer.php" +
            "?u=" + welcURL + "&t=" + eTitle;
        ClickHandler facebookListener = new ClickHandler() {
            public void onClick (ClickEvent event) {
                Window.open(facebookURL, "Whirled", "width=620,height=440");
            }
        };
        panel.setWidget(0, 0, MsoyUI.createButtonPair(
            MsoyUI.createActionImage(FACEBOOK_IMG, facebookListener),
            MsoyUI.createActionLabel(_cmsgs.shareFacebook(), facebookListener)));

        // myspace
        final String myspaceURL = "http://www.myspace.com/index.cfm?fuseaction=postto" +
            "&u=" + welcURL + "&t=" + eTitle + "&l=1" +
            // TODO: change this to the embed, and not the snapshot?
            "&c=" + URL.encodeComponent("<img src='" + info.image.getMediaPath() + "'>");
        ClickHandler myspaceListener = new ClickHandler() {
            public void onClick (ClickEvent event) {
                Window.open(myspaceURL, "Whirled", "width=1024,height=650");
            }
        };
        panel.setWidget(0, 1, MsoyUI.createButtonPair(
            MsoyUI.createActionImage(MYSPACE_IMG, myspaceListener),
            MsoyUI.createActionLabel(_cmsgs.shareMyspace(), myspaceListener)));

        setContents(panel);
    }

    protected static final ShellMessages _cmsgs = GWT.create(ShellMessages.class);
    protected static final String FACEBOOK_IMG = "/images/ui/share_facebook.png";
    protected static final String MYSPACE_IMG = "/images/ui/share_myspace.png";
}
