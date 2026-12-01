/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import com.exteragram.messenger.*
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.components.AltSeekbar
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.SnowCustomEffect
import org.telegram.ui.Components.SnowPreviewView
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.Components.Paint.ColorPickerBottomSheet
import java.util.ArrayList
import java.util.HashMap
import java.util.Locale
import kotlin.math.roundToInt

class CustomSnowPreferencesActivity : BasePreferencesActivity() {

    enum class SnowItem {
        PREVIEW,
        MODE,
        COLOR_MODE,
        COLOR_HEADER,
        COLOR_CHAT,
        COLOR_CALL,
        CYCLE_SPEED,
        ZONE_HEADER,
        ZONE_CHAT,
        ZONE_CALL,
        DEPTH,
        WIND,
        SIZE,
        COUNT,
        OPACITY,
        FALL_SPEED,
        ROTATION_SPEED;

        val id: Int get() = ordinal + 1
    }

    private lateinit var snowTypes: Array<CharSequence>
    private lateinit var colorModes: Array<CharSequence>

    private val previewView: SnowPreviewView by lazy { SnowPreviewView(context) }
    private val sliders = HashMap<SnowItem, AltSeekbar>()

    override fun initializeOptionStrings() {
        snowTypes = arrayOf(
            getString(R.string.SnowTypeSnowflakes),
            getString(R.string.SnowTypeSakura),
            getString(R.string.SnowTypeMatrix),
            getString(R.string.SnowTypeLeaves),
            getString(R.string.SnowTypeOriginal)
        )
        colorModes = arrayOf(
            getString(R.string.SnowColorDefault),
            getString(R.string.SnowColorCustom),
            getString(R.string.SnowColorCycle)
        )
    }

    override fun getTitle(): String = getString(R.string.CustomSnowSettings)

    override fun createView(context: Context): View {
        val view = super.createView(context)
        actionBar.createMenu().addItem(0, R.drawable.msg_reset).apply {
            contentDescription = getString(R.string.Reset)
            setOnClickListener { resetToDefault() }
        }
        return view
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val mode = snowMode.coerceIn(0, 4)
        val colorMode = snowColorMode.coerceIn(0, 2)

        items.add(UItem.asCustom(SnowItem.PREVIEW.id, previewView).setLinkAlias("snowPreview", this))

        items.add(UItem.asHeader(getString(R.string.SnowType)))
        items.add(uButton(SnowItem.MODE, getString(R.string.SnowType), value = snowTypes[mode], linkAlias = "snowType"))

        if (mode == SnowCustomEffect.MODE_SNOWFLAKE || mode == SnowCustomEffect.MODE_ORIGINAL) {
            items.add(UItem.asHeader(getString(R.string.SnowColor)))
            items.add(uButton(SnowItem.COLOR_MODE, getString(R.string.SnowColorMode), value = colorModes[colorMode], linkAlias = "snowColorMode"))
            if (colorMode == 1) {
                items.add(uButton(SnowItem.COLOR_HEADER, getString(R.string.SnowColorHeader), value = colorLabel(snowColorHeader), linkAlias = "snowColorHeader"))
                items.add(uButton(SnowItem.COLOR_CHAT, getString(R.string.SnowColorChat), value = colorLabel(snowColorChat), linkAlias = "snowColorChat"))
                items.add(uButton(SnowItem.COLOR_CALL, getString(R.string.SnowColorCall), value = colorLabel(snowColorCall), linkAlias = "snowColorCall"))
            } else if (colorMode == 2) {
                items.add(slider(SnowItem.CYCLE_SPEED, getString(R.string.SnowColorCycleSpeed),
                    20, 300, snowCycleSpeed * 100f, { formatX(it) }) { snowCycleSpeed = it / 100f })
            }
        }

        items.add(UItem.asHeader(getString(R.string.SnowZones)))
        items.add(uCheck(SnowItem.ZONE_HEADER, getString(R.string.SnowZoneHeader), snowZoneHeader, linkAlias = "snowZoneHeader"))
        items.add(uCheck(SnowItem.ZONE_CHAT, getString(R.string.SnowZoneChat), snowZoneChat, linkAlias = "snowZoneChat"))
        items.add(uCheck(SnowItem.ZONE_CALL, getString(R.string.SnowZoneCall), snowZoneCall, linkAlias = "snowZoneCall"))

        items.add(UItem.asHeader(getString(R.string.SnowParticles)))
        items.add(uCheck(SnowItem.DEPTH, getString(R.string.SnowDepth), snowDepth, subtext = getString(R.string.SnowDepthInfo), linkAlias = "snowDepth"))
        items.add(slider(SnowItem.WIND, getString(R.string.SnowWind),
            -100, 100, snowWind * 100f, { formatSignedDecimal(it) }) { snowWind = it / 100f })
        items.add(slider(SnowItem.SIZE, getString(R.string.SnowSize),
            70, 200, snowSize * 100f, { formatX(it) }) { snowSize = it / 100f })
        items.add(slider(SnowItem.COUNT, getString(R.string.SnowCount),
            20, 300, snowCount.toFloat(), { it.toInt().toString() }) { snowCount = it })
        items.add(slider(SnowItem.OPACITY, getString(R.string.SnowOpacity),
            10, 100, snowAlpha.toFloat(), { "${it.roundToInt()}%" }) { snowAlpha = it })
        items.add(slider(SnowItem.FALL_SPEED, getString(R.string.SnowFallSpeed),
            20, 300, snowSpeed * 100f, { formatX(it) }) { snowSpeed = it / 100f })
        items.add(slider(SnowItem.ROTATION_SPEED, getString(R.string.SnowRotationSpeed),
            20, 300, snowRotationSpeed * 100f, { formatX(it) }) { snowRotationSpeed = it / 100f })
    }

