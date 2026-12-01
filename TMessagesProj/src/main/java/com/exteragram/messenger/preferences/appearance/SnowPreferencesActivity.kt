/*

 This is the source code of SnowGram for Android.

 SnowGram is a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.exteragram.messenger.*
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.components.AltSeekbar
import com.exteragram.messenger.snow.SnowPreviewView
import com.exteragram.messenger.snow.SnowSettings
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.Components.Paint.ColorPickerBottomSheet
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList
import java.util.Locale
import kotlin.math.roundToInt

private const val SNOW_ITEM_BASE = 500
/** Toolbar action ids live outside the list item range above. */
private const val ITEM_RESET = 1

class SnowPreferencesActivity : BasePreferencesActivity() {

    private enum class Item {
        PREVIEW,
        PARTICLE_TYPE,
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

        val id: Int get() = SNOW_ITEM_BASE + ordinal
    }

    private var previewView: SnowPreviewView? = null
    private var previewContainer: FrameLayout? = null

    private var cycleSpeedSeekbar: AltSeekbar? = null
    private var windSeekbar: AltSeekbar? = null
    private var sizeSeekbar: AltSeekbar? = null
    private var countSeekbar: AltSeekbar? = null
    private var opacitySeekbar: AltSeekbar? = null
    private var fallSpeedSeekbar: AltSeekbar? = null
    private var rotationSpeedSeekbar: AltSeekbar? = null

    private val particleTypeNames: Array<CharSequence> by lazy {
        arrayOf(
            getString(R.string.SnowParticleSnowflakes),
            getString(R.string.SnowParticleSakura),
            getString(R.string.SnowParticleLeaves),
            getString(R.string.SnowParticleOriginal)
        )
    }

    private val colorModeNames: Array<CharSequence> by lazy {
        arrayOf(
            getString(R.string.SnowColorDefault),
            getString(R.string.SnowColorCustom),
            getString(R.string.SnowColorCycling)
        )
    }

