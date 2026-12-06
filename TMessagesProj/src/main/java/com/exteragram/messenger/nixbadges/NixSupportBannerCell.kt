/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.nixbadges

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.components.snowflake.SnowflakeIconView
import com.exteragram.messenger.getSectionRadiusDp
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.messenger.SharedConfig
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper

/**
 * Card shown at the top of NixGram settings. It reuses the 3D snowflake from
 * the header and opens [NixSupporterSheet].
 */
class NixSupportBannerCell(
    context: Context,
    private val resourcesProvider: Theme.ResourcesProvider?,
    private val onClick: Runnable
) : FrameLayout(context) {

    private val subtitleView: TextView

    init {
        setClipChildren(false)

        val accent = ContextCompat.getColor(context, R.color.nixgram_icon_background)
        val radius = getSectionRadiusDp()
        val rtl = LocaleController.isRTL

        val card = FrameLayout(context)
        val background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(accent, ColorUtils.blendARGB(accent, Color.BLACK, 0.24f))
        )
        background.cornerRadius = AndroidUtilities.dp(radius.toFloat()).toFloat()
        card.background = background
        card.clipToOutline = true
        addView(card, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 120f, Gravity.TOP, 12f, 12f, 12f, 12f))

        val textLayout = LinearLayout(context)
        textLayout.orientation = LinearLayout.VERTICAL
        card.addView(
            textLayout,
            LayoutHelper.createFrame(
                LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT.toFloat(),
                Gravity.CENTER_VERTICAL,
                (if (rtl) 110 else 18).toFloat(),
                0f,
                (if (rtl) 18 else 110).toFloat(),
                0f
            )
        )

        val titleView = TextView(context)
        titleView.text = LocaleController.getString(R.string.NixGramSupporter)
        titleView.setTextColor(Color.WHITE)
        titleView.typeface = AndroidUtilities.bold()
        titleView.textSize = 17f
        titleView.gravity = if (rtl) Gravity.RIGHT else Gravity.LEFT
        textLayout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

        subtitleView = TextView(context)
        subtitleView.setTextColor(Theme.multAlpha(Color.WHITE, 0.86f))
        subtitleView.textSize = 13f
        subtitleView.gravity = if (rtl) Gravity.RIGHT else Gravity.LEFT
        subtitleView.setLineSpacing(AndroidUtilities.dp(2f).toFloat(), 1f)
        textLayout.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 4f, 0f, 0f))

        val snowContainer = FrameLayout(context)
        snowContainer.clipChildren = false
        val snowSize = if (is3dEnabled()) 128 else 96
        snowContainer.addView(
            createSnowflake(context, accent),
            LayoutHelper.createFrame(snowSize, snowSize, Gravity.CENTER)
        )
        card.addView(
            snowContainer,
            LayoutHelper.createFrame(
                110,
                110f,
                Gravity.CENTER_VERTICAL or (if (rtl) Gravity.LEFT else Gravity.RIGHT),
                (if (rtl) 2 else 0).toFloat(),
                0f,
                (if (rtl) 0 else 2).toFloat(),
                0f
            )
        )

        val selector = View(context)
        selector.isClickable = true
        selector.setOnClickListener { onClick.run() }
        card.addView(selector, LayoutHelper.createFrameMatchParent())

        update()
    }

    fun update() {
        val userId = UserConfig.getInstance(UserConfig.selectedAccount).clientUserId
        val supporter = NixBadgesController.getSupporter(userId)
        val number = supporter?.number
        subtitleView.text = when {
            number != null -> LocaleController.formatString(
                R.string.NixGramSupporterActiveNumber,
                NixBadgesController.formatNumber(number)
            )
            supporter != null -> LocaleController.getString(R.string.NixGramSupporterActive)
            else -> LocaleController.getString(R.string.NixGramSupporterSubtitle)
        }
    }

    private fun createSnowflake(context: Context, accent: Int): View {
        return if (is3dEnabled()) {
            SnowflakeIconView(context, resourcesProvider, accent, Color.WHITE)
        } else {
            ImageView(context).apply {
                setImageResource(R.drawable.ic_snowflake)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setColorFilter(Color.WHITE)
            }
        }
    }

    private fun is3dEnabled(): Boolean {
        return SharedConfig.getDevicePerformanceClass() != SharedConfig.PERFORMANCE_CLASS_LOW
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            widthMeasureSpec,
            View.MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(144f), View.MeasureSpec.EXACTLY)
        )
    }
}
