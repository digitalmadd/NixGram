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
import com.exteragram.messenger.customFontName
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.utils.ui.CustomFont
import com.exteragram.messenger.utils.ui.CustomFontViews
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.io.File
import java.util.ArrayList

class CustomFontPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        ENABLED,
        PICK,
        DELETE;
    }

    override fun getTitle(): String = getString(R.string.CustomFont)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.CustomFont)))
        items.add(
            uCheck(
                Item.ENABLED,
                getString(R.string.CustomFont),
                customFontEnabled && CustomFont.hasFont(),
                subtext = getString(R.string.CustomFontInfo),
                linkAlias = "customFont"
            )
        )
        items.add(
            uButton(
                Item.PICK,
                getString(R.string.CustomFontPick),
                icon = R.drawable.msg_media,
                value = CustomFont.getFontName().takeIf { it.isNotEmpty() } ?: getString(R.string.CustomFontNotSelected),
                linkAlias = "customFontPick"
            )
        )
        if (CustomFont.hasFont()) {
            items.add(uButton(Item.DELETE, getString(R.string.CustomFontDelete), icon = R.drawable.msg_delete, red = true))
        }
        items.add(UItem.asShadow(getString(R.string.CustomFontRestart)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > Item.entries.size) return
        when (Item.entries[item.id - 1]) {
            Item.ENABLED -> {
                if (!CustomFont.hasFont()) {
                    pickFontFile()
                    return
                }
                toggleBooleanSettingAndRefresh(item) { customFontEnabled = it }
                applyNow()
            }
            Item.PICK -> pickFontFile()
            Item.DELETE -> confirmDelete()
        }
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
            customFontName = queryDisplayName(uri) ?: uri.lastPathSegment ?: ""
            customFontEnabled = true
            applyNow()
            listView.adapter?.update(true)
            BulletinFactory.of(this).createSimpleBulletin(R.raw.info, getString(R.string.CustomFontLoaded)).show()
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
        showDialog(
            org.telegram.ui.ActionBar.AlertDialog.Builder(context)
                .setTitle(getString(R.string.CustomFontDelete))
                .setMessage(getString(R.string.CustomFontDeleteInfo))
                .setPositiveButton(getString(R.string.CustomFontDelete)) { _, _ ->
                    CustomFont.getFontFile()?.delete()
                    customFontEnabled = false
                    customFontName = ""
                    CustomFont.reload()
                    Theme.createCommonMessageResources()
                    applyNow()
                    listView.adapter?.update(true)
                }
                .setNegativeButton(getString(R.string.Cancel), null)
                .create()
        )
    }

    private fun applyNow() {
        CustomFont.invalidate()
        CustomFont.reload()
        Theme.createCommonMessageResources()
        parentLayout?.rebuildFragments(0)
        CustomFontViews.refreshAll(parentActivity)
    }

    companion object {
        private const val PICK_REQUEST = 41278
    }
}
