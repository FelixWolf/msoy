//
// $Id$

package com.threerings.msoy.room.tests;

import org.junit.Before;
import org.junit.Test;

import com.threerings.presents.server.InvocationException;

import com.threerings.whirled.data.SceneUpdate;

import com.threerings.msoy.item.data.all.Decor;
import com.threerings.msoy.item.data.all.Furniture;
import com.threerings.msoy.item.data.all.Item;
import com.threerings.msoy.item.data.all.ItemIdent;
import com.threerings.msoy.item.data.all.MsoyItemType;
import com.threerings.msoy.room.data.FurniData;
import com.threerings.msoy.room.data.FurniUpdate;
import com.threerings.msoy.room.data.MsoySceneModel;
import com.threerings.msoy.room.data.SceneAttrsUpdate;
import com.threerings.msoy.room.data.SceneOwnershipUpdate;
import com.threerings.msoy.room.server.RoomUpdateChecker;

import static org.junit.Assert.*;

/**
 * Tests {@link RoomUpdateChecker}.
 */
public class RoomUpdateCheckerUnitTest
{
    @Before public void setUp ()
    {
        _model = new MsoySceneModel();
        _model.decor = decor(10);
        _model.addFurni(furni(1, MsoyItemType.FURNITURE, 100));
    }

    @Test public void testOwnership ()
    {
        assertDenied(new SceneOwnershipUpdate());
        assertDenied(new SceneUpdate());
        assertDenied(null);
    }

    @Test public void testAddFurni ()
        throws Exception
    {
        SceneUpdate add = update(new FurniUpdate.Add(), furni(2, MsoyItemType.FURNITURE, 200));
        ItemIdent ident = _checker.checkUpdate(_model, add);
        assertEquals(new ItemIdent(MsoyItemType.FURNITURE, 200), ident);
        assertTrue(mayAdd(OWNER, ident, item(OWNER, Item.UsedAs.NOTHING)));
        assertFalse(mayAdd(OTHER, ident, item(OWNER, Item.UsedAs.NOTHING)));

        // the default door
        assertNull(_checker.checkUpdate(_model,
            update(new FurniUpdate.Add(), furni(3, MsoyItemType.NOT_A_TYPE, 0))));
    }

    @Test public void testChangeAndRemoveFurni ()
        throws Exception
    {
        for (int ii = 0; ii < 2; ii++) {
            boolean change = (ii == 0);
            assertNull(_checker.checkUpdate(_model,
                update(create(change), furni(1, MsoyItemType.FURNITURE, 100))));
            assertDenied(update(create(change), furni(1, MsoyItemType.FURNITURE, 101)));
            assertDenied(update(create(change), furni(1, MsoyItemType.TOY, 100)));
            assertDenied(update(create(change), furni(2, MsoyItemType.FURNITURE, 100)));
            assertDenied(update(create(change), null));
        }
    }

    @Test public void testUndoRemoval ()
        throws Exception
    {
        FurniData furni = furni(1, MsoyItemType.FURNITURE, 100);
        ItemIdent ident = furni.getItemIdent();
        _checker.noteUpdate(OTHER, _model, update(new FurniUpdate.Remove(), furni));
        assertTrue(mayAdd(OTHER, ident, item(OWNER, Item.UsedAs.NOTHING)));
        // unless its owner used it elsewhere in the meantime
        assertFalse(mayAdd(OTHER, ident, item(OWNER, Item.UsedAs.FURNITURE)));
        // and it's only for the one who removed it
        assertFalse(mayAdd(THIRD, ident, item(OWNER, Item.UsedAs.NOTHING)));
    }

    @Test public void testDecor ()
        throws Exception
    {
        assertNull(_checker.checkUpdate(_model, attrs(decor(10))));
        assertNull(_checker.checkUpdate(_model, attrs(decor(0))));
        assertDenied(attrs(null));

        ItemIdent old = new ItemIdent(MsoyItemType.DECOR, 10);
        assertEquals(new ItemIdent(MsoyItemType.DECOR, 11),
            _checker.checkUpdate(_model, attrs(decor(11))));
        assertFalse(mayAdd(OTHER, old, item(OWNER, Item.UsedAs.NOTHING)));
        _checker.noteUpdate(OTHER, _model, attrs(decor(11)));
        assertTrue(mayAdd(OTHER, old, item(OWNER, Item.UsedAs.NOTHING)));
    }

    protected void assertDenied (SceneUpdate update)
    {
        try {
            _checker.checkUpdate(_model, update);
            fail("Allowed " + update);
        } catch (InvocationException ie) {
            // expected
        }
    }

    protected boolean mayAdd (int memberId, ItemIdent ident, Item item)
    {
        try {
            _checker.checkItem(memberId, ident, item);
            return true;
        } catch (InvocationException ie) {
            return false;
        }
    }

    protected static FurniUpdate create (boolean change)
    {
        return change ? new FurniUpdate.Change() : new FurniUpdate.Remove();
    }

    protected static FurniUpdate update (FurniUpdate update, FurniData data)
    {
        update.data = data;
        return update;
    }

    protected static SceneAttrsUpdate attrs (Decor decor)
    {
        SceneAttrsUpdate update = new SceneAttrsUpdate();
        update.decor = decor;
        return update;
    }

    protected static FurniData furni (int id, MsoyItemType type, int itemId)
    {
        FurniData furni = new FurniData();
        furni.id = (short)id;
        furni.itemType = type;
        furni.itemId = itemId;
        return furni;
    }

    protected static Decor decor (int itemId)
    {
        Decor decor = new Decor();
        decor.itemId = itemId;
        return decor;
    }

    protected static Item item (int ownerId, Item.UsedAs used)
    {
        Item item = new Furniture();
        item.ownerId = ownerId;
        item.used = used;
        return item;
    }

    protected MsoySceneModel _model;
    protected RoomUpdateChecker _checker = new RoomUpdateChecker();

    protected static final int OWNER = 1, OTHER = 2, THIRD = 3;
}
