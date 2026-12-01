/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

class TosPreferencesActivity : BasePreferencesActivity() {

    enum class TosItem {
        GHOST;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.TosTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val account = currentAccount
        items.add(UItem.asHeader(getString(R.string.TosTitle)))
        val value = if (TosConfig.ghostEnabled(account)) {
            "${TosConfig.ghostOptionsCount(account)}/5"
        } else {
            getString(R.string.TosOff)
        }
        items.add(uButton(TosItem.GHOST, getString(R.string.TosGhostMode), R.drawable.ic_tos_ghost, value = value, linkAlias = "tosGhostMode"))
        items.add(UItem.asShadow(getString(R.string.TosAbout)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (TosItem.entries.getOrNull(item.id - 1)) {
            TosItem.GHOST -> presentFragment(TosGhostPreferencesActivity())
            null -> Unit
        }
    }
}
