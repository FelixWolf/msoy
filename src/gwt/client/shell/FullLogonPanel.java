//
// $Id$

package client.shell;

import com.google.gwt.core.client.GWT;

import client.shell.LogonPanel;
import client.ui.MsoyUI;

/**
 * The horizontal logon panel, with its own logon button.
 */
public class FullLogonPanel extends LogonPanel
{
    public FullLogonPanel ()
    {
        super(Mode.HORIZ, MsoyUI.createButton(MsoyUI.MEDIUM_THIN, _msgs.logonLogon(), null));
    }

    protected static final ShellMessages _msgs = GWT.create(ShellMessages.class);
}
