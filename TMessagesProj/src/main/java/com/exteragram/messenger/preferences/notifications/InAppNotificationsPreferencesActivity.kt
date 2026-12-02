/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.notifications

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Vibrator
import android.provider.OpenableColumns
import android.view.View
import android.widget.FrameLayout
import com.exteragram.messenger.*
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.components.AltSeekbar
import com.exteragram.messenger.utils.addIf
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.InAppNotificationsController
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList
import java.util.HashMap
import kotlin.math.roundToInt

class InAppNotificationsPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        SOURCES,
        TEST,
        TOP,
        TOP_MARGIN,
        BOTTOM_MARGIN,
        TRANSPARENCY,
        GLASS,
        GLASS_BLUR,
        DURATION,
        CUSTOM_DURATION,
        LINES,
        OPEN_ON_TAP,
        ACTION,
        VIBRATE,
        VIBRATE_POWER,
        SOUND,
        SOUND_SOURCE,
        SOUND_PICK,
        IGNORE_SYSTEM,
        CURRENT_ACCOUNT,
        SHOW_TOPICS,
        BLUR_ANIMATION;
    }

    private lateinit var durations: Array<CharSequence>
    private lateinit var actions: Array<CharSequence>
    private lateinit var vibratePowers: Array<CharSequence>
    private lateinit var soundSources: Array<CharSequence>
    private val sliders = HashMap<Item, AltSeekbar>()

    private val controller get() = InAppNotificationsController.getInstance()

    private val hasVibrator: Boolean
        get() = (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.hasVibrator() == true

    override fun initializeOptionStrings() {
        durations = arrayOf(
            getString(R.string.InAppNotificationDurationShort),
            getString(R.string.InAppNotificationDurationLong),
            getString(R.string.InAppNotificationDurationVeryLong),
            getString(R.string.InAppNotificationDurationCustom)
        )
        actions = arrayOf(
            getString(R.string.InAppNotificationActionRead),
            getString(R.string.InAppNotificationActionReaction),
            getString(R.string.InAppNotificationActionReply)
        )
        vibratePowers = arrayOf(
            getString(R.string.InAppNotificationVibrateWeak),
            getString(R.string.InAppNotificationVibrateMedium),
            getString(R.string.InAppNotificationVibrateStrong)
        )
        soundSources = arrayOf(
            getString(R.string.InAppNotificationSoundDevice),
            getString(R.string.InAppNotificationSoundTelegram),
            getString(R.string.InAppNotificationSoundCustom)
        )
    }

    override fun getTitle(): String = getString(R.string.InAppNotificationSettings)

    override fun createView(context: Context): View {
        val view = super.createView(context)
        actionBar.createMenu().addItem(0, R.drawable.msg_reset).apply {
            contentDescription = getString(R.string.Reset)
            setOnClickListener { resetToDefault() }
        }
        return view
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val sources = controller.loadSources()
        items.add(UItem.asHeader(getString(R.string.InAppNotificationSettings)))
        items.add(
            uButton(
                Item.SOURCES,
                getString(R.string.InAppNotificationSources),
                icon = R.drawable.msg_notifications,
                value = if (sources.isEmpty()) getString(R.string.InAppNotificationSourcesEmpty)
                else LocaleController.formatString(R.string.InAppNotificationSourcesCount, sources.size),
                linkAlias = "inAppNotificationSources"
            )
        )

        items.add(UItem.asHeader(getString(R.string.InAppNotificationTest)))
        items.add(uButton(Item.TEST, getString(R.string.InAppNotificationTestSend), icon = R.drawable.msg_send, linkAlias = "inAppNotificationTest"))
        items.add(UItem.asShadow(getString(R.string.InAppNotificationTestInfo)))

        items.add(UItem.asHeader(getString(R.string.InAppNotificationCustomization)))
        items.add(uCheck(Item.TOP, getString(R.string.InAppNotificationShowOnTop), inAppNotificationTop, linkAlias = "inAppNotificationTop"))
        items.add(slider(Item.TOP_MARGIN, getString(R.string.InAppNotificationTopMargin), 0, 100, inAppNotificationTopMargin, { it.toInt().toString() }) { inAppNotificationTopMargin = it })
        items.add(UItem.asShadow(getString(R.string.InAppNotificationTopMarginInfo)))
        items.add(slider(Item.BOTTOM_MARGIN, getString(R.string.InAppNotificationBottomMargin), 0, 100, inAppNotificationBottomMargin, { it.toInt().toString() }) { inAppNotificationBottomMargin = it })
        items.add(UItem.asShadow(getString(R.string.InAppNotificationBottomMarginInfo)))
        items.add(
            slider(Item.TRANSPARENCY, getString(R.string.InAppNotificationTransparency), 0, 100, inAppNotificationTransparency,
                { value -> if (value <= 0f) getString(R.string.InAppNotificationOff) else "${value.roundToInt()}%" }) { inAppNotificationTransparency = it }
        )
        items.add(uCheck(Item.GLASS, getString(R.string.InAppNotificationLiquidGlass), inAppNotificationLiquidGlass, linkAlias = "inAppNotificationLiquidGlass"))
        items.addIf(inAppNotificationLiquidGlass, uCheck(Item.GLASS_BLUR, getString(R.string.InAppNotificationGlassBlur), inAppNotificationGlassBlur, linkAlias = "inAppNotificationGlassBlur"))
        items.add(
            uButton(
                Item.DURATION,
                getString(R.string.InAppNotificationDuration),
                value = durations[inAppNotificationDuration.coerceIn(0, 3)],
                linkAlias = "inAppNotificationDuration"
            )
        )
        items.addIf(inAppNotificationDuration == 3,
            slider(Item.CUSTOM_DURATION, getString(R.string.InAppNotificationCustomDuration), 1, 30, inAppNotificationDurationCustom, { "${it.roundToInt()} s" }) { inAppNotificationDurationCustom = it }
        )
        items.add(slider(Item.LINES, getString(R.string.InAppNotificationLines), 1, 10, inAppNotificationLines, { it.toInt().toString() }) { inAppNotificationLines = it })
        items.add(uCheck(Item.OPEN_ON_TAP, getString(R.string.InAppNotificationOpenOnTap), inAppNotificationOpenOnTap, subtext = getString(R.string.InAppNotificationOpenOnTapInfo), linkAlias = "inAppNotificationOpenOnTap"))
        items.add(uButton(Item.ACTION, getString(R.string.InAppNotificationAction), value = actions[inAppNotificationAction.coerceIn(0, 2)], linkAlias = "inAppNotificationAction"))

        if (hasVibrator) {
            items.add(uCheck(Item.VIBRATE, getString(R.string.InAppNotificationVibrate), inAppNotificationVibrate, subtext = getString(R.string.InAppNotificationVibrateInfo), linkAlias = "inAppNotificationVibrate"))
            items.addIf(inAppNotificationVibrate,
                uButton(Item.VIBRATE_POWER, getString(R.string.InAppNotificationVibratePower), value = vibratePowers[inAppNotificationVibratePower.coerceIn(0, 2)], linkAlias = "inAppNotificationVibratePower")
            )
        }

        items.add(uCheck(Item.SOUND, getString(R.string.InAppNotificationSound), inAppNotificationSound, linkAlias = "inAppNotificationSound"))
        items.addIf(inAppNotificationSound,
            uButton(Item.SOUND_SOURCE, getString(R.string.InAppNotificationSoundSource), value = soundSources[inAppNotificationSoundSource.coerceIn(0, 2)], linkAlias = "inAppNotificationSoundSource")
        )
        items.addIf(inAppNotificationSound && inAppNotificationSoundSource == 2,
            uButton(
                Item.SOUND_PICK,
                getString(R.string.InAppNotificationSoundPick),
                value = inAppNotificationSoundName.takeIf { it.isNotEmpty() }
            )
        )

        items.add(uCheck(Item.IGNORE_SYSTEM, getString(R.string.InAppNotificationIgnoreSystem), inAppNotificationIgnoreSystem, subtext = getString(R.string.InAppNotificationIgnoreSystemInfo), linkAlias = "inAppNotificationIgnoreSystem"))
        items.addIf(UserConfig.getActivatedAccountsCount() > 1,
            uCheck(Item.CURRENT_ACCOUNT, getString(R.string.InAppNotificationCurrentAccountOnly), inAppNotificationCurrentAccountOnly, subtext = getString(R.string.InAppNotificationCurrentAccountOnlyInfo), linkAlias = "inAppNotificationCurrentAccountOnly")
        )
        items.add(uCheck(Item.SHOW_TOPICS, getString(R.string.InAppNotificationShowTopics), inAppNotificationShowTopics, linkAlias = "inAppNotificationShowTopics"))
        items.add(uCheck(Item.BLUR_ANIMATION, getString(R.string.InAppNotificationBlurAnimation), inAppNotificationBlurAnimation, linkAlias = "inAppNotificationBlurAnimation"))
    }

    private fun slider(item: Item, title: String, min: Int, max: Int, current: Int,
                       formatter: (Float) -> CharSequence, apply: (Int) -> Unit): UItem {
        val bar = sliders[item] ?: AltSeekbar(context, { value ->
            apply(value.roundToInt().coerceIn(min, max))
        }, min, max, title,
            formatter(min.toFloat()).toString(), formatter(max.toFloat()).toString()).also { sliders[item] = it }
        bar.setProgress(current.toFloat().coerceIn(min.toFloat(), max.toFloat()))
        return UItem.asCustom(item.ordinal + 1, bar).setLinkAlias("inAppNotification${item.name.lowercase()}", this)
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > Item.entries.size) return
        when (Item.entries[item.id - 1]) {
            Item.SOURCES -> presentFragment(InAppNotificationsSourcesActivity())
            Item.TEST -> controller.showTestBulletin()
            Item.TOP -> toggleBooleanSettingAndRefresh(item) { inAppNotificationTop = it }
            Item.GLASS -> {
                toggleBooleanSettingAndRefresh(item) { inAppNotificationLiquidGlass = it }
                sliders.clear()
            }
            Item.GLASS_BLUR -> toggleBooleanSettingAndRefresh(item) { inAppNotificationGlassBlur = it }
            Item.DURATION -> showListDialog(item, durations, getString(R.string.InAppNotificationDuration), inAppNotificationDuration.coerceIn(0, 3)) { i ->
                inAppNotificationDuration = i
            }
            Item.OPEN_ON_TAP -> toggleBooleanSettingAndRefresh(item) { inAppNotificationOpenOnTap = it }
            Item.ACTION -> showListDialog(item, actions, getString(R.string.InAppNotificationAction), inAppNotificationAction.coerceIn(0, 2)) { i ->
                inAppNotificationAction = i
            }
            Item.VIBRATE -> {
                toggleBooleanSettingAndRefresh(item) { inAppNotificationVibrate = it }
                if (inAppNotificationVibrate) controller.previewVibration()
            }
            Item.VIBRATE_POWER -> showListDialog(item, vibratePowers, getString(R.string.InAppNotificationVibratePower), inAppNotificationVibratePower.coerceIn(0, 2)) { i ->
                inAppNotificationVibratePower = i
                controller.previewVibration()
            }
            Item.SOUND -> {
                toggleBooleanSettingAndRefresh(item) { inAppNotificationSound = it }
                if (inAppNotificationSound) controller.playSound(controller.soundPreviewDuration)
            }
            Item.SOUND_SOURCE -> showListDialog(item, soundSources, getString(R.string.InAppNotificationSoundSource), inAppNotificationSoundSource.coerceIn(0, 2)) { i ->
                if (i == 2 && !InAppNotificationsController.getCustomSoundFile().exists()) {
                    inAppNotificationSoundSource = i
                    listView.adapter?.update(true)
                    pickSound()
                    return@showListDialog
                }
                inAppNotificationSoundSource = i
                controller.playSound(controller.soundPreviewDuration)
            }
            Item.SOUND_PICK -> pickSound()
            Item.IGNORE_SYSTEM -> toggleBooleanSettingAndRefresh(item) { inAppNotificationIgnoreSystem = it }
            Item.CURRENT_ACCOUNT -> toggleBooleanSettingAndRefresh(item) { inAppNotificationCurrentAccountOnly = it }
            Item.SHOW_TOPICS -> toggleBooleanSettingAndRefresh(item) { inAppNotificationShowTopics = it }
            Item.BLUR_ANIMATION -> toggleBooleanSettingAndRefresh(item) { inAppNotificationBlurAnimation = it }
            else -> {}
        }
    }

    private fun pickSound() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "audio/*"
            startActivityForResult(intent, SOUND_PICK_REQUEST)
        } catch (e: Exception) {
            FileLog.e(e)
        }
    }

    override fun onActivityResultFragment(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResultFragment(requestCode, resultCode, data)
        if (requestCode != SOUND_PICK_REQUEST || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val resolver = context.contentResolver
            resolver.openInputStream(uri).use { input ->
                if (input == null) throw RuntimeException("input is null")
                InAppNotificationsController.getCustomSoundFile().outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            inAppNotificationSoundName = queryDisplayName(uri) ?: uri.lastPathSegment ?: ""
            inAppNotificationSoundSource = 2
            listView.adapter?.update(true)
            controller.playSound(controller.soundPreviewDuration)
        } catch (e: Exception) {
            FileLog.e(e)
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, getString(R.string.InAppNotificationSoundPickError)).show()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) return cursor.getString(index)
                }
            }
        } catch (e: Exception) {
            FileLog.e(e)
        }
        return null
    }

    private fun resetToDefault() {
        inAppNotificationTop = true
        inAppNotificationTopMargin = 60
        inAppNotificationBottomMargin = 55
        inAppNotificationTransparency = 0
        inAppNotificationLiquidGlass = false
        inAppNotificationGlassBlur = true
        inAppNotificationDuration = 0
        inAppNotificationDurationCustom = 5
        inAppNotificationLines = 2
        inAppNotificationOpenOnTap = false
        inAppNotificationAction = 0
        inAppNotificationVibrate = false
        inAppNotificationVibratePower = 0
        inAppNotificationSound = false
        inAppNotificationSoundSource = 0
        inAppNotificationIgnoreSystem = true
        inAppNotificationCurrentAccountOnly = false
        inAppNotificationShowTopics = true
        inAppNotificationBlurAnimation = true
        sliders.clear()
        listView.adapter?.update(true)
    }

    companion object {
        private const val SOUND_PICK_REQUEST = 41277
    }
}
