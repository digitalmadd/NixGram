/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences

import android.content.Context
import android.view.View
import com.exteragram.messenger.*
import com.exteragram.messenger.preferences.appearance.CustomFontPreferencesActivity
import com.exteragram.messenger.preferences.appearance.CustomSnowPreferencesActivity
import com.exteragram.messenger.preferences.components.HeaderSettingsCell
import com.exteragram.messenger.preferences.notifications.InAppNotificationsPreferencesActivity
import com.exteragram.messenger.tos.TosPreferencesActivity
import com.exteragram.messenger.utils.addIf
import com.exteragram.messenger.utils.ui.CustomFont
import org.telegram.messenger.BuildVars
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.LaunchActivity
import java.util.ArrayList

class SnowGramPreferencesActivity : BasePreferencesActivity() {

    enum class SnowGramItem {
        HEADER_CELL,
        FORCE_SNOW,
        CUSTOM_SNOW_SETTINGS,
        CUSTOM_FONT,
        IN_APP_NOTIFICATIONS,
        IN_APP_NOTIFICATION_SETTINGS,
        TOS_CATEGORY;

        val id: Int = ordinal + 1
    }

    private lateinit var headerSettingsCell: HeaderSettingsCell

    override fun getTitle(): String = getString(R.string.snowgramPreferences)
    override fun needHideTitle(): Boolean = true

    override fun createView(context: Context): View {
        headerSettingsCell = HeaderSettingsCell(context, true)
        return super.createView(context)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(headerSettingsCell, 198).setId(SnowGramItem.HEADER_CELL.id))

        items.add(UItem.asHeader(getString(R.string.Categories)))
        items.add(uCheck(SnowGramItem.FORCE_SNOW, getString(R.string.ForceSnow), forceSnow, subtext = getString(R.string.ForceSnowInfo), linkAlias = "snowgramForceSnow"))
        items.addIf(forceSnow, uButton(SnowGramItem.CUSTOM_SNOW_SETTINGS, getString(R.string.CustomSnowSettings), R.drawable.ic_snowflake, linkAlias = "snowgramCustomSnowSettings"))
        items.add(uButton(SnowGramItem.CUSTOM_FONT, getString(R.string.CustomFont), R.drawable.msg_text_outlined, subtext = CustomFont.getFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFontNotSelected), linkAlias = "customFont"))
        items.add(uCheck(SnowGramItem.IN_APP_NOTIFICATIONS, getString(R.string.InAppNotifications), inAppNotifications, linkAlias = "inAppNotifications"))
        items.addIf(inAppNotifications, uButton(SnowGramItem.IN_APP_NOTIFICATION_SETTINGS, getString(R.string.InAppNotificationSettings), R.drawable.msg2_notifications, linkAlias = "inAppNotificationSettings"))
        items.add(uButton(SnowGramItem.TOS_CATEGORY, getString(R.string.TosTitle), R.drawable.ic_tos_ghost, subtext = getString(R.string.TosAbout), linkAlias = "tos"))
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > SnowGramItem.entries.size) return
        when (SnowGramItem.entries[item.id - 1]) {
            SnowGramItem.FORCE_SNOW -> toggleBooleanSettingAndRefresh(item) { forceSnow = it }
            SnowGramItem.CUSTOM_SNOW_SETTINGS -> presentFragment(CustomSnowPreferencesActivity())
            SnowGramItem.CUSTOM_FONT -> presentFragment(CustomFontPreferencesActivity())
            SnowGramItem.IN_APP_NOTIFICATIONS -> toggleBooleanSettingAndRefresh(item) { inAppNotifications = it }
            SnowGramItem.IN_APP_NOTIFICATION_SETTINGS -> presentFragment(InAppNotificationsPreferencesActivity())
            SnowGramItem.TOS_CATEGORY -> presentFragment(TosPreferencesActivity())
            SnowGramItem.HEADER_CELL -> if (!BuildVars.PM_BUILD) (parentActivity as? LaunchActivity)?.checkAppUpdate(true)
        }
    }
}
