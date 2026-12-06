/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.nixbadges

import android.content.Context
import com.exteragram.messenger.api.dto.BadgeDTO
import com.exteragram.messenger.utils.backgroundScope
import com.exteragram.messenger.utils.network.ExteraHttpClient
import com.google.gson.Gson
import kotlinx.coroutines.launch
import okhttp3.Request
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Independent NixGram supporter source.
 *
 * It reads `nixgram/supporters.json` from the repository, caches the last good
 * copy in SharedPreferences and falls back to an empty list when the network is
 * unavailable. exteraGram's own [com.exteragram.messenger.badges.BadgesController]
 * is never modified or written to.
 */
object NixBadgesController {

    private const val PREFS_NAME = "nixbadges"
    private const val KEY_PAYLOAD = "payload"
    private const val KEY_ETAG = "etag"
    private const val KEY_LAST_SYNC = "last_sync"

    private const val SYNC_INTERVAL_MS = 10 * 60 * 1000L
    private const val REMOTE_URL = "https://raw.githubusercontent.com/digitalmadd/NixGram/main/nixgram/supporters.json"
    private const val FALLBACK_JSON = """{"version":1,"updatedAt":0,"badgeDocumentId":0,"donationUrl":"","supporters":[]}"""

    private val gson = Gson()
    private val scope = backgroundScope()
    private val loaded = AtomicBoolean(false)
    private val syncStarted = AtomicBoolean(false)
    private val syncing = AtomicBoolean(false)

    private val prefs by lazy {
        ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Volatile
    private var config = NixBadgesConfig()

    @Volatile
    private var supporters: Map<Long, NixSupporter> = emptyMap()

    /** Loads the cached list once and starts one background refresh. */
    @JvmStatic
    fun ensureLoaded() {
        if (!loaded.compareAndSet(false, true)) return
        val cached = prefs.getString(KEY_PAYLOAD, null)
        load(cached ?: FALLBACK_JSON)
        if (syncStarted.compareAndSet(false, true)) {
            scope.launch { sync(false) }
        }
    }

    /** Refreshes the list from GitHub. Throttled unless [force] is true. */
    @JvmStatic
    @JvmOverloads
    fun refresh(force: Boolean = false) {
        ensureLoaded()
        scope.launch { sync(force) }
    }

    @JvmStatic
    fun getSupporter(id: Long): NixSupporter? {
        ensureLoaded()
        val supporter = supporters[id] ?: return null
        val until = supporter.normalizedUntil
        if (until > 0L && until <= nowSeconds()) return null
        return supporter
    }

    @JvmStatic
    fun isSupporter(id: Long): Boolean = getSupporter(id) != null

    @JvmStatic
    fun getNumber(id: Long): Int? = getSupporter(id)?.number

    @JvmStatic
    fun formatNumber(number: Int): String = "#$number"

    @JvmStatic
    fun getBadge(peer: TLObject?): BadgeDTO? = when (peer) {
        is TLRPC.User -> getBadge(peer.id)
        else -> null
    }

    /**
     * Returns the badge for a supporter, or null when no custom-emoji document
     * is configured yet. A null result lets the eTG badge show through.
     */
    @JvmStatic
    fun getBadge(id: Long): BadgeDTO? {
        val supporter = getSupporter(id) ?: return null
        val documentId = supporter.normalizedBadgeDocumentId.takeIf { it > 0L }
            ?: config.badgeDocumentId.takeIf { it > 0L }
            ?: return null
        return BadgeDTO(documentId, supporter.badgeText)
    }

    @JvmStatic
    fun getDonationUrl(): String = config.donationUrl

    @JvmStatic
    fun getDefaultBadgeDocumentId(): Long = config.badgeDocumentId

    private fun load(raw: String) {
        try {
            val payload = gson.fromJson(raw, NixSupportersPayload::class.java)
            if (payload != null) apply(payload)
        } catch (t: Throwable) {
            FileLog.e(t)
        }
    }

    private fun apply(payload: NixSupportersPayload) {
        val entries = payload.supporters.orEmpty()
            .filter { it.id > 0L }
            .map { it.copy(role = it.role?.lowercase()) }
        supporters = entries.associateBy { it.id }
        config = NixBadgesConfig(
            badgeDocumentId = payload.badgeDocumentId?.takeIf { it > 0L } ?: 0L,
            donationUrl = payload.donationUrl?.trim().orEmpty()
        )
    }

    private fun sync(force: Boolean) {
        ensureLoaded()
        if (!syncing.compareAndSet(false, true)) return
        try {
            val now = System.currentTimeMillis()
            if (!force && now - prefs.getLong(KEY_LAST_SYNC, 0L) < SYNC_INTERVAL_MS) {
                return
            }

            val requestBuilder = Request.Builder()
                .url(REMOTE_URL)
                .header("Accept", "application/json")
            val etag = prefs.getString(KEY_ETAG, null)
            if (!force && !etag.isNullOrEmpty()) {
                requestBuilder.header("If-None-Match", etag)
            }

            ExteraHttpClient.client.newCall(requestBuilder.build()).execute().use { response ->
                when {
                    response.code == 304 -> {
                        markSynced(now)
                    }
                    !response.isSuccessful -> {
                        FileLog.e("NixBadges: HTTP ${response.code}")
                    }
                    else -> {
                        val body = response.body?.string()
                        if (!body.isNullOrEmpty()) {
                            val payload = gson.fromJson(body, NixSupportersPayload::class.java)
                            if (payload != null) {
                                apply(payload)
                                prefs.edit()
                                    .putString(KEY_PAYLOAD, body)
                                    .putString(KEY_ETAG, response.header("ETag"))
                                    .putLong(KEY_LAST_SYNC, now)
                                    .apply()
                                notifyChanged()
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            FileLog.e(t)
        } finally {
            syncing.set(false)
        }
    }

    private fun markSynced(time: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, time).apply()
    }

    private fun notifyChanged() {
        AndroidUtilities.runOnUIThread {
            for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                if (UserConfig.getInstance(account).isClientActivated) {
                    NotificationCenter.getInstance(account).postNotificationName(
                        NotificationCenter.updateInterfaces,
                        MessagesController.UPDATE_MASK_EMOJI_STATUS
                    )
                }
            }
        }
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L
}
