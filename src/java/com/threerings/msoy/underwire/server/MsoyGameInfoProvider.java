//
// $Id$

package com.threerings.msoy.underwire.server;

import java.util.List;
import java.util.Set;

import com.google.common.base.Function;
import com.google.common.collect.Lists;
import com.google.common.collect.Multimap;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import com.threerings.sling.server.GameInfoProvider;
import com.threerings.sling.web.data.Account;

import com.threerings.msoy.data.all.MemberName;
import com.threerings.msoy.server.persist.MemberRecord;
import com.threerings.msoy.server.persist.MemberRepository;
import com.threerings.msoy.server.persist.MemberWarningRecord;
import com.threerings.msoy.underwire.gwt.MsoyAccount;

/**
 * Provides game-specific info for Whirled.
 */
@Singleton
public class MsoyGameInfoProvider implements GameInfoProvider
{
    @Override // from GameInfoProvider
    public void resolveGameNames (Set<String> names, Multimap<String, String> gameNames)
    {
        for (MemberName name : _memberRepo.loadMemberNames(names, TO_INT).values()) {
            gameNames.put(Integer.toString(name.getId()), name.toString());
        }
    }

    @Override // from GameInfoProvider
    public boolean isDeleted (String gameName)
    {
        return false;
    }

    @Override // from GameInfoProvider
    public List<String> lookupAccountNames (String gameName)
    {
        List<Integer> memberIds =
            _memberRepo.findMembersByExactDisplayName(gameName, LOOKUP_LIMIT);
        List<String> names = Lists.newArrayListWithCapacity(memberIds.size());
        for (Integer memberId : memberIds) {
            names.add(memberId.toString());
        }
        return names;
    }

    @Override // from GameInfoProvider
    public void populateAccount (Account account)
    {
        MemberRecord member = _memberRepo.loadMember(account.email);
        if (member != null) {
            account.firstSession = member.created.getTime();
            account.lastSession = member.lastSession.getTime();
            account.altName = member.permaName;
            // we don't use the tokens of the account for this
            account.set(Account.Flag.SUPPORT, member.isSet(MemberRecord.Flag.SUPPORT));
            account.set(Account.Flag.ADMIN, member.isAdmin());
            account.set(Account.Flag.MAINTAINER, member.isMaintainer());
            MsoyAccount.SocialStatus status;
            if (member.isTroublemaker()) {
                status = MsoyAccount.SocialStatus.TROUBLEMAKER;
            } else if (member.isGreeter()) {
                status = MsoyAccount.SocialStatus.GREETER;
            } else {
                status = MsoyAccount.SocialStatus.NORMAL;
            }
            ((MsoyAccount)account).status = status;
            MemberWarningRecord warning = _memberRepo.loadMemberWarningRecord(member.memberId);
            if (warning != null) {
                account.tempBan = warning.banExpires == null ?
                    null : warning.banExpires.getTime();
                account.warning = warning.warning;
            }
        }
    }

    // our dependencies
    @Inject protected MemberRepository _memberRepo;

    // maximum number of display names to return
    protected static final int LOOKUP_LIMIT = 50;

    protected static final Function<String,Integer> TO_INT = new Function<String,Integer>() {
        public Integer apply (String value) {
            try {
                return Integer.valueOf(value);
            } catch (NumberFormatException nfe) {
                return 0;
            }
        }
    };
}
