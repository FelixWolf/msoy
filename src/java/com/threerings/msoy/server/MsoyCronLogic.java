//
// $Id$

package com.threerings.msoy.server;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import com.samskivert.util.Invoker;
import com.samskivert.util.Lifecycle;

import com.threerings.presents.annotation.MainInvoker;

import com.threerings.cron.server.CronLogic;

/**
 * Runs our periodic jobs. The main invoker is only used to see whether it is time to run a job,
 * the jobs themselves run on their own threads.
 */
@Singleton
public class MsoyCronLogic extends CronLogic
{
    @Inject public MsoyCronLogic (Lifecycle cycle, @MainInvoker Invoker invoker)
    {
        super(cycle, invoker);
    }
}
