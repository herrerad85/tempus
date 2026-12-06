package com.eddyizm.tempus.repository

import com.eddyizm.tempus.repository.PendingScrobbleRepository.Outcome
import com.eddyizm.tempus.subsonic.models.Error
import com.eddyizm.tempus.subsonic.models.ResponseStatus
import com.eddyizm.tempus.subsonic.models.SubsonicResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingScrobbleRepositoryTest {

    private fun failedWith(code: Int?) = SubsonicResponse().apply {
        status = ResponseStatus.FAILED
        error = Error().apply { this.code = code }
    }

    @Test
    fun anOkResponseSendsThePlay() {
        val response = SubsonicResponse().apply { status = ResponseStatus.OK }
        assertEquals(Outcome.SENT, PendingScrobbleRepository.outcomeOf(true, response))
    }

    @Test
    fun anHttpErrorKeepsThePlay() {
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOf(false, null))
    }

    @Test
    fun anEmptyBodyKeepsThePlay() {
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOf(true, null))
    }

    @Test
    fun anAuthenticationRefusalKeepsThePlay() {
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOf(true, failedWith(40)))
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOf(true, failedWith(44)))
    }

    @Test
    fun anyOtherRefusalDropsThePlay() {
        assertEquals(Outcome.REFUSED, PendingScrobbleRepository.outcomeOf(true, failedWith(70)))
        assertEquals(Outcome.REFUSED, PendingScrobbleRepository.outcomeOf(true, failedWith(50)))
        assertEquals(Outcome.REFUSED, PendingScrobbleRepository.outcomeOf(true, failedWith(null)))
    }

    @Test
    fun aFirstSendAnsweredFromTheCacheKeepsThePlay() {
        val response = SubsonicResponse().apply { status = ResponseStatus.OK }
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOfFirstSend(false, true, response))
    }

    @Test
    fun aFirstSendFromTheServerIsJudgedLikeAReplay() {
        val response = SubsonicResponse().apply { status = ResponseStatus.OK }
        assertEquals(Outcome.SENT, PendingScrobbleRepository.outcomeOfFirstSend(true, true, response))
        assertEquals(Outcome.KEPT, PendingScrobbleRepository.outcomeOfFirstSend(true, true, failedWith(40)))
        assertEquals(Outcome.REFUSED, PendingScrobbleRepository.outcomeOfFirstSend(true, true, failedWith(70)))
    }
}
