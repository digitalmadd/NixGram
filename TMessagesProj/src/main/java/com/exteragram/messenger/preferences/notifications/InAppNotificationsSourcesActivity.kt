/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.notifications

import android.os.Bundle
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ChatObject
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.MessagesController
import org.telegram.messenger.MessagesStorage
import org.telegram.messenger.R
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.InAppNotificationsController
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.DialogsActivity
import org.telegram.ui.TopicsFragment
import java.util.ArrayList
import java.util.HashSet

class InAppNotificationsSourcesActivity : BasePreferencesActivity() {

    private val controller get() = InAppNotificationsController.getInstance()

    override fun getTitle(): String = getString(R.string.InAppNotificationSources)

    override fun onResume() {
        super.onResume()
        listView.adapter?.update(true)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val sources = controller.loadSources()
        items.add(UItem.asHeader(getString(R.string.InAppNotificationSources)))
        items.add(
            uButton(
                ADD_CHAT,
                getString(R.string.InAppNotificationAddChat),
                icon = R.drawable.msg_notifications,
                linkAlias = "inAppNotificationAddChat"
            )
        )
        items.add(
            uButton(
                ADD_TOPIC,
                getString(R.string.InAppNotificationAddTopic),
                icon = R.drawable.msg_topics,
                linkAlias = "inAppNotificationAddTopic"
            )
        )

        if (sources.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.InAppNotificationSourcesEmptyPage)))
        } else {
            items.add(UItem.asShadow(getString(R.string.InAppNotificationSourcesHint)))
            sources.forEachIndexed { index, source ->
                items.add(
                    uButton(
                        SOURCE_BASE_ID + index,
                        source.title,
                        icon = iconFor(source.kind),
                        value = modeLabel(source.mode)
                    )
                )
            }
            items.add(uButton(REMOVE_ALL, getString(R.string.InAppNotificationSourcesRemoveAll), red = true))
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            ADD_CHAT -> pickChat()
            ADD_TOPIC -> pickForum()
            REMOVE_ALL -> confirmRemoveAll()
            else -> {
                val index = item.id - SOURCE_BASE_ID
                val sources = controller.loadSources()
                if (index in sources.indices) {
                    showSourceMenu(sources[index])
                }
            }
        }
    }

    private fun iconFor(kind: String?): Int = when (kind) {
        "user" -> R.drawable.msg_discussion
        "channel" -> R.drawable.msg_channel
        "forum", "topic" -> R.drawable.msg_topics
        else -> R.drawable.msg_groups
    }

    private fun modeLabel(mode: Int): CharSequence = when (mode) {
        1 -> getString(R.string.InAppNotificationSourceModeReplies)
        2 -> getString(R.string.InAppNotificationSourceModeMentions)
        3 -> getString(R.string.InAppNotificationSourceModeRepliesMentions)
        else -> getString(R.string.InAppNotificationSourceModeAll)
    }

    private fun showSourceMenu(source: InAppNotificationsController.Source) {
        val options = arrayOf<CharSequence>(
            getString(R.string.InAppNotificationSourceModeAll),
            getString(R.string.InAppNotificationSourceModeReplies),
            getString(R.string.InAppNotificationSourceModeMentions),
            getString(R.string.InAppNotificationSourceModeRepliesMentions),
            getString(R.string.InAppNotificationSourceDelete)
        )
        AlertDialog.Builder(context)
            .setTitle(source.title)
            .setItems(options) { _, which ->
                if (which < 4) {
                    val sources = controller.loadSources()
                    sources.firstOrNull { it.dialogId == source.dialogId && it.topicId == source.topicId }?.mode = which
                    controller.saveSources(sources)
                    refresh()
                } else {
                    confirmRemove(source)
                }
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun confirmRemove(source: InAppNotificationsController.Source) {
        AlertDialog.Builder(context)
            .setTitle(getString(R.string.InAppNotificationDeleteSourceTitle))
            .setMessage(source.title)
            .setPositiveButton(getString(R.string.InAppNotificationSourceDelete)) { _, _ ->
                controller.removeSource(source.dialogId, source.topicId)
                refresh()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun confirmRemoveAll() {
        AlertDialog.Builder(context)
            .setTitle(getString(R.string.InAppNotificationSourcesRemoveAll))
            .setMessage(getString(R.string.InAppNotificationSourcesRemoveAllInfo))
            .setPositiveButton(getString(R.string.InAppNotificationSourceDelete)) { _, _ ->
                controller.saveSources(ArrayList<InAppNotificationsController.Source>())
                refresh()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun refresh() {
        listView.adapter?.update(true)
    }

    private fun reportAdded(added: Boolean) {
        val text = getString(if (added) R.string.InAppNotificationSourceAdded else R.string.InAppNotificationSourceExists)
        BulletinFactory.of(this).createSimpleBulletin(if (added) R.raw.info else R.raw.error, text).show()
    }

    //region pickers

    private fun pickChat() {
        try {
            val bundle = Bundle()
            bundle.putBoolean("onlySelect", true)
            bundle.putBoolean("checkCanWrite", false)
            bundle.putBoolean("allowGlobalSearch", false)
            bundle.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_DEFAULT)
            val dialogsActivity = DialogsActivity(bundle)
            dialogsActivity.setDelegate(object : DialogsActivity.DialogsActivityDelegate {
                override fun didSelectDialogs(
                    fragment: DialogsActivity,
                    dids: ArrayList<MessagesStorage.TopicKey>,
                    message: CharSequence?,
                    param: Boolean,
                    notify: Boolean,
                    scheduleDate: Int,
                    scheduleRepeatPeriod: Int,
                    topicsFragment: TopicsFragment?
                ): Boolean {
                    var added = false
                    for (key in dids) {
                        if (controller.addSource(key.dialogId, key.topicId)) {
                            added = true
                        }
                    }
                    reportAdded(added)
                    fragment.finishFragment()
                    refresh()
                    return true
                }
            })
            presentFragment(dialogsActivity)
        } catch (e: Exception) {
            org.telegram.messenger.FileLog.e(e)
        }
    }

    private fun pickForum() {
        try {
            val messagesController = MessagesController.getInstance(currentAccount)
            val forums = ArrayList<Pair<Long, String>>()
            val seen = HashSet<Long>()
            for (folder in intArrayOf(0, 1)) {
                val dialogs = messagesController.getDialogs(folder) ?: continue
                for (dialog in dialogs) {
                    val dialogId = dialog.id
                    if (dialogId >= 0 || seen.contains(dialogId)) continue
                    val chat = messagesController.getChat(-dialogId) ?: continue
                    if (!ChatObject.isForum(chat)) continue
                    seen.add(dialogId)
                    forums.add(Pair(dialogId, if (chat.title.isNullOrEmpty()) dialogId.toString() else chat.title))
                }
            }
            if (forums.isEmpty()) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.info, getString(R.string.InAppNotificationNoForums)).show()
                return
            }
            val titles = forums.map { it.second as CharSequence }.toTypedArray()
            AlertDialog.Builder(context)
                .setTitle(getString(R.string.InAppNotificationAddTopic))
                .setItems(titles) { _, which ->
                    if (which in forums.indices) {
                        val (dialogId, title) = forums[which]
                        showForumChoice(dialogId, title)
                    }
                }
                .setNegativeButton(getString(R.string.Cancel), null)
                .show()
        } catch (e: Exception) {
            org.telegram.messenger.FileLog.e(e)
        }
    }

    private fun showForumChoice(dialogId: Long, title: String) {
        val options = arrayOf<CharSequence>(
            getString(R.string.InAppNotificationWholeForum),
            getString(R.string.InAppNotificationPickTopic)
        )
        AlertDialog.Builder(context)
            .setTitle(title)
            .setItems(options) { _, which ->
                if (which == 0) {
                    reportAdded(controller.addSource(dialogId, 0))
                    refresh()
                } else {
                    openTopicPicker(dialogId)
                }
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun openTopicPicker(dialogId: Long) {
        try {
            val bundle = Bundle()
            bundle.putLong("chat_id", -dialogId)
            bundle.putBoolean("for_select", true)
            val topicsFragment = TopicsFragment(bundle)
            topicsFragment.setOnTopicSelectedListener { topic ->
                reportAdded(controller.addSource(dialogId, topic.id.toLong()))
                AndroidUtilities.runOnUIThread({
                    try {
                        topicsFragment.finishFragment()
                    } catch (e: Exception) {
                        org.telegram.messenger.FileLog.e(e)
                    }
                    refresh()
                }, 120)
            }
            presentFragment(topicsFragment)
        } catch (e: Exception) {
            org.telegram.messenger.FileLog.e(e)
        }
    }

    //endregion

    companion object {
        private const val ADD_CHAT = 1
        private const val ADD_TOPIC = 2
        private const val REMOVE_ALL = 3
        private const val SOURCE_BASE_ID = 100
    }
}
