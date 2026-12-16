package com.eddyizm.tempus.ui.login

import androidx.annotation.StringRes
import com.eddyizm.tempus.R
import com.eddyizm.tempus.repository.LoginFailureException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object LoginFailureMessages {
    @JvmStatic
    @StringRes
    fun forFailure(failure: Exception, isBasicAuth: Boolean, pingedAddress: String?): Int? =
        when ((failure as? LoginFailureException)?.reason) {
            LoginFailureException.Reason.HTTP_UNAUTHORIZED ->
                if (!isBasicAuth) {
                    R.string.la_server_toast_unauthorized_basic_auth_off
                } else if (pingedAddress?.toHttpUrlOrNull()?.isHttps == true) {
                    R.string.la_server_toast_unauthorized_basic_auth_on
                } else {
                    R.string.la_server_toast_unauthorized_basic_auth_not_sent
                }
            LoginFailureException.Reason.UNREADABLE_REPLY -> R.string.la_server_toast_unreadable_reply
            null -> null
        }
}
