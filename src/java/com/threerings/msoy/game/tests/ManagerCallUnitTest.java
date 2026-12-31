//
// $Id$

package com.threerings.msoy.game.tests;

import org.junit.Test;

import com.threerings.presents.data.ClientObject;

import com.threerings.msoy.avrg.server.AVRGameManager;
import com.threerings.msoy.game.server.ParlorGameManager;

import static org.junit.Assert.*;

/**
 * Tests which methods of our game managers can be called by clients.
 */
public class ManagerCallUnitTest
{
    @Test public void testParlorCalls ()
    {
        TestParlorManager mgr = new TestParlorManager();
        for (String method : new String[] {
                "playerReady", "occupantInRoom", "agentReady", "agentFailed", "agentTrace" }) {
            assertTrue(method, mgr.allows(method));
        }
        for (String method : new String[] { "shutdown", "endGame", "setWinners", "startGame" }) {
            assertFalse(method, mgr.allows(method));
        }
    }

    @Test public void testAVRGCalls ()
    {
        TestAVRGManager mgr = new TestAVRGManager();
        for (String method : new String[] { "agentReady", "agentFailed", "agentTrace" }) {
            assertTrue(method, mgr.allows(method));
        }
        for (String method : new String[] {
                "shutdown", "joinGame", "leaveGame", "roomSubscriptionComplete" }) {
            assertFalse(method, mgr.allows(method));
        }
    }

    // the managers aren't started, so these would throw exceptions if the calls got through
    @Test public void testRejectNonAgents ()
    {
        for (ClientObject caller : new ClientObject[] { new ClientObject(), null }) {
            TestParlorManager parlor = new TestParlorManager();
            parlor.agentReady(caller);
            parlor.agentFailed(caller);
            parlor.agentTrace(caller, new String[] { "test" });

            TestAVRGManager avrg = new TestAVRGManager();
            avrg.agentReady(caller);
            avrg.agentFailed(caller);
            avrg.agentTrace(caller, new String[] { "test" });
        }
    }

    protected static class TestParlorManager extends ParlorGameManager
    {
        public boolean allows (String method) {
            return allowManagerCall(method);
        }

        @Override public String where () {
            return "test";
        }
    }

    protected static class TestAVRGManager extends AVRGameManager
    {
        public boolean allows (String method) {
            return allowManagerCall(method);
        }

        @Override public String where () {
            return "test";
        }
    }
}
