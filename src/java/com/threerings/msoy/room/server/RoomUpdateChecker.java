//
// $Id$

package com.threerings.msoy.room.server;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;

import com.threerings.presents.server.InvocationException;

import com.threerings.whirled.data.SceneUpdate;

import com.threerings.msoy.item.data.all.Item;
import com.threerings.msoy.item.data.all.ItemIdent;
import com.threerings.msoy.item.data.all.MsoyItemType;
import com.threerings.msoy.room.data.FurniData;
import com.threerings.msoy.room.data.FurniUpdate;
import com.threerings.msoy.room.data.MsoySceneModel;
import com.threerings.msoy.room.data.RoomCodes;
import com.threerings.msoy.room.data.SceneAttrsUpdate;

/**
 * Checks the updates that the managers of a room send us. That they may edit the room doesn't mean
 * that they may do so with other people's items, or give the room away.
 */
public class RoomUpdateChecker
{
    /**
     * Checks everything about an update that doesn't require loading an item.
     *
     * @return the item that the update adds to the room, for which {@link #checkItem} has to be
     * called before applying the update, or null if it doesn't add any.
     */
    public ItemIdent checkUpdate (MsoySceneModel model, SceneUpdate update)
        throws InvocationException
    {
        if (update instanceof SceneAttrsUpdate) {
            SceneAttrsUpdate up = (SceneAttrsUpdate)update;
            if (up.decor == null) {
                throw new InvocationException(RoomCodes.E_INTERNAL_ERROR);
            }
            boolean sameDecor = (model.decor != null) && (model.decor.itemId == up.decor.itemId);
            return (sameDecor || up.decor.itemId == 0) ?
                null : new ItemIdent(MsoyItemType.DECOR, up.decor.itemId);

        } else if (update instanceof FurniUpdate) {
            FurniData data = ((FurniUpdate)update).data;
            if (data == null || data.itemType == null) {
                throw new InvocationException(RoomCodes.E_INTERNAL_ERROR);
            }
            if (update instanceof FurniUpdate.Add) {
                // the default door isn't an item
                return (data.itemType == MsoyItemType.NOT_A_TYPE) ? null : data.getItemIdent();
            }

            // make sure they don't pass off another item as the one that's in the room
            FurniData current = findFurni(model, data.id);
            if (current == null) {
                throw new InvocationException(RoomCodes.E_INTERNAL_ERROR);
            }
            if (current.itemType != data.itemType || current.itemId != data.itemId) {
                throw new InvocationException(RoomCodes.E_ACCESS_DENIED);
            }
            return null;
        }

        // anything else, like a change of ownership, is for the server to decide
        throw new InvocationException(RoomCodes.E_ACCESS_DENIED);
    }

    /**
     * Checks whether a member may add an item to the room.
     */
    public void checkItem (int memberId, ItemIdent ident, Item item)
        throws InvocationException
    {
        if (item.ownerId == memberId) {
            return;
        }
        // managers can remove each other's items, so they have to be able to undo that
        if (_removed.containsEntry(memberId, ident) && !item.used.forAnything()) {
            return;
        }
        throw new InvocationException(RoomCodes.E_ACCESS_DENIED);
    }

    /**
     * Has to be called before applying an update, to remember which item it's going to remove.
     */
    public void noteUpdate (int memberId, MsoySceneModel model, SceneUpdate update)
    {
        if (update instanceof FurniUpdate.Remove) {
            FurniData data = ((FurniUpdate)update).data;
            if (data.itemType != MsoyItemType.NOT_A_TYPE) {
                _removed.put(memberId, data.getItemIdent());
            }

        } else if (update instanceof SceneAttrsUpdate) {
            int newId = ((SceneAttrsUpdate)update).decor.itemId;
            if (model.decor != null && model.decor.itemId != 0 && model.decor.itemId != newId) {
                _removed.put(memberId, new ItemIdent(MsoyItemType.DECOR, model.decor.itemId));
            }
        }
    }

    protected static FurniData findFurni (MsoySceneModel model, short id)
    {
        for (FurniData furni : model.furnis) {
            if (furni.id == id) {
                return furni;
            }
        }
        return null;
    }

    /** The items that each member removed since the room was loaded. */
    protected final SetMultimap<Integer, ItemIdent> _removed = HashMultimap.create();
}
