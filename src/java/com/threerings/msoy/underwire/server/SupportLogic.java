//
// $Id$

package com.threerings.msoy.underwire.server;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import com.samskivert.util.Invoker;
import com.samskivert.util.StringUtil;

import com.threerings.presents.annotation.BlockingThread;
import com.threerings.presents.annotation.MainInvoker;

import com.threerings.sling.server.persist.EventRecord;
import com.threerings.sling.server.persist.SlingRepository;
import com.threerings.sling.web.data.Event;
import com.threerings.user.OOOUser;

import com.threerings.msoy.data.all.MemberName;
import com.threerings.msoy.item.server.persist.ItemRecord;
import com.threerings.msoy.person.server.persist.ProfileRecord;
import com.threerings.msoy.person.server.persist.ProfileRepository;
import com.threerings.msoy.server.MemberLocator;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.web.gwt.Pages;

import static com.threerings.msoy.Log.log;

/**
 * Handles generating events for the Sling support system.
 */
@Singleton @BlockingThread
public class SupportLogic
{
    /**
     * Adds an auto-ban event record to the user.
     */
    public void reportAutoBan (OOOUser user, String reason)
    {
        MemberName name = _memberRepo.loadMemberName(user.email);
        EventRecord event = new EventRecord();
        event.source = Integer.toString(name.getId());
        event.sourceHandle = name.toString();
        event.chatHistory = "";
        event.type = Event.Type.SUPPORT_ACTION;
        event.setStatus(Event.Status.RESOLVED_CLOSED);
        event.subject = reason;
        _slingRepo.insertEvent(event);
    }

    /**
     * Adds a complaint record to the underwire event queue.
     */
    public void addComplaint (EventRecord event, int targetId)
    {
        // load the target information if necessary
        if (event.target == null) {
            MemberName targetName = _memberRepo.loadMemberName(targetId);
            if (targetName == null) {
                event.targetHandle = "Guest";
            } else {
                event.targetHandle = targetName.toString();
                event.target = Integer.toString(targetName.getId());
            }
        }

        // add the event to the repository
        _slingRepo.insertEvent(event);
    }

    public void addProfileComplaint (MemberName source, int targetId, String description)
    {
        EventRecord event = new EventRecord();
        event.source = Integer.toString(source.getId());
        event.sourceHandle = source.toString();
        event.type = Event.Type.COMPLAINT;
        event.setStatus(Event.Status.OPEN);
        event.subject = description;

        // Include their current status in the report
        ProfileRecord profile = _profileRepo.loadProfile(targetId);
        event.chatHistory = "Profile status: \"" + profile.headline + "\"";

        addComplaint(event, targetId);
    }

    /**
     * Adds a message complaint to the event queue.
     */
    public void addMessageComplaint (MemberName source, int targetId, String message,
                                     String subject, String link)
    {
        final EventRecord event = new EventRecord();
        event.source = Integer.toString(source.getId());
        event.sourceHandle = source.toString();
        event.type = Event.Type.COMPLAINT;
        event.setStatus(Event.Status.OPEN);
        event.subject = subject;
        event.link = link;
        event.chatHistory = message.replaceAll("<br/>", "");
        event.target = Integer.toString(targetId);
        MemberName target = _memberRepo.loadMemberName(targetId);
        if (target == null) {
            log.warning("Unable to locate target of complaint [event=" + event +
                    ", targetId=" + targetId+ "].");
        } else {
            event.targetHandle = target.toString();
        }
        _slingRepo.insertEvent(event);
    }

    /**
     * Insert a note on a member's support record.
     * @param source the filer of the note
     * @param targetId the id of the member being noted
     * @param subj non-null subject of the note
     * @param note optional text of the note
     * @param link optional link to material pertaining to the note
     */
    public void addNote (MemberName source, int targetId, String subj, String note, String link)
    {
        EventRecord event = new EventRecord();
        event.source = String.valueOf(source.getId());
        event.sourceHandle = source.toString();
        event.type = Event.Type.NOTE;
        event.setStatus(Event.Status.RESOLVED_CLOSED);
        event.subject = subj;
        event.link = link;
        event.target = String.valueOf(targetId);
        event.chatHistory = StringUtil.deNull(note);
        MemberName target = _memberRepo.loadMemberName(targetId);
        if (target == null) {
            log.warning("Unable to locate target of note", "event", event, "targetId", targetId);
        } else {
            event.targetHandle = target.toString();
        }
        _slingRepo.insertEvent(event);
    }

    /**
     * Adds an automated duplicate item report to the queue.
     */
    public void addTheftReport (MemberName thief, ItemRecord newItem, ItemRecord existingItem)
    {
        EventRecord event = new EventRecord();
        event.source = "";
        event.target = String.valueOf(thief.getId());
        event.targetHandle = thief.toString();
        event.type = Event.Type.COMPLAINT;
        event.setStatus(Event.Status.OPEN);
        event.subject = "[auto] Duplicate item";
        event.link = Pages.STUFF.makeURL("d", newItem.getType(), newItem.itemId);
        event.chatHistory = "This item appears to conflict with '" + existingItem.name + "': " +
            Pages.STUFF.makeURL("d", existingItem.getType(), existingItem.itemId);
        _slingRepo.insertEvent(event);
    }

    @Inject protected @MainInvoker Invoker _invoker;
    @Inject protected MemberLocator _locator;
    @Inject protected MemberRepository _memberRepo;
    @Inject protected ProfileRepository _profileRepo;
    @Inject protected SlingRepository _slingRepo;
}
