//
// $Id$

package client.support;

import java.util.List;

import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.event.dom.client.HasClickHandlers;
import com.google.gwt.user.client.rpc.AsyncCallback;
import com.google.gwt.user.client.ui.Widget;

import com.google.common.collect.Lists;

import com.threerings.gwt.util.ServiceUtil;

import com.threerings.sling.gwt.client.AccountsSection;
import com.threerings.sling.gwt.client.EventsSection;
import com.threerings.sling.gwt.client.FAQSection;
import com.threerings.sling.gwt.client.ReportsSection;
import com.threerings.sling.gwt.client.SlingApp;
import com.threerings.sling.gwt.client.SlingContext;
import com.threerings.sling.gwt.client.SlingNav.Events;
import com.threerings.sling.gwt.client.SlingUtils;
import com.threerings.sling.gwt.util.Arguments;
import com.threerings.sling.gwt.util.AuthLevel;
import com.threerings.sling.gwt.util.PageAddress;
import com.threerings.sling.gwt.util.SectionId;
import com.threerings.sling.web.client.SlingService;
import com.threerings.sling.web.client.SlingServiceAsync;
import com.threerings.sling.web.data.Account;

import com.threerings.msoy.underwire.gwt.SupportService;
import com.threerings.msoy.web.gwt.Args;
import com.threerings.msoy.web.gwt.Pages;

import client.shell.CShell;
import client.shell.Page;
import client.ui.MsoyUI;
import client.util.Link;

/**
 * Displays the contact form for our members, and the Sling support system for support staff.
 */
public class SupportPage extends Page
{
    @Override // from Page
    public void onHistoryChanged (final Args args)
    {
        // tell them they need to register before they can do any support stuff
        if (!MsoyUI.requireRegistered()) {
            return;
        }

        if (_ctx.ainfo != null) {
            showPage(args);
            return;
        }

        _ctx.validateSession(new AsyncCallback<Void>() {
            public void onSuccess (Void result) {
                showPage(args);
            }
            public void onFailure (Throwable cause) {
                setContent(CSupport.msgs.supportTitle(), MsoyUI.createLabel(
                    SlingUtils.translateServerError(cause), "infoLabel"));
            }
        });
    }

    @Override
    public Pages getPageId ()
    {
        return Pages.SUPPORT;
    }

    protected void showPage (Args args)
    {
        String section = args.get(0, "");
        if (section.isEmpty()) {
            _showingApp = false;
            setContent(CSupport.msgs.contactTitle(), new ContactPanel(_ctx));
            return;
        }

        if (!_ctx.isSupport()) {
            _showingApp = false;
            setContent(CSupport.msgs.supportTitle(),
                       MsoyUI.createLabel(CSupport.msgs.lackPrivileges(), "infoLabel"));
            return;
        }

        if (!_showingApp) {
            _showingApp = true;
            setContent(CSupport.msgs.supportTitle(), _ctx.app.getMainPanel());
        }
        _token = args.toToken();
        _ctx.app.openPage(section.equals("admin") ? Events.quickSearchOpen() : toAddress(args));
    }

    /**
     * Converts the arguments of our page to a page of Sling: the first is the section and the
     * others are passed on to it.
     */
    protected static PageAddress toAddress (Args args)
    {
        List<String> values = Lists.newArrayList();
        for (int ii = 1; ii < args.getArgCount(); ii++) {
            values.add(args.get(ii, ""));
        }
        return new PageAddress(new SectionId(args.get(0, "")), new Arguments(values));
    }

    /**
     * Does the inverse of {@link #toAddress}.
     */
    protected static Args toArgs (PageAddress address)
    {
        return Args.compose(address.sectionId, address.arguments.values);
    }

    @Override // from Page
    protected void initContext ()
    {
        super.initContext();

        // initialize our MSOY context
        CSupport.msgs = (SupportMessages)GWT.create(SupportMessages.class);

        // create our Sling context
        _ctx = new MsoyContext();
        _ctx.svc = (SlingServiceAsync)ServiceUtil.bind(
            GWT.create(SlingService.class), SupportService.ENTRY_POINT);
        _ctx.supportPrefix = "";
        SlingApp<SlingContext> app = new SlingApp<SlingContext>(_ctx) {
            @Override protected Widget createToolbar (AuthLevel level, String username) {
                return new SupportBar(_ctx);
            }
        };
        app.registerSection(new AccountsSection<SlingContext>() {
            @Override protected Widget createAccountPanel (SlingContext ctx, Account account) {
                return new MsoyAccountPanel(ctx, account);
            }
        });
        app.registerSection(new EventsSection<SlingContext>());
        app.registerSection(new FAQSection<SlingContext>());
        app.registerSection(new ReportsSection<SlingContext>());
        _ctx.app = app;
    }

    /**
     * Has the top-level frame take care of all navigation, which then tells us to show the page.
     */
    protected class MsoyContext extends SlingContext
    {
        @Override public void navigate (PageAddress address) {
            if (!refresh(address)) {
                Link.go(Pages.SUPPORT, toArgs(address));
            }
        }

        @Override public Widget createLink (String label, final PageAddress address) {
            // Sling counts on its links being block elements, like those of GWT
            Widget link = Link.createBlock(label, null, Pages.SUPPORT, toArgs(address));
            if (link instanceof HasClickHandlers) {
                ((HasClickHandlers)link).addClickHandler(new ClickHandler() {
                    public void onClick (ClickEvent event) {
                        refresh(address);
                    }
                });
            }
            return link;
        }

        @Override protected Frame makeDefaultFrame () {
            return new Frame() {
                public String md5hex (String text) {
                    return CShell.frame.md5hex(text);
                }
                public String toToken (PageAddress page) {
                    return Link.createToken(Pages.SUPPORT, toArgs(page));
                }
                public void navigatedTo (PageAddress page) {
                    // the frame already knows, as that's where we got the page from
                }
            };
        }

        /**
         * The frame ignores links to the current page, so we have to reload that ourselves.
         */
        protected boolean refresh (PageAddress address) {
            if (!toArgs(address).toToken().equals(_token)) {
                return false;
            }
            app.openPage(address);
            return true;
        }
    }

    protected SlingContext _ctx;

    /** Whether Sling is what we're currently showing, and the arguments of its current page. */
    protected boolean _showingApp;
    protected String _token;
}
