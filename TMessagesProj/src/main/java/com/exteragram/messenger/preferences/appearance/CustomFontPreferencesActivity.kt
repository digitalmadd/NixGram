/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.appearance

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.view.View
import com.exteragram.messenger.customFontEnabled
import com.exteragram.messenger.customFontId
import com.exteragram.messenger.customFontName
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.chats.components.MessagesPreviewCell
import com.exteragram.messenger.utils.ui.CustomFont
import com.exteragram.messenger.utils.ui.CustomFontViews
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.ItemOptions
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.io.File
import java.util.ArrayList

class CustomFontPreferencesActivity : BasePreferencesActivity() {

    enum class FontItem(val id: Int) {
        SYSTEM(1),
        ROBOTO(2),
        INTER(3),
        ONEST(4),
        MANROPE(5),
        RUBIK(6),
        NUNITO(7),
        CUSTOM(8),
        ADD(9)
    }

    private var fontPreviewCell: MessagesPreviewCell? = null

    override fun getTitle(): String = getString(R.string.FontSettingsTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val preview = fontPreviewCell ?: MessagesPreviewCell(context, parentLayout, MessagesPreviewCell.TYPE_SINGLE).also { fontPreviewCell = it }
        items.add(UItem.asCustom(0, preview))
        items.add(UItem.asHeader(getString(R.string.FontSettingsHeader)))
        val currentId = CustomFont.getEffectiveFontId()
        items.add(UItem.asRadio(FontItem.SYSTEM.id, getString(R.string.FontSystem)).setChecked(CustomFont.FONT_ID_SYSTEM == currentId))
        listOf(FontItem.ROBOTO, FontItem.INTER, FontItem.ONEST, FontItem.MANROPE, FontItem.RUBIK, FontItem.NUNITO).forEach { item ->
            val id = fontIdFor(item) ?: return@forEach
            items.add(UItem.asRadio(item.id, CustomFont.getFontNameForId(id)).setChecked(id == currentId))
        }
        if (CustomFont.hasFont()) {
            val customName = CustomFont.getCustomFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFont)
            items.add(UItem.asRadio(FontItem.CUSTOM.id, customName).setChecked(CustomFont.FONT_ID_CUSTOM == currentId))
        }
        items.add(uButton(FontItem.ADD.id, getString(R.string.FontAdd), R.drawable.msg_add, linkAlias = "customFontPick"))
        items.add(UItem.asShadow(getString(R.string.FontInfo)))
    }

    private fun fontIdFor(item: FontItem): String? = when (item) {
        FontItem.SYSTEM -> CustomFont.FONT_ID_SYSTEM
        FontItem.ROBOTO -> CustomFont.FONT_ID_ROBOTO
        FontItem.INTER -> CustomFont.FONT_ID_INTER
        FontItem.ONEST -> CustomFont.FONT_ID_ONEST
        FontItem.MANROPE -> CustomFont.FONT_ID_MANROPE
        FontItem.RUBIK -> CustomFont.FONT_ID_RUBIK
        FontItem.NUNITO -> CustomFont.FONT_ID_NUNITO
        FontItem.CUSTOM -> CustomFont.FONT_ID_CUSTOM
        FontItem.ADD -> null
        else -> null
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id < FontItem.SYSTEM.id || item.id > FontItem.ADD.id) return
        val clicked = FontItem.entries.firstOrNull { it.id == item.id } ?: return
        when (clicked) {
            FontItem.CUSTOM -> applyFontId(CustomFont.FONT_ID_CUSTOM)
            FontItem.ADD -> pickFontFile()
            else -> fontIdFor(clicked)?.let { applyFontId(it) }
        }
    }

    override fun onLongClick(item: UItem, view: View, position: Int, x: Float, y: Float): Boolean {
        if (item.id == FontItem.CUSTOM.id && CustomFont.hasFont()) {
            ItemOptions.makeOptions(this, view).apply {
                add(R.drawable.msg_delete, getString(R.string.CustomFontDelete), true) { confirmDelete() }
                setScrimViewBackground(listView.getClipBackground(view))
                setDismissOnMoveOutside(true)
                show()
            }
            return true
        }
        return super.onLongClick(item, view, position, x, y)
    }

    private fun pickFontFile() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "*/*"
            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "font/ttf", "font/otf", "font/ttc",
                "application/font-sfnt", "application/x-font-ttf", "application/x-font-opentype",
                "application/octet-stream"
            ))
            startActivityForResult(intent, PICK_REQUEST)
        } catch (e: Exception) {
            FileLog.e(e)
        }
    }

    override fun onActivityResultFragment(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResultFragment(requestCode, resultCode, data)
        if (requestCode != PICK_REQUEST || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        if (saveFont(uri)) {
            customFontId = CustomFont.FONT_ID_CUSTOM
            customFontEnabled = true
            customFontName = queryDisplayName(uri) ?: uri.lastPathSegment ?: CustomFont.getFontName()
            applyFontId(CustomFont.FONT_ID_CUSTOM)
        } else {
            BulletinFactory.of(this).createErrorBulletin(getString(R.string.CustomFontLoadError)).show()
        }
    }

    private fun saveFont(uri: Uri): Boolean {
        val target = CustomFont.getFontFile() ?: return false
        val tmp = File(target.parentFile, target.name + ".tmp")
        try {
            tmp.delete()
            context.contentResolver.openInputStream(uri).use { input ->
                if (input == null) return false
                tmp.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (!tmp.exists() || tmp.length() <= 0 || !CustomFont.isUsableFile(tmp)) {
                tmp.delete()
                return false
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return false
            }
        } catch (e: Exception) {
            FileLog.e(e)
            tmp.delete()
            return false
        }
        CustomFont.reload()
        return CustomFont.hasFont()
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

    private fun confirmDelete() {
        val fontName = CustomFont.getCustomFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFont)
        val dialog = AlertDialog.Builder(context)
            .setTitle(getString(R.string.FontDeleteTitle))
            .setMessage(formatString(R.string.FontDeleteInfo, fontName))
            .setPositiveButton(getString(R.string.Delete)) { _, _ ->
                CustomFont.getFontFile()?.delete()
                customFontEnabled = false
                customFontName = ""
                customFontId = CustomFont.FONT_ID_SYSTEM
                applyFontId(CustomFont.FONT_ID_SYSTEM)
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .create()
        dialog.redPositive()
        showDialog(dialog)
    }

    private fun applyFontId(id: String) {
        val isCustom = CustomFont.FONT_ID_CUSTOM == id
        customFontEnabled = isCustom
        customFontId = id
        CustomFont.reload()
        Theme.createCommonMessageResources()
        fontPreviewCell?.refreshMessages(true)
        CustomFontViews.refreshAll(parentActivity)
        listView.adapter?.update(true)
        showFontRestartBulletin()
    }

    private fun showFontRestartBulletin() {
        BulletinFactory.of(this)
            .createSimpleBulletin(
                R.raw.info,
                getString(R.string.FontRestartInfo),
                getString(R.string.FontRestartAction),
                5000
            ) { restartNow() }
            .show()
    }

    private fun restartNow() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        val mainIntent = Intent.makeRestartActivityTask(intent.component)
        mainIntent.setPackage(context.packageName)
        context.startActivity(mainIntent)
        Runtime.getRuntime().exit(0)
    }

    companion object {
        private const val PICK_REQUEST = 41278
    }
}
