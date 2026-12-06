/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.preferences.nixgram

import android.view.View
import com.exteragram.messenger.forceSnow
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.appearance.CustomFontPreferencesActivity
import com.exteragram.messenger.preferences.appearance.CustomSnowPreferencesActivity
import com.exteragram.messenger.utils.addIf
import com.exteragram.messenger.utils.ui.CustomFont
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * NixGram appearance settings: snow, typography and other app-wide visuals;
 * live wallpapers belong here as they are added.
 */
class NixGramAppearancePreferencesActivity : BasePreferencesActivity() {

    enum class AppearanceItem {
        FORCE_SNOW,
        CUSTOM_SNOW_SETTINGS,
        CUSTOM_FONT;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.Appearance)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.NixGramSnow)))
        items.add(uCheck(AppearanceItem.FORCE_SNOW, getString(R.string.ForceSnow), forceSnow, subtext = getString(R.string.ForceSnowInfo), linkAlias = "nixgramForceSnow"))
        items.addIf(forceSnow, uButton(AppearanceItem.CUSTOM_SNOW_SETTINGS, getString(R.string.CustomSnowSettings), R.drawable.ic_snowflake, linkAlias = "nixgramCustomSnowSettings"))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.NixGramFonts)))
        items.add(uButton(AppearanceItem.CUSTOM_FONT, getString(R.string.CustomFont), R.drawable.msg_text_outlined, subtext = CustomFont.getFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFontNotSelected), linkAlias = "nixgramCustomFont"))
        items.add(UItem.asShadow(getString(R.string.CustomFontInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > AppearanceItem.entries.size) return
        when (AppearanceItem.entries[item.id - 1]) {
            AppearanceItem.FORCE_SNOW -> toggleBooleanSettingAndRefresh(item) { forceSnow = it }
            AppearanceItem.CUSTOM_SNOW_SETTINGS -> presentFragment(CustomSnowPreferencesActivity())
            AppearanceItem.CUSTOM_FONT -> presentFragment(CustomFontPreferencesActivity())
        }
    }
}
