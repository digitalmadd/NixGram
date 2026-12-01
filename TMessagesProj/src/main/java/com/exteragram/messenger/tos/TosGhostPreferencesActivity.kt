/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.utils.ui.AccountsUiHelper
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.ActionBarMenuItem
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList
import java.util.function.IntConsumer

class TosGhostPreferencesActivity : BasePreferencesActivity() {

    enum class GhostItem {
        MASTER,
        HIDE_ONLINE,
        IMMEDIATE_OFFLINE,
        HIDE_TYPING,
        HIDE_READING,
        NO_READ_STORIES,
        READ_ON_INTERACT,
        USE_SCHEDULE,
        SEND_SILENCE,
        MENU_BUTTON;

        val id: Int = ordinal + 1
    }

    private companion object {
        private const val ACCOUNT_ITEM_ID = 987654
        private const val LOCKED_ALPHA = 0.45f
    }

    private var expanded = true
    private var selectedAccount = -1
    private var avatarDrawable: TosAccountAvatarDrawable? = null
    private var accountItem: ActionBarMenuItem? = null

    override fun getTitle(): String = getString(R.string.TosGhostMode)

    /** The account whose settings this screen edits. */
    private fun settingsAccount(): Int {
        if (selectedAccount < 0) {
            selectedAccount = currentAccount
        }
        return selectedAccount
    }

    override fun createView(context: Context): View {
        val view = super.createView(context)
        setupAccountSwitcher()
        return view
    }

    private fun setupAccountSwitcher() {
        val drawable = TosAccountAvatarDrawable()
        drawable.update(settingsAccount())
        val item = actionBar.createMenu().addItem(ACCOUNT_ITEM_ID, drawable)
        drawable.bind(item.iconView)
        avatarDrawable = drawable
        accountItem = item
        actionBar.setActionBarMenuOnItemClick(object : ActionBar.ActionBarMenuOnItemClick() {
            override fun onItemClick(id: Int) {
                when (id) {
                    -1 -> finishFragment()
                    ACCOUNT_ITEM_ID -> showAccountMenu()
                }
            }
        })
    }

    private fun showAccountMenu() {
        val anchor = accountItem ?: return
        AccountsUiHelper.menu(this, anchor)
            .withAddAccount(false)
            .onSelected(IntConsumer { picked ->
                if (picked != settingsAccount()) {
                    selectedAccount = picked
                    avatarDrawable?.update(picked)
                    accountItem?.iconView?.invalidate()
                    listView.adapter?.update(false)
                }
            })
            .show()
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val account = settingsAccount()

        val master = UItem.asExteraExpandableSwitch(
            GhostItem.MASTER.id,
            getString(R.string.TosGhostMode),
            "${TosConfig.ghostOptionsCount(account)}/5",
            View.OnClickListener {
                TosConfig.setGhostEnabled(account, !TosConfig.ghostEnabled(account))
                listView.adapter?.update(false)
            }
        )
        master.setChecked(TosConfig.ghostEnabled(account))
        master.setCollapsed(!expanded)
        master.setLinkAlias("tosGhostMode", this)
        items.add(master)

        if (expanded) {
            items.add(option(GhostItem.HIDE_ONLINE, getString(R.string.TosHideOnline), TosConfig.ghostHideOnline(account), "online"))
            items.add(option(GhostItem.IMMEDIATE_OFFLINE, getString(R.string.TosImmediateOffline), TosConfig.ghostImmediateOffline(account), "offline"))
            items.add(option(GhostItem.HIDE_TYPING, getString(R.string.TosHideTyping), TosConfig.ghostHideTyping(account), "typing"))
            items.add(option(GhostItem.HIDE_READING, getString(R.string.TosHideReading), TosConfig.ghostHideReading(account), "reading"))
            items.add(option(GhostItem.NO_READ_STORIES, getString(R.string.TosNoReadStories), TosConfig.ghostNoReadStories(account), "stories"))
            items.add(UItem.asShadow(getString(R.string.TosPinHint)))
        } else {
            items.add(UItem.asShadow())
        }

        items.add(uCheck(GhostItem.READ_ON_INTERACT, getString(R.string.TosReadOnInteract), TosConfig.readOnInteract(account), linkAlias = "tosReadOnInteract"))
        items.add(UItem.asShadow(getString(R.string.TosReadOnInteractAbout)))
        items.add(uCheck(GhostItem.USE_SCHEDULE, getString(R.string.TosUseSchedule), TosConfig.useSchedule(account), linkAlias = "tosUseSchedule"))
        items.add(UItem.asShadow(getString(R.string.TosUseScheduleAbout)))
        items.add(uButton(GhostItem.SEND_SILENCE, getString(R.string.TosSendSilence), value = silenceLabel(TosConfig.sendSilence(account)), linkAlias = "tosSendSilence"))
        items.add(uCheck(GhostItem.MENU_BUTTON, getString(R.string.TosMenuButton), TosConfig.ghostMenuButton(account), linkAlias = "tosMenuButton"))
        items.add(UItem.asShadow())
    }

