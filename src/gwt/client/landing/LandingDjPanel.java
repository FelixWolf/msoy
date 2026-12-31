//
// $Id$

package client.landing;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.PushButton;
import com.google.gwt.user.client.ui.SimplePanel;

import com.threerings.msoy.web.gwt.Pages;

import client.shell.ShellMessages;
import client.ui.MsoyUI;
import client.ui.RegisterPanel;
import client.util.Link;

public class LandingDjPanel extends SimplePanel
{
    public LandingDjPanel (boolean light)
    {
        String scheme = light ? "light" : "dark";
        setStyleName("landingDj " + scheme);
        FlowPanel content = MsoyUI.createFlowPanel("Content");
        this.add(content);

        // logo
        content.add(MsoyUI.createImage("/images/landing/monsterave/logo_big_white.png", "Logo"));

        // sign up button, leads to a page that also lets existing users log on
        PushButton signup = MsoyUI.createButton(MsoyUI.MEDIUM_THIN, _cmsgs.headerSignup(),
            Link.createHandler(Pages.ACCOUNT, "create"));
        signup.addStyleName("Signup");
        content.add(MsoyUI.createHTML(_msgs.djFooter(), "Info"));
        content.add(signup);

        // text and copyright
        FlowPanel footer = MsoyUI.createFlowPanel("Footer");
        footer.add(LandingCopyright.addFinePrint(MsoyUI.createFlowPanel("Copyright")));
        content.add(footer);
    }

    protected FlowPanel _registerPlaceholder;
    protected RegisterPanel _register;

    protected static final LandingMessages _msgs = GWT.create(LandingMessages.class);
    protected static final ShellMessages _cmsgs = GWT.create(ShellMessages.class);
}
