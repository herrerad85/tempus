package com.eddyizm.tempus.repository

import com.eddyizm.tempus.subsonic.base.ApiResponse
import com.google.gson.GsonBuilder
import com.google.gson.JsonIOException
import com.google.gson.JsonParseException
import com.google.gson.JsonSyntaxException
import com.google.gson.stream.MalformedJsonException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.EOFException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class LoginFailureExceptionTest {

    private fun convertPing(body: String, mediaType: String): Throwable {
        val retrofit = Retrofit.Builder().baseUrl("https://localhost/rest/").build()
        val converter = GsonConverterFactory.create(GsonBuilder().setLenient().create())
            .responseBodyConverter(ApiResponse::class.java, emptyArray(), retrofit)!!
        try {
            converter.convert(body.toResponseBody(mediaType.toMediaType()))
        } catch (failure: Throwable) {
            return failure
        }
        throw AssertionError("the converter read \"$body\"")
    }

    @Test
    fun http401IsUnauthorizedWithTheCodeAsMessage() {
        val failure = LoginFailureException.forHttpCode(401)

        assertEquals(LoginFailureException.Reason.HTTP_UNAUTHORIZED, (failure as LoginFailureException).reason)
        assertEquals("401", failure.message)
    }

    @Test
    fun otherHttpCodesKeepAPlainExceptionWithTheCode() {
        for (code in listOf(400, 403, 404, 407, 500, 502, 504)) {
            val failure = LoginFailureException.forHttpCode(code)

            assertEquals(Exception::class.java, failure.javaClass)
            assertEquals(code.toString(), failure.message)
        }
    }

    @Test
    fun gsonReadFailuresAreUnreadableReplies() {
        assertTrue(LoginFailureException.isUnreadableReply(JsonParseException("x")))
        assertTrue(LoginFailureException.isUnreadableReply(JsonSyntaxException("x")))
        assertTrue(LoginFailureException.isUnreadableReply(JsonIOException("x")))
        assertTrue(LoginFailureException.isUnreadableReply(MalformedJsonException("x")))
    }

    @Test
    fun networkFailuresAreNotUnreadableReplies() {
        assertFalse(LoginFailureException.isUnreadableReply(IOException("x")))
        assertFalse(LoginFailureException.isUnreadableReply(SocketTimeoutException("x")))
        assertFalse(LoginFailureException.isUnreadableReply(UnknownHostException("x")))
        assertFalse(LoginFailureException.isUnreadableReply(IllegalArgumentException("x")))
    }

    @Test
    fun anXmlPingReplyFailsAsAJsonSyntaxException() {
        val failure = convertPing(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<subsonic-response xmlns=\"http://subsonic.org/restapi\" status=\"ok\" version=\"1.16.1\"/>",
            "text/xml"
        )

        assertEquals(JsonSyntaxException::class.java, failure.javaClass)
        assertTrue(LoginFailureException.isUnreadableReply(failure))
    }

    @Test
    fun anHtmlPingReplyFailsAsAJsonSyntaxException() {
        val failure = convertPing(
            "<!DOCTYPE html>\n<html><head><title>Sign in</title></head><body><form method=\"post\"></form></body></html>",
            "text/html"
        )

        assertEquals(JsonSyntaxException::class.java, failure.javaClass)
        assertTrue(LoginFailureException.isUnreadableReply(failure))
    }

    @Test
    fun aMalformedJsonPingReplyFailsAsAMalformedJsonException() {
        val failure = convertPing("{\"subsonic-response\" 1}", "application/json")

        assertEquals(MalformedJsonException::class.java, failure.javaClass)
        assertTrue(LoginFailureException.isUnreadableReply(failure))
    }

    @Test
    fun anEmptyPingReplyFailsAsAnEofException() {
        val failure = convertPing("", "application/json")

        assertEquals(EOFException::class.java, failure.javaClass)
        assertTrue(LoginFailureException.isUnreadableReply(failure))
    }
}