    private fun slider(item: SnowItem, title: String, min: Int, max: Int, current: Float,
                       formatter: (Float) -> CharSequence, apply: (Int) -> Unit): UItem {
        var bar = sliders[item]
        if (bar == null) {
            bar = object : AltSeekbar(context, { value ->
                apply(value.roundToInt().coerceIn(min, max))
            }, min, max, title,
                formatter(min.toFloat()).toString(), formatter(max.toFloat()).toString()) {
                override fun getTextForHeader(): CharSequence = formatter(currentValue)
            }
            sliders[item] = bar
        }
        bar.setProgress(current.coerceIn(min.toFloat(), max.toFloat()))
        return UItem.asCustom(item.id, bar).setLinkAlias("snow${item.name.lowercase()}", this)
    }

    private fun formatX(value: Float): CharSequence {
        val scaled = value / 100f
        return String.format(Locale.US, "%.1fx", scaled)
    }

    private fun formatSignedDecimal(value: Float): CharSequence {
        val scaled = value / 100f
        return if (scaled > 0f) String.format(Locale.US, "+%.1f", scaled)
        else String.format(Locale.US, "%.1f", scaled)
    }

    private fun hex(color: Int): String = String.format(Locale.US, "#%06X", color and 0xFFFFFF)

    private fun colorLabel(color: Int): String =
        if (color < 0) getString(R.string.SnowColorDefault) else hex(color)

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > SnowItem.entries.size) return
        when (SnowItem.entries[item.id - 1]) {
            SnowItem.MODE -> showListDialog(item, snowTypes, getString(R.string.SnowType), snowMode.coerceIn(0, 4)) { i ->
                snowMode = i
            }
            SnowItem.COLOR_MODE -> showListDialog(item, colorModes, getString(R.string.SnowColorMode), snowColorMode.coerceIn(0, 2)) { i ->
                snowColorMode = i
            }
            SnowItem.COLOR_HEADER -> pickColor(snowColorHeader) { snowColorHeader = it }
            SnowItem.COLOR_CHAT -> pickColor(snowColorChat) { snowColorChat = it }
            SnowItem.COLOR_CALL -> pickColor(snowColorCall) { snowColorCall = it }
            SnowItem.ZONE_HEADER -> toggleBooleanSettingAndRefresh(item) { snowZoneHeader = it }
            SnowItem.ZONE_CHAT -> toggleBooleanSettingAndRefresh(item) { snowZoneChat = it }
            SnowItem.ZONE_CALL -> toggleBooleanSettingAndRefresh(item) { snowZoneCall = it }
            SnowItem.DEPTH -> toggleBooleanSettingAndRefresh(item) { snowDepth = it }
            else -> {}
        }
    }

    private fun pickColor(initial: Int, apply: (Int) -> Unit) {
        val sheet = ColorPickerBottomSheet(context, resourceProvider)
        val fallback = if (initial < 0) Theme.getColor(Theme.key_windowBackgroundWhiteBlackText) else initial
        sheet.setColor(fallback)
        sheet.setPipetteDelegate(object : ColorPickerBottomSheet.PipetteDelegate {
            override fun onStartColorPipette() {}
            override fun onStopColorPipette() {}
            override fun getContainerView(): ViewGroup? = null
            override fun getSnapshotDrawingView(): View? = null
            override fun onDrawImageOverCanvas(bitmap: Bitmap?, canvas: Canvas?) {}
            override fun isPipetteVisible() = false
            override fun isPipetteAvailable() = false
            override fun onColorSelected(color: Int) {}
        })
        sheet.setColorListener { color ->
            if (initial >= 0 || color != fallback) {
                apply(color)
            }
        }
        sheet.setOnDismissListener(Runnable { listView.adapter?.update(true) })
        sheet.show()
    }

    private fun resetToDefault() {
        snowMode = SnowCustomEffect.MODE_SNOWFLAKE
        snowColorMode = 0
        snowColorHeader = -1
        snowColorChat = -1
        snowColorCall = -1
        snowCycleSpeed = 1f
        snowZoneHeader = true
        snowZoneChat = true
        snowZoneCall = true
        snowDepth = true
        snowWind = 0f
        snowSize = 1f
        snowCount = 100
        snowAlpha = 100
        snowSpeed = 1f
        snowRotationSpeed = 1f
        listView.adapter?.update(true)
    }
}
