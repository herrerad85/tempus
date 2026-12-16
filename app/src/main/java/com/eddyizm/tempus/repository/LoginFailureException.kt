package com.eddyizm.tempus.repository

import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.EOFException
import java.net.HttpURLConnection

class LoginFailureException(val reason: Reason, message: String?) : Exception(message) {

    enum class Reason { HTTP_UNAUTHORIZED, UNREADABLE_REPLY }

    companion object {
        @JvmStatic
        fun forHttpCode(code: Int): Exception =
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                LoginFailureException(Reason.HTTP_UNAUTHORIZED, code.toString())
            } else {
                Exception(code.toString())
            }

        @JvmStatic
        fun isUnreadableReply(failure: Throwable): Boolean =
            failure is JsonParseException || failure is MalformedJsonException || failure is EOFException
    }
}
