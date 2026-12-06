/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.nixbadges

import com.exteragram.messenger.api.dto.BadgeDTO
import com.exteragram.messenger.badges.BadgesController
import com.exteragram.messenger.components.supporter.SupporterEnterFrom
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme

/**
 * Display facade: NixGram badges take priority, exteraGram badges remain the
 * fallback. Only call sites that draw a badge go through this object; the eTG
 * profile cache and its supporter list stay untouched.
 */
object NixBadgeResolver {

    @JvmStatic
    fun getBadge(peer: TLObject?): BadgeDTO? {
        return NixBadgesController.getBadge(peer) ?: BadgesController.getBadge(peer)
    }

    @JvmStatic
    fun getSecondaryBadge(user: TLRPC.User?): BadgeDTO? {
        // Hide the eTG secondary badge only when a NixGram badge is actually
        // drawn. If no custom emoji is configured yet, eTG stays the fallback.
        if (user != null && NixBadgesController.getBadge(user.id) != null) {
            return null
        }
        return BadgesController.getSecondaryBadge(user)
    }

    @JvmStatic
    @JvmOverloads
    fun openProfileBadge(
        fragment: BaseFragment,
        user: TLRPC.User?,
        resourcesProvider: Theme.ResourcesProvider?,
        enterFrom: SupporterEnterFrom? = null
    ) {
        if (user != null && NixBadgesController.isSupporter(user.id)) {
            NixSupporterSheet.show(fragment, user)
            return
        }
        BadgesController.openProfileBadge(fragment, user, resourcesProvider, enterFrom)
    }
}
