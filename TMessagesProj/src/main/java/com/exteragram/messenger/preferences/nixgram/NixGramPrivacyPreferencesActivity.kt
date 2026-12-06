/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.preferences.nixgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.tos.TosConfig
import com.exteragram.messenger.tos.TosGhostPreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Privacy features, starting with Ghost Mode. */
class NixGramPrivacyPreferencesActivity : BasePreferencesActivity() {

    enum class PrivacyItem {
        GHOST_MODE;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.PrivacyTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val account = currentAccount
        val ghostValue = if (TosConfig.ghostEnabled(account)) {
            "${TosConfig.ghostOptionsCount(account)}/5"
        } else {
            getString(R.string.TosOff)
        }

        items.add(UItem.asHeader(getString(R.string.PrivacyTitle)))
        items.add(uButton(PrivacyItem.GHOST_MODE, getString(R.string.TosGhostMode), R.drawable.ic_tos_ghost, value = ghostValue, linkAlias = "nixgramGhostMode"))
        items.add(UItem.asShadow(getString(R.string.TosAbout)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > PrivacyItem.entries.size) return
        when (PrivacyItem.entries[item.id - 1]) {
            PrivacyItem.GHOST_MODE -> presentFragment(TosGhostPreferencesActivity())
        }
    }
}
