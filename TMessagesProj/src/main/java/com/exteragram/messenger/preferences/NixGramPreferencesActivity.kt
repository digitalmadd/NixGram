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
import android.widget.FrameLayout
import com.exteragram.messenger.*
import com.exteragram.messenger.components.snowflake.SnowfallBackgroundView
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
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.LaunchActivity
import java.util.ArrayList

class NixGramPreferencesActivity : BasePreferencesActivity() {

    enum class NixGramItem {
        FORCE_SNOW,
        CUSTOM_SNOW_SETTINGS,
        CUSTOM_FONT,
        IN_APP_NOTIFICATIONS,
        IN_APP_NOTIFICATION_SETTINGS,
        TOS_CATEGORY,
        CHECK_UPDATES;

        val id: Int = ordinal + 1
    }

    private lateinit var headerSettingsCell: HeaderSettingsCell
    private var snowfallView: SnowfallBackgroundView? = null

    override fun getTitle(): String = getString(R.string.nixgramPreferences)
    override fun needHideTitle(): Boolean = true

    override fun createView(context: Context): View {
        headerSettingsCell = HeaderSettingsCell(context, true)
        val view = super.createView(context)
        // Behind the list: the section cards keep the rows clean, so the flakes
        // are visible only on the page background. Not clickable: touches fall
        // through to the rows.
        snowfallView = SnowfallBackgroundView(context).also {
            (view as FrameLayout).addView(
                it,
                0,
                LayoutHelper.createFrameMatchParent()
            )
        }
        return view
    }

    override fun onResume() {
        super.onResume()
        snowfallView?.setPaused(false)
    }

    override fun onPause() {
        snowfallView?.setPaused(true)
        super.onPause()
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        // The header is decoration only: tapping it must not run anything.
        items.add(UItem.asCustomShadow(headerSettingsCell, 256))

        items.add(UItem.asHeader(getString(R.string.Categories)))
        items.add(uCheck(NixGramItem.FORCE_SNOW, getString(R.string.ForceSnow), forceSnow, subtext = getString(R.string.ForceSnowInfo), linkAlias = "nixgramForceSnow"))
        items.addIf(forceSnow, uButton(NixGramItem.CUSTOM_SNOW_SETTINGS, getString(R.string.CustomSnowSettings), R.drawable.ic_snowflake, linkAlias = "nixgramCustomSnowSettings"))
        items.add(uButton(NixGramItem.CUSTOM_FONT, getString(R.string.CustomFont), R.drawable.msg_text_outlined, subtext = CustomFont.getFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFontNotSelected), linkAlias = "customFont"))
        items.add(uCheck(NixGramItem.IN_APP_NOTIFICATIONS, getString(R.string.InAppNotifications), inAppNotifications, linkAlias = "inAppNotifications"))
        items.addIf(inAppNotifications, uButton(NixGramItem.IN_APP_NOTIFICATION_SETTINGS, getString(R.string.InAppNotificationSettings), R.drawable.msg2_notifications, linkAlias = "inAppNotificationSettings"))
        items.add(uButton(NixGramItem.TOS_CATEGORY, getString(R.string.TosTitle), R.drawable.ic_tos_ghost, subtext = getString(R.string.TosAbout), linkAlias = "tos"))
        items.add(UItem.asShadow())

        if (!BuildVars.PM_BUILD) {
            // Update checks live at the very bottom, away from the decorative header.
            items.add(uButton(NixGramItem.CHECK_UPDATES, getString(R.string.PluginsPySdkCheckUpdates), R.drawable.msg_download_settings, linkAlias = "nixgramCheckUpdates"))
            items.add(UItem.asShadow())
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > NixGramItem.entries.size) return
        when (NixGramItem.entries[item.id - 1]) {
            NixGramItem.FORCE_SNOW -> toggleBooleanSettingAndRefresh(item) { forceSnow = it }
            NixGramItem.CUSTOM_SNOW_SETTINGS -> presentFragment(CustomSnowPreferencesActivity())
            NixGramItem.CUSTOM_FONT -> presentFragment(CustomFontPreferencesActivity())
            NixGramItem.IN_APP_NOTIFICATIONS -> toggleBooleanSettingAndRefresh(item) { inAppNotifications = it }
            NixGramItem.IN_APP_NOTIFICATION_SETTINGS -> presentFragment(InAppNotificationsPreferencesActivity())
            NixGramItem.TOS_CATEGORY -> presentFragment(TosPreferencesActivity())
            NixGramItem.CHECK_UPDATES -> if (!BuildVars.PM_BUILD) (parentActivity as? LaunchActivity)?.checkAppUpdate(true)
        }
    }
}
