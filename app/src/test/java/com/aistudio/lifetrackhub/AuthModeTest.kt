package com.aistudio.lifetrackhub

import com.aistudio.lifetrackhub.data.AuthMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthModeTest {
    @Test
    fun signedInUserKeepsOwnId() {
        assertEquals("abc", AuthMode.activeUserId("abc", loginRequired = false))
        assertEquals("abc", AuthMode.activeUserId("abc", loginRequired = true))
    }

    @Test
    fun appOpensAsGuestWhenLoginIsOff() {
        assertEquals(AuthMode.GUEST_USER_ID, AuthMode.activeUserId(null, loginRequired = false))
    }

    @Test
    fun signInPageIsShownWhenLoginIsOn() {
        assertNull(AuthMode.activeUserId(null, loginRequired = true))
    }
}
