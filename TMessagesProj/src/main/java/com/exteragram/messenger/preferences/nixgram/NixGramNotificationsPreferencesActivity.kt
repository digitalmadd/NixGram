/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.preferences.nixgram

import android.view.View
import com.exteragram.messenger.inAppNotifications
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.notifications.InAppNotificationsPreferencesActivity
import com.exteragram.messenger.utils.addIf
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** In-app notification settings of NixGram. */
class NixGramNotificationsPreferencesActivity : BasePreferencesActivity() {

    enum class NotificationsItem {
        IN_APP_NOTIFICATIONS,
        IN_APP_NOTIFICATION_SETTINGS;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.Notifications)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.Notifications)))
        items.add(uCheck(NotificationsItem.IN_APP_NOTIFICATIONS, getString(R.string.InAppNotifications), inAppNotifications, linkAlias = "nixgramInAppNotifications"))
        items.addIf(inAppNotifications, uButton(NotificationsItem.IN_APP_NOTIFICATION_SETTINGS, getString(R.string.InAppNotificationSettings), R.drawable.msg2_notifications, linkAlias = "nixgramInAppNotificationSettings"))
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > NotificationsItem.entries.size) return
        when (NotificationsItem.entries[item.id - 1]) {
            NotificationsItem.IN_APP_NOTIFICATIONS -> toggleBooleanSettingAndRefresh(item) { inAppNotifications = it }
            NotificationsItem.IN_APP_NOTIFICATION_SETTINGS -> presentFragment(InAppNotificationsPreferencesActivity())
        }
    }
}
