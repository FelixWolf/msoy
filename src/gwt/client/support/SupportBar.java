//
// $Id$

package client.support;

import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.TextBox;

import com.threerings.gwt.ui.EnterClickAdapter;
import com.threerings.gwt.ui.Widgets;

import com.threerings.sling.gwt.client.SlingContext;
import com.threerings.sling.gwt.client.SlingNav.Accounts;
import com.threerings.sling.gwt.client.SlingNav.Events;
import com.threerings.sling.gwt.client.SlingNav.FAQ;
import com.threerings.sling.gwt.client.SlingNav.Reports;
import com.threerings.sling.gwt.util.PageAddress;

/**
 * The toolbar for support staff. Unlike the one that comes with Sling it has nothing for logging
 * off and creating accounts, which the rest of our site takes care of.
 */
public class SupportBar extends FlowPanel
{
    public SupportBar (final SlingContext ctx)
    {
        setStyleName("supportBar");
        _ctx = ctx;

        final ListBox type = new ListBox();
        type.addItem(CSupport.msgs.searchName());
        type.addItem(CSupport.msgs.searchMemberId());
        type.addItem(CSupport.msgs.searchEmail());
        final TextBox query = Widgets.newTextBox("", 255, 16);
        EnterClickAdapter.bind(query, new ClickHandler() {
            public void onClick (ClickEvent event) {
                String text = query.getText().trim();
                if (text.length() > 0) {
                    ctx.navigate(Accounts.find(SEARCHES[type.getSelectedIndex()], text));
                }
            }
        });
        add(Widgets.newInlineLabel(CSupport.msgs.searchLabel(), "Label"));
        add(type);
        add(query);

        add(Widgets.newInlineLabel(CSupport.msgs.requestsLabel(), "Label"));
        addLink(CSupport.msgs.requestsOpen(), Events.quickSearchOpen());
        addLink(CSupport.msgs.requestsMine(), Events.quickSearchMy());
        addLink(CSupport.msgs.requestsAll(), Events.quickSearchAll());
        addLink(CSupport.msgs.requestsAdvanced(), Events.search());
        addLink(CSupport.msgs.faqLink(), FAQ.view());
        addLink(CSupport.msgs.reportsLink(), Reports.select());
    }

    protected void addLink (String label, PageAddress address)
    {
        add(_ctx.createLink(label, address));
    }

    protected SlingContext _ctx;

    /** The kinds of searches, in the order in which we list them. */
    protected static final Accounts.SearchBy[] SEARCHES = {
        Accounts.SearchBy.GAMENAME, Accounts.SearchBy.ACCOUNTNAME, Accounts.SearchBy.EMAIL };
}
