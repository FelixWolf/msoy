//
// $Id$

package com.threerings.msoy.room.client {

import com.threerings.io.TypedArray;

import com.threerings.util.DelayUtil;
import com.threerings.util.Log;

import com.threerings.presents.client.ResultAdapter;

import com.threerings.msoy.item.client.ItemService;
import com.threerings.msoy.item.data.all.ItemIdent;
import com.threerings.msoy.world.client.WorldContext;

/**
 * Finds out which items are mature. Everything asked for during a frame is sent to the server
 * together, since a room full of furniture is typically set up all at once.
 */
public class MatureItems
{
    /**
     * Calls back with whether the specified item should be hidden from users who don't want to
     * see mature content, right away if we already know. If the server can't tell us, the answer
     * is yes, and we'll ask again the next time.
     *
     * @param callback a function that takes a Boolean.
     */
    public static function check (ctx :WorldContext, ident :ItemIdent, callback :Function) :void
    {
        // the avatar and decor viewers aren't connected, and only show the item being edited
        if (ctx.getClient() == null || !ctx.getClient().isLoggedOn()) {
            callback(false);
            return;
        }

        // requests from before we were disconnected are never going to be answered
        const session :int = ctx.getClient().getClientOid();
        if (session != _session) {
            _session = session;
            _waiting = {};
            _queue = [];
        }

        const key :String = ident.toString();
        if (key in _known) {
            callback(_known[key]);

        } else if (key in _waiting) {
            _waiting[key].push(callback);

        } else {
            _waiting[key] = [ callback ];
            _queue.push(ident);
            if (_queue.length == 1) {
                DelayUtil.delayFrame(sendQueue, [ ctx ]);
            }
        }
    }

    protected static function sendQueue (ctx :WorldContext) :void
    {
        const queue :Array = _queue;
        _queue = [];
        while (queue.length > 0) {
            send(ctx, queue.splice(0, MAX_PER_REQUEST));
        }
    }

    protected static function send (ctx :WorldContext, batch :Array /* of ItemIdent */) :void
    {
        const idents :TypedArray = TypedArray.create(ItemIdent);
        for each (var ident :ItemIdent in batch) {
            idents.push(ident);
        }

        const failed :Function = function (cause :String) :void {
            log.warning("Unable to check for mature items, hiding them", "count", batch.length,
                "cause", cause);
            answer(batch, batch, false);
        };
        try {
            (ctx.getClient().requireService(ItemService) as ItemService).getMatureItems(idents,
                new ResultAdapter(function (mature :Array) :void {
                    answer(batch, mature, true);
                }, failed));
        } catch (err :Error) {
            failed(err.message);
        }
    }

    protected static function answer (
        batch :Array /* of ItemIdent */, mature :Array /* of ItemIdent */, remember :Boolean) :void
    {
        const isMature :Object = {};
        for each (var found :ItemIdent in mature) {
            isMature[found.toString()] = true;
        }

        for each (var ident :ItemIdent in batch) {
            var key :String = ident.toString();
            var callbacks :Array = _waiting[key];
            delete _waiting[key];
            if (remember) {
                _known[key] = (key in isMature);
            }
            for each (var callback :Function in callbacks) {
                try {
                    callback(key in isMature);
                } catch (err :Error) {
                    log.warning("Error handling mature check", "item", key, err);
                }
            }
        }
    }

    protected static const log :Log = Log.getLog(MatureItems);

    /** The most items to ask about at once. Must match ItemService.MAX_MATURE_CHECK in Java. */
    protected static const MAX_PER_REQUEST :int = 100;

    /** Maps "type:id" to whether that item is mature. */
    protected static const _known :Object = {};

    /** Maps "type:id" to the callbacks waiting to hear about that item. */
    protected static var _waiting :Object = {};

    /** The client oid of the session that we're waiting for answers in. */
    protected static var _session :int;

    /** The items to include in the next request. */
    protected static var _queue :Array = [];
}
}
