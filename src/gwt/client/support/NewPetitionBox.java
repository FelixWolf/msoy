//
// $Id$

package client.support;

import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.event.dom.client.KeyPressEvent;
import com.google.gwt.event.dom.client.KeyPressHandler;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.rpc.AsyncCallback;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlexTable;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.HorizontalPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.TextArea;
import com.google.gwt.user.client.ui.TextBox;
import com.google.gwt.user.client.ui.VerticalPanel;

import com.threerings.sling.gwt.client.SlingContext;
import com.threerings.sling.gwt.client.SlingUtils;
import com.threerings.sling.web.data.Event;
import com.threerings.sling.web.data.UserPetition;

import com.threerings.msoy.web.gwt.Pages;

import client.ui.MsoyUI;
import client.util.Link;

/**
 * Displays an interface for submitting a new petition.
 */
public class NewPetitionBox extends FlowPanel
{
    /**
     * @param onSubmit executed after a petition was submitted.
     */
    public NewPetitionBox (SlingContext ctx, Command onSubmit)
    {
        _ctx = ctx;
        _onSubmit = onSubmit;

        add(MsoyUI.createLabel(CSupport.msgs.fileNewPetition(), "Title"));

        FlexTable create = new FlexTable();
        create.setStyleName("uRegisterPetition");

        int row = 0;
        create.setHTML(row, 0, CSupport.msgs.petitionPrehelp());
        create.getFlexCellFormatter().setColSpan(row++, 0, 2);
        create.setText(row, 0, CSupport.msgs.newPetitionHelp());
        create.getFlexCellFormatter().setColSpan(row++, 0, 2);

        KeyPressHandler clearer = new KeyPressHandler() {
            public void onKeyPress (KeyPressEvent event) {
                _status.setText("");
            }
        };

        HorizontalPanel email = new HorizontalPanel();
        email.add(new Label(CSupport.msgs.petitionEmail(_ctx.ainfo.email)));
        email.add(Link.create(CSupport.msgs.petitionUpdateEmail(), Pages.ACCOUNT, "edit"));
        create.setWidget(row, 0, email);
        create.getFlexCellFormatter().setColSpan(row++, 0, 2);

        create.setText(row, 0, CSupport.msgs.petitionMore());
        create.getFlexCellFormatter().setColSpan(row++, 0, 2);

        create.setText(row, 0, CSupport.msgs.supportArea());
        create.getFlexCellFormatter().setWordWrap(row, 0, false);
        _supportAreas = new ListBox();
        _supportAreas.addItem(CSupport.msgs.saTech());
        _supportAreas.addItem(CSupport.msgs.saBan());
        _supportAreas.addItem(CSupport.msgs.saBill());
        _supportAreas.addItem(CSupport.msgs.saOther());
        create.setWidget(row++, 1, _supportAreas);

        create.setText(row, 0, CSupport.msgs.petitionSubject());
        create.setWidget(row++, 1, _subject = new TextBox());
        // for some annoying reason textbox takes up more horizontal space than textarea
        _subject.setVisibleLength(VISIBLE_COLUMNS);
        _subject.setMaxLength(MAX_SUBJECT_LENGTH);
        _subject.addKeyPressHandler(clearer);

        create.setText(row, 0, CSupport.msgs.petitionMessage());
        create.setWidget(row++, 1, _message = new TextArea());
        _message.addKeyPressHandler(clearer);
        _message.setCharacterWidth(VISIBLE_COLUMNS);
        _message.setVisibleLines(VISIBLE_ROWS);

        create.setWidget(row, 1, new Button(CSupport.msgs.petitionSubmit(), new ClickHandler() {
            public void onClick (ClickEvent event) {
                submitPetition((Button)event.getSource());
            }
        }));
        create.getFlexCellFormatter().setAlignment(
            row++, 1, VerticalPanel.ALIGN_RIGHT, VerticalPanel.ALIGN_TOP);
        add(create);

        add(_status = new Label(""));
    }

    protected void submitPetition (final Button submitBtn)
    {
        String subject = _subject.getText().trim();
        if (subject.length() == 0) {
            _status.setText(CSupport.msgs.errMissingSubject());
            return;
        }

        String message = _message.getText().trim();
        if (message.length() == 0) {
            _status.setText(CSupport.msgs.errMissingMessage());
            return;
        }

        UserPetition petition = new UserPetition();
        petition.status = Event.Status.OPEN;
        petition.subject =
            "(" + _supportAreas.getItemText(_supportAreas.getSelectedIndex()) + ") " + subject;

        submitBtn.setEnabled(false);
        // the server knows our name
        _ctx.svc.registerPetition(petition, null, message, new AsyncCallback<Integer>() {
            public void onSuccess (Integer result) {
                clear();
                add(MsoyUI.createLabel(CSupport.msgs.submitSuccessTitle(), "Title"));
                add(MsoyUI.createLabel(CSupport.msgs.submitSuccessMsg(), null));
                _onSubmit.execute();
            }
            public void onFailure (Throwable cause) {
                submitBtn.setEnabled(true);
                _status.setText(SlingUtils.translateServerError(cause));
            }
        });
    }

    protected SlingContext _ctx;
    protected Command _onSubmit;

    protected ListBox _supportAreas;
    protected TextBox _subject;
    protected TextArea _message;
    protected Label _status;

    protected static final int MAX_SUBJECT_LENGTH = 180;
    protected static final int VISIBLE_COLUMNS = 60;
    protected static final int VISIBLE_ROWS = 4;
}
