package com.aistudio.lifetrackhub.data

/**
 * Temporary switch for the sign-in page.
 * false = the app opens directly; without an account, data stays on this device.
 * true  = the Google sign-in page is shown again.
 */
object AuthMode {
    const val LOGIN_REQUIRED = false
    const val GUEST_USER_ID = "local_guest"

    /** Id the app should use for stored data, or null when the sign-in page must be shown. */
    fun activeUserId(signedInUid: String?, loginRequired: Boolean = LOGIN_REQUIRED): String? =
        signedInUid ?: GUEST_USER_ID.takeUnless { loginRequired }

    fun isGuest(userId: String): Boolean = userId == GUEST_USER_ID
}
