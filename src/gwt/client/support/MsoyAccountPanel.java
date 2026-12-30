//
// $Id$

package client.support;

import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.ChangeEvent;
import com.google.gwt.event.dom.client.ChangeHandler;
import com.google.gwt.user.client.ui.ListBox;

import com.threerings.sling.gwt.client.AccountPanel;
import com.threerings.sling.gwt.client.SlingContext;
import com.threerings.sling.web.data.Account;

import com.threerings.msoy.underwire.gwt.MsoyAccount;
import com.threerings.msoy.underwire.gwt.MsoyAccount.SocialStatus;
import com.threerings.msoy.underwire.gwt.SupportService;
import com.threerings.msoy.underwire.gwt.SupportServiceAsync;

import client.util.ClickCallback;

/**
 * Extends Sling's account panel to display additional msoy data.
 */
public class MsoyAccountPanel extends AccountPanel
{
    public MsoyAccountPanel (SlingContext ctx, Account account)
    {
        super(ctx, account);
    }

    @Override // from AccountPanel
    protected int addMoreControls (int row)
    {
        row = super.addMoreControls(row);

        // roles are changed on our admin pages and we don't use the other flags
        cell("flags", 2).text("");

        cell(row, 0).text(CSupport.msgs.adminSocialStatus()).styles("Label");
        final ListBox status = new ListBox();
        status.addItem(CSupport.msgs.adminSocialStatus0());
        status.addItem(CSupport.msgs.adminSocialStatus1());
        status.addItem(CSupport.msgs.adminSocialStatus2());
        final MsoyAccount account = (MsoyAccount)_account;
        if (account.status != null) {
            status.setSelectedIndex(account.status.ordinal());
        }
        cell(row++, 1).widget(status);
        new ClickCallback<Void>(status) {
            {
                // a click on the list doesn't tell us about changes made with the keyboard
                status.addChangeHandler(new ChangeHandler() {
                    public void onChange (ChangeEvent event) {
                        takeAction(false);
                    }
                });
            }
            @Override protected boolean callService () {
                _value = SocialStatus.values()[status.getSelectedIndex()];
                if (_value == account.status) {
                    return false;
                }
                _supportService.setSocialStatus(
                    Integer.valueOf(account.name.accountName), _value, this);
                return true;
            }
            @Override protected boolean gotResult (Void result) {
                account.status = _value;
                return true;
            }
            protected SocialStatus _value;
        };

        return row;
    }

    protected static final SupportServiceAsync _supportService = GWT.create(SupportService.class);
}
