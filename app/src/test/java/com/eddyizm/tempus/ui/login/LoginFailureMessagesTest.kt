package com.eddyizm.tempus.ui.login

import com.eddyizm.tempus.R
import com.eddyizm.tempus.repository.LoginFailureException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class LoginFailureMessagesTest {

    private val httpsAddress = "https://music.example.com"
    private val httpAddress = "http://192.168.1.5:4533"
    private val unauthorized = LoginFailureException.forHttpCode(401)
    private val unreadableReply =
        LoginFailureException(LoginFailureException.Reason.UNREADABLE_REPLY, "Expected BEGIN_OBJECT but was STRING")

    @Test
    fun http401WithBasicAuthOffPointsToTheBasicAuthSwitch() {
        for (pingedAddress in listOf(httpsAddress, httpAddress, null)) {
            assertEquals(
                R.string.la_server_toast_unauthorized_basic_auth_off,
                LoginFailureMessages.forFailure(unauthorized, isBasicAuth = false, pingedAddress = pingedAddress)
            )
        }
    }

    @Test
    fun http401WithBasicAuthOnOverHttpsPointsToTheProxyLogin() {
        assertEquals(
            R.string.la_server_toast_unauthorized_basic_auth_on,
            LoginFailureMessages.forFailure(unauthorized, isBasicAuth = true, pingedAddress = httpsAddress)
        )
    }

    @Test
    fun http401WithBasicAuthOnOverHttpSaysBasicAuthWasNotSent() {
        for (pingedAddress in listOf(httpAddress, null)) {
            assertEquals(
                R.string.la_server_toast_unauthorized_basic_auth_not_sent,
                LoginFailureMessages.forFailure(unauthorized, isBasicAuth = true, pingedAddress = pingedAddress)
            )
        }
    }

    @Test
    fun anUnreadableReplyHasOneMessageWhateverTheSwitchAndAddress() {
        for (isBasicAuth in listOf(false, true)) {
            for (pingedAddress in listOf(httpsAddress, httpAddress)) {
                assertEquals(
                    R.string.la_server_toast_unreadable_reply,
                    LoginFailureMessages.forFailure(unreadableReply, isBasicAuth, pingedAddress)
                )
            }
        }
    }

    @Test
    fun anotherHttpCodeHasNoMessage() {
        for (isBasicAuth in listOf(false, true)) {
            assertNull(LoginFailureMessages.forFailure(LoginFailureException.forHttpCode(403), isBasicAuth, httpsAddress))
            assertNull(LoginFailureMessages.forFailure(LoginFailureException.forHttpCode(500), isBasicAuth, httpsAddress))
        }
    }

    @Test
    fun aSubsonicErrorHasNoMessage() {
        for (isBasicAuth in listOf(false, true)) {
            assertNull(LoginFailureMessages.forFailure(Exception("40 - Wrong username or password"), isBasicAuth, httpsAddress))
        }
    }

    @Test
    fun aNetworkFailureHasNoMessage() {
        for (isBasicAuth in listOf(false, true)) {
            assertNull(LoginFailureMessages.forFailure(IOException("timeout"), isBasicAuth, httpsAddress))
        }
    }
}