    private fun option(item: GhostItem, text: String, checked: Boolean, lock: String): UItem {
        val locked = TosConfig.isGhostLocked(settingsAccount(), lock)
        return UItem.asRoundCheckbox(item.id, text).setChecked(checked).pad().apply {
            onBind { view -> view.alpha = if (locked) LOCKED_ALPHA else 1f }
            setLinkAlias("tosGhostOption$lock", this@TosGhostPreferencesActivity)
        }
    }

    private fun silenceLabel(value: Int): String = when (value) {
        1 -> getString(R.string.TosSilenceAlways)
        2 -> getString(R.string.TosSilenceOnlyGhost)
        else -> getString(R.string.TosSilenceNever)
    }

    private fun lockOf(id: Int): String? = when (GhostItem.entries.getOrNull(id - 1)) {
        GhostItem.HIDE_ONLINE -> "online"
        GhostItem.IMMEDIATE_OFFLINE -> "offline"
        GhostItem.HIDE_TYPING -> "typing"
        GhostItem.HIDE_READING -> "reading"
        GhostItem.NO_READ_STORIES -> "stories"
        else -> null
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val account = settingsAccount()
        if (GhostItem.entries.getOrNull(item.id - 1) == GhostItem.MASTER) {
            expanded = !expanded
            item.setCollapsed(!expanded)
            listView.adapter?.update(true)
            return
        }
        lockOf(item.id)?.let { lock ->
            if (TosConfig.isGhostLocked(account, lock)) {
                return
            }
        }
        when (GhostItem.entries.getOrNull(item.id - 1)) {
            GhostItem.HIDE_ONLINE -> TosConfig.setGhostHideOnline(account, !TosConfig.ghostHideOnline(account))
            GhostItem.IMMEDIATE_OFFLINE -> TosConfig.setGhostImmediateOffline(account, !TosConfig.ghostImmediateOffline(account))
            GhostItem.HIDE_TYPING -> TosConfig.setGhostHideTyping(account, !TosConfig.ghostHideTyping(account))
            GhostItem.HIDE_READING -> TosConfig.setGhostHideReading(account, !TosConfig.ghostHideReading(account))
            GhostItem.NO_READ_STORIES -> TosConfig.setGhostNoReadStories(account, !TosConfig.ghostNoReadStories(account))
            GhostItem.READ_ON_INTERACT -> TosConfig.setReadOnInteract(account, !TosConfig.readOnInteract(account))
            GhostItem.USE_SCHEDULE -> TosConfig.setUseSchedule(account, !TosConfig.useSchedule(account))
            GhostItem.MENU_BUTTON -> TosConfig.setGhostMenuButton(account, !TosConfig.ghostMenuButton(account))
            GhostItem.SEND_SILENCE -> {
                val options = arrayOf(
                    getString(R.string.TosSilenceNever),
                    getString(R.string.TosSilenceAlways),
                    getString(R.string.TosSilenceOnlyGhost)
                )
                showListDialog(item, options, getString(R.string.TosSendSilence), TosConfig.sendSilence(account)) { index ->
                    TosConfig.setSendSilence(account, index)
                }
                return
            }
            else -> return
        }
        listView.adapter?.update(false)
    }

    override fun onLongClick(item: UItem, view: View, position: Int, x: Float, y: Float): Boolean {
        val lock = lockOf(item.id) ?: return super.onLongClick(item, view, position, x, y)
        val account = settingsAccount()
        TosConfig.setGhostLocked(account, lock, !TosConfig.isGhostLocked(account, lock))
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        listView.adapter?.update(false)
        return true
    }
}
