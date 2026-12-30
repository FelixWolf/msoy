//
// $Id$

package com.threerings.msoy.money.tests;

import org.junit.Test;

import com.threerings.web.gwt.ServiceException;

import com.threerings.msoy.money.gwt.InsufficientFundsException;
import com.threerings.msoy.money.server.MoneyLogic;

import static org.junit.Assert.*;

/**
 * Tests parts of {@link MoneyLogic} that don't need a database.
 */
public class MoneyLogicUnitTest
{
    @Test public void testToCentibling ()
        throws ServiceException
    {
        assertEquals(100, MoneyLogic.toCentibling(1, 0));
        assertEquals(2147483600, MoneyLogic.toCentibling(21474836, 0));
    }

    @Test public void testOverflow ()
        throws ServiceException
    {
        // times 100, these are 0, 4 and a negative number if they're allowed to overflow
        for (int bling : new int[] { 1 << 30, 42949673, 21474837, Integer.MAX_VALUE }) {
            try {
                fail(bling + " became " + MoneyLogic.toCentibling(bling, 5));
            } catch (InsufficientFundsException ife) {
                assertEquals(5, ife.getBalance());
            }
        }
    }

    @Test public void testNotPositive ()
    {
        for (int bling : new int[] { 0, -1, -(1 << 30), Integer.MIN_VALUE }) {
            try {
                fail(bling + " became " + MoneyLogic.toCentibling(bling, 5));
            } catch (ServiceException se) {
                // expected
            }
        }
    }
}
