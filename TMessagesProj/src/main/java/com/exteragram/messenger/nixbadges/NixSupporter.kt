/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.nixbadges

import com.google.gson.annotations.SerializedName

/**
 * One NixGram supporter entry from `nixgram/supporters.json`.
 *
 * The schema is deliberately close to exteraGram's profile DTO, but the data
 * lives in our own file and is never mixed with [com.exteragram.messenger.badges.BadgesController].
 */
data class NixSupporter(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("role")
    val role: String? = null,
    @SerializedName("number")
    val number: Int? = null,
    @SerializedName("badgeDocumentId")
    val badgeDocumentId: Long? = null,
    @SerializedName("badgeText")
    val badgeText: String? = null,
    @SerializedName("since")
    val since: Long? = null,
    @SerializedName("until")
    val until: Long? = null
) {

    val normalizedRole: String
        get() = role?.lowercase() ?: ROLE_SUPPORTER

    val normalizedBadgeDocumentId: Long
        get() = badgeDocumentId ?: 0L

    val normalizedUntil: Long
        get() = until ?: 0L

    companion object {
        const val ROLE_SUPPORTER = "supporter"
        const val ROLE_DEVELOPER = "developer"
        const val ROLE_CONTRIBUTOR = "contributor"
    }
}

/** Root object of `nixgram/supporters.json`. */
data class NixSupportersPayload(
    @SerializedName("version")
    val version: Int? = null,
    @SerializedName("updatedAt")
    val updatedAt: Long? = null,
    @SerializedName("badgeDocumentId")
    val badgeDocumentId: Long? = null,
    @SerializedName("donationUrl")
    val donationUrl: String? = null,
    @SerializedName("supporters")
    val supporters: List<NixSupporter>? = null
)

/** Values shared by every supporter, overridable per entry. */
data class NixBadgesConfig(
    val badgeDocumentId: Long = 0L,
    val donationUrl: String = ""
)
