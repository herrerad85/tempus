package com.eddyizm.tempus.repository

import android.util.Log
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.App
import com.eddyizm.tempus.database.AppDatabase
import com.eddyizm.tempus.database.dao.PendingScrobbleDao
import com.eddyizm.tempus.model.PendingScrobble
import com.eddyizm.tempus.subsonic.base.ApiResponse
import com.eddyizm.tempus.subsonic.models.ResponseStatus
import com.eddyizm.tempus.subsonic.models.SubsonicResponse
import com.eddyizm.tempus.util.Preferences
import retrofit2.Response
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Plays that could not reach the server, kept per server and sent as scrobbles with the time they
 * were played once it answers again.
 */
object PendingScrobbleRepository {
    private const val TAG = "PendingScrobbles"
    private val executor = Executors.newSingleThreadExecutor()
    private val flushQueued = AtomicBoolean()

    @VisibleForTesting
    internal enum class Outcome { SENT, REFUSED, KEPT }

    @OptIn(markerClass = [UnstableApi::class])
    private fun dao(): PendingScrobbleDao = AppDatabase.getInstance().pendingScrobbleDao()

    @JvmStatic
    fun add(songId: String?, serverId: String?, playedAt: Long) {
        if (songId == null || serverId == null) return
        executor.execute { dao().insert(PendingScrobble(0, serverId, songId, playedAt)) }
    }

    @JvmStatic
    fun afterFirstSend(response: Response<ApiResponse>, songId: String?, serverId: String?, playedAt: Long, keepIfLost: Boolean) {
        val fromNetwork = response.raw().networkResponse != null
        when (outcomeOfFirstSend(fromNetwork, response.isSuccessful, response.body()?.subsonicResponse)) {
            Outcome.KEPT -> if (keepIfLost) add(songId, serverId, playedAt)
            Outcome.REFUSED -> {
                if (keepIfLost) Log.w(TAG, "Server refused the play of $songId")
                flush()
            }
            Outcome.SENT -> flush()
        }
    }

    @JvmStatic
    fun forgetServer(serverId: String) {
        executor.execute { dao().deleteForServer(serverId) }
    }

    @JvmStatic
    fun flush() {
        if (!flushQueued.compareAndSet(false, true)) return
        executor.execute {
            flushQueued.set(false)
            val serverId = Preferences.getServerId() ?: return@execute
            for (pending in dao().getForServer(serverId)) {
                if (serverId != Preferences.getServerId()) return@execute
                val outcome = send(pending)
                if (outcome == Outcome.KEPT) return@execute
                if (outcome == Outcome.REFUSED) Log.w(TAG, "Server refused a pending scrobble of ${pending.songId}")
                dao().delete(pending)
            }
        }
    }

    private fun send(pending: PendingScrobble): Outcome {
        return try {
            val response = App.getSubsonicClientInstance(false)
                .mediaAnnotationClient
                .scrobblePlayedAt(pending.songId, pending.playedAt)
                .execute()
            outcomeOf(response.isSuccessful, response.body()?.subsonicResponse)
        } catch (e: Exception) {
            Log.d(TAG, "Pending scrobbles wait for the server", e)
            Outcome.KEPT
        }
    }

    @VisibleForTesting
    internal fun outcomeOfFirstSend(fromNetwork: Boolean, httpOk: Boolean, body: SubsonicResponse?): Outcome =
        if (fromNetwork) outcomeOf(httpOk, body) else Outcome.KEPT

    @VisibleForTesting
    internal fun outcomeOf(httpOk: Boolean, body: SubsonicResponse?): Outcome {
        if (!httpOk || body == null) return Outcome.KEPT
        if (ResponseStatus.FAILED != body.status) return Outcome.SENT
        val code = body.error?.code
        return if (code != null && code in 40..44) Outcome.KEPT else Outcome.REFUSED
    }
}