    override fun createView(context: Context): View {
        // Same side margins as the other previews in the settings (21dp).
        val preview = SnowPreviewView(context)
        previewView = preview
        previewContainer = FrameLayout(context).apply {
            setPadding(dp(21f), dp(8f), dp(21f), dp(8f))
            addView(preview, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }

        cycleSpeedSeekbar = createSeekbar(
            context, getString(R.string.SnowColorCycleSpeed), "0.2x", "3.0x",
            20, 300, snowCycleSpeed, ::formatMultiplier
        ) { snowCycleSpeed = it }

        windSeekbar = createSeekbar(
            context, getString(R.string.SnowWind), "-1.0", "+1.0",
            -100, 100, snowWind, ::formatSigned
        ) { snowWind = it }

        sizeSeekbar = createSeekbar(
            context, getString(R.string.SnowSize), "0.7x", "2.0x",
            70, 200, snowSize, ::formatMultiplier
        ) { snowSize = it }

        countSeekbar = createSeekbar(
            context, getString(R.string.SnowCount), "10", "300",
            10, 300, snowCount, { it.toString() }
        ) { snowCount = it }

        opacitySeekbar = createSeekbar(
            context, getString(R.string.SnowOpacity), "10%", "100%",
            10, 100, snowAlpha
        ) { snowAlpha = it }

        fallSpeedSeekbar = createSeekbar(
            context, getString(R.string.SnowFallSpeed), "0.2x", "3.0x",
            20, 300, snowFallSpeed, ::formatMultiplier
        ) { snowFallSpeed = it }

        rotationSpeedSeekbar = createSeekbar(
            context, getString(R.string.SnowRotationSpeed), "0.2x", "3.0x",
            20, 300, snowRotationSpeed, ::formatMultiplier
        ) { snowRotationSpeed = it }

        val view = super.createView(context)
        setupActionBar()
        return view
    }

    /** Circular reset button in the toolbar, like the one in the old plugin. */
    private fun setupActionBar() {
        val bar = actionBar ?: return
        bar.menu?.addItem(ITEM_RESET, R.drawable.msg_reset)
        bar.setActionBarMenuOnItemClick(object : ActionBar.ActionBarMenuOnItemClick() {
            override fun onItemClick(id: Int) {
                when (id) {
                    -1 -> finishFragment()
                    ITEM_RESET -> resetSettings()
                }
            }
        })
    }

    override fun getTitle(): String = getString(R.string.SnowSettings)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val mode = snowMode
        val colorMode = snowColorMode
        val colorSupported = SnowSettings.supportsCustomColor()

        previewContainer?.let { container ->
            items.add(UItem.asCustom(Item.PREVIEW.id, container).apply {
                // 150dp card plus the vertical padding of the container.
                intValue = dp(166f)
            })
        }

        items.add(uButton(
            Item.PARTICLE_TYPE.id,
            getString(R.string.SnowParticleType),
            value = particleTypeNames[mode]
        ))

        if (colorSupported) {
            items.add(uButton(
                Item.COLOR_MODE.id,
                getString(R.string.SnowColorMode),
                value = colorModeNames[colorMode]
            ))
            when (colorMode) {
                SnowSettings.COLOR_CUSTOM -> {
                    items.add(colorButton(Item.COLOR_HEADER.id, R.string.SnowColorHeader, SnowSettings.ZONE_HEADER))
                    items.add(colorButton(Item.COLOR_CHAT.id, R.string.SnowColorChat, SnowSettings.ZONE_CHAT))
                    items.add(colorButton(Item.COLOR_CALL.id, R.string.SnowColorCall, SnowSettings.ZONE_CALL))
                }
                SnowSettings.COLOR_CYCLING -> {
                    cycleSpeedSeekbar?.let { items.add(UItem.asCustom(Item.CYCLE_SPEED.id, it)) }
                }
            }
        }

        items.add(UItem.asHeader(getString(R.string.SnowZones)))
        items.add(uCheck(Item.ZONE_HEADER.id, getString(R.string.SnowZoneHeader), snowZoneHeader))
        items.add(uCheck(Item.ZONE_CHAT.id, getString(R.string.SnowZoneChat), snowZoneChat))
        items.add(uCheck(Item.ZONE_CALL.id, getString(R.string.SnowZoneCall), snowZoneCall))

        items.add(UItem.asHeader(getString(R.string.SnowParticles)))
        items.add(uCheck(
            Item.DEPTH.id,
            getString(R.string.SnowDepth),
            snowDepth,
            subtext = getString(R.string.SnowDepthInfo)
        ))
        windSeekbar?.let { items.add(UItem.asCustom(Item.WIND.id, it)) }
        sizeSeekbar?.let { items.add(UItem.asCustom(Item.SIZE.id, it)) }
        countSeekbar?.let { items.add(UItem.asCustom(Item.COUNT.id, it)) }
        opacitySeekbar?.let { items.add(UItem.asCustom(Item.OPACITY.id, it)) }
        fallSpeedSeekbar?.let { items.add(UItem.asCustom(Item.FALL_SPEED.id, it)) }
        rotationSpeedSeekbar?.let { items.add(UItem.asCustom(Item.ROTATION_SPEED.id, it)) }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            Item.PARTICLE_TYPE.id -> showListDialog(
                item, particleTypeNames, getString(R.string.SnowParticleType), snowMode
            ) { index ->
                snowMode = index
                previewView?.restart()
            }

            Item.COLOR_MODE.id -> showListDialog(
                item, colorModeNames, getString(R.string.SnowColorMode), snowColorMode
            ) { index ->
                snowColorMode = index
                previewView?.restart()
            }

            Item.COLOR_HEADER.id -> pickColor(SnowSettings.ZONE_HEADER)
            Item.COLOR_CHAT.id -> pickColor(SnowSettings.ZONE_CHAT)
            Item.COLOR_CALL.id -> pickColor(SnowSettings.ZONE_CALL)

            Item.ZONE_HEADER.id -> toggleBooleanSettingAndRefresh(item) { snowZoneHeader = it }
            Item.ZONE_CHAT.id -> toggleBooleanSettingAndRefresh(item) { snowZoneChat = it }
            Item.ZONE_CALL.id -> toggleBooleanSettingAndRefresh(item) { snowZoneCall = it }
            Item.DEPTH.id -> {
                toggleBooleanSettingAndRefresh(item) { snowDepth = it }
                previewView?.restart()
            }
        }
    }

    private fun resetSettings() {
        SnowSettings.resetToDefaults()
        reloadSeekbars()
        previewView?.restart()
        listView.adapter?.update(true)
    }

    private fun reloadSeekbars() {
        cycleSpeedSeekbar?.setProgress(snowCycleSpeed.toFloat())
        windSeekbar?.setProgress(snowWind.toFloat())
        sizeSeekbar?.setProgress(snowSize.toFloat())
        countSeekbar?.setProgress(snowCount.toFloat())
        opacitySeekbar?.setProgress(snowAlpha.toFloat())
        fallSpeedSeekbar?.setProgress(snowFallSpeed.toFloat())
        rotationSpeedSeekbar?.setProgress(snowRotationSpeed.toFloat())
    }

    private fun colorButton(id: Int, titleRes: Int, zone: Int): UItem =
        uButton(id, getString(titleRes), value = formatColor(SnowSettings.zoneColor(zone)))

    private fun formatColor(color: Int): CharSequence =
        String.format(Locale.US, "#%06X", color and 0xFFFFFF)

    private fun formatPercent(value: Int): CharSequence = "$value%"

    private fun formatMultiplier(value: Int): CharSequence =
        String.format(Locale.US, "%.1fx", value / 100f)

    private fun formatSigned(value: Int): CharSequence =
        String.format(Locale.US, "%+.1f", value / 100f)

    private fun createSeekbar(
        context: Context,
        title: String,
        left: String,
        right: String,
        min: Int,
        max: Int,
        value: Int,
        format: (Int) -> CharSequence = ::formatPercent,
        onChanged: (Int) -> Unit
    ): AltSeekbar {
        val seekbar = object : AltSeekbar(context, { progress ->
            onChanged(snap(progress, min, max))
        }, min, max, title, left, right) {
            override fun getTextForHeader(): CharSequence = format(snap(currentValue, min, max))
        }
        seekbar.setProgress(value.toFloat())
        return seekbar
    }

    /**
     * The slider thumb never reports the very end of its range (dragging all the way
     * right gives ~199 of 200), so values a hair away from an edge are snapped to it.
     */
    private fun snap(value: Float, min: Int, max: Int): Int = when {
        value >= max - 0.75f -> max
        value <= min + 0.75f -> min
        else -> value.roundToInt().coerceIn(min, max)
    }

    private fun pickColor(zone: Int) {
        val activity = parentActivity ?: return
        ColorPickerBottomSheet(activity, resourceProvider)
            .setColor(SnowSettings.zoneColor(zone))
            .setPipetteDelegate(object : ColorPickerBottomSheet.PipetteDelegate {
                override fun onStartColorPipette() {}
                override fun onStopColorPipette() {}
                override fun getContainerView(): ViewGroup? = null
                override fun getSnapshotDrawingView(): View? = null
                override fun onDrawImageOverCanvas(bitmap: Bitmap?, canvas: Canvas?) {}
                override fun isPipetteVisible(): Boolean = false
                override fun isPipetteAvailable(): Boolean = false
                override fun onColorSelected(color: Int) {}
            })
            .setColorListener { color ->
                SnowSettings.setZoneColor(zone, color)
                listView.adapter?.update(true)
            }
            .show()
    }
}
