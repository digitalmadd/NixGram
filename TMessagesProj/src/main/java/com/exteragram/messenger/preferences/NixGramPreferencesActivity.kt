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
import com.exteragram.messenger.components.snowflake.SnowfallBackgroundView
import com.exteragram.messenger.nixbadges.NixBadgesController
import com.exteragram.messenger.nixbadges.NixSupportBannerCell
import com.exteragram.messenger.nixbadges.NixSupporterSheet
import com.exteragram.messenger.preferences.components.HeaderSettingsCell
import com.exteragram.messenger.preferences.nixgram.NixGramAppearancePreferencesActivity
import com.exteragram.messenger.preferences.nixgram.NixGramNotificationsPreferencesActivity
import com.exteragram.messenger.preferences.nixgram.NixGramPrivacyPreferencesActivity
import org.telegram.messenger.BuildVars
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.LaunchActivity
import java.util.ArrayList

class NixGramPreferencesActivity : BasePreferencesActivity(), NotificationCenter.NotificationCenterDelegate {

    enum class NixGramItem {
        APPEARANCE_CATEGORY,
        NOTIFICATIONS_CATEGORY,
        PRIVACY_CATEGORY,
        CHECK_UPDATES;

        val id: Int = ordinal + 1
    }

    private lateinit var headerSettingsCell: HeaderSettingsCell
    private lateinit var supporterBanner: NixSupportBannerCell
    private var snowfallView: SnowfallBackgroundView? = null

    override fun getTitle(): String = getString(R.string.nixgramPreferences)
    override fun needHideTitle(): Boolean = true

    override fun onFragmentCreate(): Boolean {
        NixBadgesController.ensureLoaded()
        notificationCenter.addObserver(this, NotificationCenter.updateInterfaces)
        return super.onFragmentCreate()
    }

    override fun onFragmentDestroy() {
        notificationCenter.removeObserver(this, NotificationCenter.updateInterfaces)
        super.onFragmentDestroy()
    }

    override fun didReceivedNotification(id: Int, account: Int, vararg args: Any?) {
        val mask = (args.getOrNull(0) as? Int) ?: 0
        if (id == NotificationCenter.updateInterfaces && mask and MessagesController.UPDATE_MASK_EMOJI_STATUS != 0) {
            if (::supporterBanner.isInitialized) {
                supporterBanner.update()
            }
        }
    }

    override fun createView(context: Context): View {
        headerSettingsCell = HeaderSettingsCell(context, true)
        supporterBanner = NixSupportBannerCell(
            context,
            resourceProvider,
            Runnable { NixSupporterSheet.show(this) }
        )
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
        if (::supporterBanner.isInitialized) {
            supporterBanner.update()
        }
        NixBadgesController.refresh()
    }

    override fun onPause() {
        snowfallView?.setPaused(true)
        super.onPause()
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        // The header is decoration only: tapping it must not run anything.
        items.add(UItem.asCustomShadow(headerSettingsCell, 256))
        items.add(UItem.asCustomShadow(supporterBanner, 144))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.Categories)))
        items.add(uButton(NixGramItem.APPEARANCE_CATEGORY, getString(R.string.Appearance), R.drawable.msg_theme, linkAlias = "nixgramAppearance"))
        items.add(uButton(NixGramItem.NOTIFICATIONS_CATEGORY, getString(R.string.Notifications), R.drawable.msg2_notifications, linkAlias = "nixgramNotifications"))
        items.add(uButton(NixGramItem.PRIVACY_CATEGORY, getString(R.string.PrivacyTitle), R.drawable.msg_secret, linkAlias = "nixgramPrivacy"))
        // Chats will join these rows with the first chat feature: glass messages,
        // text animation, reactions, mention-all, bulk deletion of own messages.
        items.add(UItem.asShadow())

        if (!BuildVars.PM_BUILD) {
            // Update checks live at the very bottom, away from the settings categories.
            items.add(UItem.asHeader(getString(R.string.LocalOther)))
            items.add(uButton(NixGramItem.CHECK_UPDATES, getString(R.string.PluginsPySdkCheckUpdates), R.drawable.msg_download_settings, linkAlias = "nixgramCheckUpdates"))
            items.add(UItem.asShadow())
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > NixGramItem.entries.size) return
        when (NixGramItem.entries[item.id - 1]) {
            NixGramItem.APPEARANCE_CATEGORY -> presentFragment(NixGramAppearancePreferencesActivity())
            NixGramItem.NOTIFICATIONS_CATEGORY -> presentFragment(NixGramNotificationsPreferencesActivity())
            NixGramItem.PRIVACY_CATEGORY -> presentFragment(NixGramPrivacyPreferencesActivity())
            NixGramItem.CHECK_UPDATES -> if (!BuildVars.PM_BUILD) (parentActivity as? LaunchActivity)?.checkAppUpdate(true)
        }
    }
}
