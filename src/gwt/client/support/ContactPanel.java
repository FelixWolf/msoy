//
// $Id$

package client.support;

import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.SimplePanel;

import com.threerings.sling.gwt.client.PetitionsPanel;
import com.threerings.sling.gwt.client.SlingContext;

/**
 * Allows members to submit support requests, and to read and reply to the ones they have.
 */
public class ContactPanel extends FlowPanel
{
    public ContactPanel (final SlingContext ctx)
    {
        setStyleName("contactPanel");

        final SimplePanel petitions = new SimplePanel();
        petitions.setWidget(new PetitionsPanel(ctx));
        add(petitions);
        add(new NewPetitionBox(ctx, new Command() {
            public void execute () {
                petitions.setWidget(new PetitionsPanel(ctx)); // this loads them anew
            }
        }));
    }
}
