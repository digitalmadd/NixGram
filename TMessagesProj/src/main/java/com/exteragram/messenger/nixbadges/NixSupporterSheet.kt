/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.nixbadges

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.components.snowflake.SnowflakeIconView
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.SharedConfig
import org.telegram.messenger.UserConfig
import org.telegram.messenger.browser.Browser
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.BottomSheet
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Stories.recorder.ButtonWithCounterView

/**
 * NixGram's own supporter sheet. It intentionally does not extend eTG's
 * SupporterSheet: the header is the NixGram snowflake, the copy is ours, and
 * the donation link comes from `nixgram/supporters.json`.
 */
class NixSupporterSheet private constructor(
    private val fragment: BaseFragment,
    context: Context,
    private val target: TLRPC.User?
) : BottomSheet(context, false, fragment.getResourceProvider()) {

    init {
        val resourcesProvider = fragment.getResourceProvider()
        val background = Theme.getColor(Theme.key_dialogBackground, resourcesProvider)

        setApplyTopPadding(false)
        setApplyBottomPadding(false)
        setBackgroundColor(background)
        fixNavigationBar(background)

        val selfId = UserConfig.getInstance(UserConfig.selectedAccount).clientUserId
        val user = target ?: UserConfig.getInstance(UserConfig.selectedAccount).currentUser
        val self = user == null || user.id == selfId
        val supporter = user != null && NixBadgesController.isSupporter(user.id)

        val scroll = ScrollView(context)
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        scroll.clipToPadding = false

        val content = LinearLayout(context)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(24), dp(4), dp(24), dp(24))
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val accent = ContextCompat.getColor(context, R.color.nixgram_icon_background)
        val snowContainer = FrameLayout(context)
        snowContainer.clipChildren = false
        val snowSize = if (is3dEnabled()) 176 else 120
        snowContainer.addView(
            createSnowflake(context, accent),
            LayoutHelper.createFrame(snowSize, snowSize, Gravity.CENTER)
        )
        content.addView(snowContainer, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, 176))

        val titleView = TextView(context)
        titleView.text = when {
            self && supporter -> getString(R.string.NixGramSupporterActive)
            supporter -> getString(R.string.NixGramSupporterOther)
            else -> getString(R.string.NixGramSupporter)
        }
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider))
        titleView.typeface = AndroidUtilities.bold()
        titleView.textSize = 20f
        titleView.gravity = Gravity.CENTER
        content.addView(titleView, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 6f, 0f, 0f))

        val subtitleView = TextView(context)
        subtitleView.text = when {
            self && supporter -> getString(R.string.NixGramSupporterThanks)
            supporter -> getString(R.string.NixGramSupporterOtherSubtitle)
            else -> getString(R.string.NixGramSupporterSubtitle)
        }
        subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider))
        subtitleView.textSize = 14f
        subtitleView.gravity = Gravity.CENTER
        subtitleView.setLineSpacing(dp(2).toFloat(), 1f)
        content.addView(subtitleView, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 8f, 0f, 0f))

        val number = user?.let { NixBadgesController.getNumber(it.id) }
        if (number != null) {
            content.addView(
                createNumberPill(context, number),
                LayoutHelper.createLinear(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(26),
                    Gravity.CENTER_HORIZONTAL,
                    0, 10, 0, 0
                )
            )
        }

        val perksHeader = TextView(context)
        perksHeader.text = getString(R.string.NixGramSupporterPerksTitle)
        perksHeader.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider))
        perksHeader.typeface = AndroidUtilities.bold()
        perksHeader.textSize = 15f
        perksHeader.gravity = Gravity.START
        content.addView(perksHeader, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 22f, 0f, 0f))

        val perks = TextView(context)
        perks.text = buildString {
            append("•  ").append(getString(R.string.NixGramSupporterPerkBadge))
            append('\n')
            append("•  ").append(getString(R.string.NixGramSupporterPerkNumber))
        }
        perks.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider))
        perks.textSize = 14f
        perks.setLineSpacing(dp(4).toFloat(), 1f)
        content.addView(perks, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 8f, 0f, 0f))

        val donationUrl = NixBadgesController.getDonationUrl()
        val footer = TextView(context)
        footer.text = if (!supporter && TextUtils.isEmpty(donationUrl)) {
            getString(R.string.NixGramSupporterNoLink) + "\n" + getString(R.string.NixGramSupporterManual)
        } else {
            getString(R.string.NixGramSupporterManual)
        }
        footer.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider))
        footer.textSize = 12f
        footer.gravity = Gravity.CENTER
        footer.setLineSpacing(dp(2).toFloat(), 1f)
        content.addView(footer, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 18f, 0f, 0f))

        val button = ButtonWithCounterView(context, true, resourcesProvider)
        button.setRound()
        when {
            supporter -> {
                button.setText(getString(R.string.NixGramSupporterClose), false)
                button.setOnClickListener { dismiss() }
            }
            !TextUtils.isEmpty(donationUrl) -> {
                button.setText(getString(R.string.NixGramSupporterSupport), false)
                button.setOnClickListener {
                    Browser.openUrl(context, donationUrl)
                    dismiss()
                }
            }
            else -> {
                button.setText(getString(R.string.NixGramSupporterClose), false)
                button.setOnClickListener { dismiss() }
            }
        }
        content.addView(button, LayoutHelper.createLinear(ViewGroup.LayoutParams.MATCH_PARENT, dp(48), 0f, 18f, 0f, 0f))

        setContentView(
            scroll,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun createSnowflake(context: Context, tileColor: Int): View {
        val resourcesProvider = fragment.getResourceProvider()
        return if (is3dEnabled()) {
            SnowflakeIconView(context, resourcesProvider, tileColor, Color.WHITE)
        } else {
            ImageView(context).apply {
                setImageResource(R.drawable.ic_snowflake)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setColorFilter(ContextCompat.getColor(context, R.color.nixgram_icon_background))
            }
        }
    }

    private fun createNumberPill(context: Context, number: Int): TextView {
        val accent = Theme.getColor(Theme.key_featuredStickers_addButton, fragment.getResourceProvider())
        val background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(accent, ColorUtils.blendARGB(accent, Color.WHITE, 0.35f))
        )
        background.cornerRadius = dp(13).toFloat()
        return TextView(context).apply {
            text = NixBadgesController.formatNumber(number)
            setTextColor(Color.WHITE)
            typeface = AndroidUtilities.bold()
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
            this.background = background
        }
    }

    private fun is3dEnabled(): Boolean {
        return SharedConfig.getDevicePerformanceClass() != SharedConfig.PERFORMANCE_CLASS_LOW
    }

    private fun dp(value: Int): Int = AndroidUtilities.dp(value.toFloat())

    companion object {
        @JvmStatic
        @JvmOverloads
        fun show(fragment: BaseFragment, user: TLRPC.User? = null) {
            val context = fragment.parentActivity ?: return
            NixSupporterSheet(fragment, context, user).show()
        }
    }
}
