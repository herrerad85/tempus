package com.eddyizm.tempus.upnp

import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Pair
import android.util.SparseBooleanArray
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.eddyizm.tempus.App
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.Preferences
import com.google.common.util.concurrent.MoreExecutors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class UpnpPlayerTest {

    private val device = UpnpDevice(
        udn = "uuid:renderer",
        friendlyName = "Renderer",
        manufacturer = "Maker",
        modelName = "Model",
        controlUrls = mapOf(UpnpDevice.AV_TRANSPORT to "http://renderer/AVTransport/control"),
        location = "http://renderer/description.xml"
    )

    private val controlPoint = mock<UpnpControlPoint>().also {
        whenever(it.transportInfo(any())).thenReturn(mapOf("CurrentTransportState" to "PLAYING"))
        whenever(it.positionInfo(any())).thenReturn(emptyMap())
    }

    private val stored = mutableMapOf<String, Any>(
        Preferences.MUSIC_SEEK_BUTTONS to true,
        Preferences.MUSIC_SEEK_BACK to "15",
        Preferences.MUSIC_SEEK_FORWARD to "20"
    )

    private fun withPlayingRenderer(startMs: Long, block: (UpnpPlayer) -> Unit) {
        val prefs = mock<SharedPreferences>()
        whenever(prefs.getBoolean(anyString(), anyBoolean())).thenAnswer {
            stored[it.getArgument<String>(0)] as Boolean? ?: it.getArgument<Boolean>(1)
        }
        whenever(prefs.getString(anyString(), anyString())).thenAnswer {
            stored[it.getArgument<String>(0)] as String? ?: it.getArgument<String>(1)
        }
        val app = mock<App>()
        whenever(app.preferences).thenReturn(prefs)
        val looper = mock<Looper>()
        whenever(looper.thread).thenReturn(Thread.currentThread())
        val extras = mock<Bundle>()
        whenever(extras.getString("type")).thenReturn(Constants.MEDIA_TYPE_MUSIC)
        val song = MediaItem.Builder().setMediaId("song")
            .setMediaMetadata(MediaMetadata.Builder().setExtras(extras).build()).build()

        mockStatic(App::class.java).use { appStatic ->
            appStatic.`when`<App> { App.getInstance() }.thenReturn(app)
            withMedia3OnTheJvm(looper) {
                val player = UpnpPlayer(
                    controlPoint, device, looper, MoreExecutors.newDirectExecutorService(),
                    streamUrl = { "http://server/rest/stream?id=song" }
                )
                player.playWhenReady = true
                player.setMediaItems(listOf(song), 0, startMs)
                block(player)
            }
        }
    }

    private fun withMedia3OnTheJvm(looper: Looper, block: () -> Unit) {
        mockStatic(Pair::class.java).use { pairs ->
            pairs.`when`<Pair<Any, Any>> { Pair.create<Any, Any>(any(), any()) }
                .thenAnswer { pairOf(it.getArgument(0), it.getArgument(1)) }
            mockConstruction(SparseBooleanArray::class.java) { array, _ -> keepFlags(array) }.use {
                mockConstruction(Handler::class.java) { handler, _ ->
                    whenever(handler.looper).thenReturn(looper)
                    whenever(handler.obtainMessage(anyInt())).thenReturn(mock<Message>())
                    whenever(handler.post(any())).thenAnswer { it.getArgument<Runnable>(0).run(); true }
                }.use { block() }
            }
        }
    }

    private fun pairOf(first: Any, second: Any): Pair<Any, Any> {
        val pair = Pair<Any, Any>(first, second)
        Pair::class.java.getField("first").apply { isAccessible = true }.set(pair, first)
        Pair::class.java.getField("second").apply { isAccessible = true }.set(pair, second)
        return pair
    }

    private fun keepFlags(array: SparseBooleanArray) {
        val flags = sortedMapOf<Int, Boolean>()
        doAnswer { flags[it.getArgument(0)] = it.getArgument(1); null }.whenever(array).append(anyInt(), anyBoolean())
        doAnswer { flags.remove(it.getArgument<Int>(0)); null }.whenever(array).delete(anyInt())
        whenever(array.get(anyInt())).thenAnswer { flags[it.getArgument(0)] ?: false }
        whenever(array.size()).thenAnswer { flags.size }
        whenever(array.keyAt(anyInt())).thenAnswer { flags.keys.elementAt(it.getArgument(0)) }
    }

    @Test
    fun skipBackSendsTheRendererBackByTheSetting() = withPlayingRenderer(60_000) { player ->
        player.seekBack()
        verify(controlPoint).seek(device, "00:00:45")
    }

    @Test
    fun skipForwardSendsTheRendererForwardByTheSetting() = withPlayingRenderer(60_000) { player ->
        player.seekForward()
        verify(controlPoint).seek(device, "00:01:20")
    }

    @Test
    fun skipBackNearTheStartSendsTheStart() = withPlayingRenderer(5_000) { player ->
        player.seekBack()
        verify(controlPoint).seek(device, "00:00:00")
    }

    @Test
    fun theRendererOffersSkipWithTheSettingsAmounts() = withPlayingRenderer(60_000) { player ->
        assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_BACK))
        assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_FORWARD))
        assertEquals(15_000L, player.seekBackIncrement)
        assertEquals(20_000L, player.seekForwardIncrement)
    }

    @Test
    fun aSettingsChangeReachesTheRendererOnRefresh() = withPlayingRenderer(60_000) { player ->
        assertEquals(15_000L, player.seekBackIncrement)
        stored[Preferences.MUSIC_SEEK_BACK] = "30"
        stored[Preferences.MUSIC_SEEK_FORWARD] = "5"
        player.refreshSeekIncrements()
        assertEquals(30_000L, player.seekBackIncrement)
        assertEquals(5_000L, player.seekForwardIncrement)
    }

    @Test
    fun aReportedPositionBecomesMilliseconds() {
        assertEquals(118_000L, UpnpPlayer.asMillis("00:01:58"))
        assertEquals(431_000L, UpnpPlayer.asMillis("00:07:11"))
        assertEquals(3_661_000L, UpnpPlayer.asMillis("01:01:01"))
        assertEquals(0L, UpnpPlayer.asMillis("00:00:00"))
    }

    @Test
    fun theFractionalAndSingleDigitHourFormsAreBothRead() {
        // Both appear in the wild, and neither is worth a second code path.
        assertEquals(90_000L, UpnpPlayer.asMillis("0:01:30.000"))
        assertEquals(90_000L, UpnpPlayer.asMillis(" 00:01:30 "))
    }

    @Test
    fun somethingThatIsNotAClockIsNotGuessedAt() {
        // NOT_IMPLEMENTED is a real answer, not a failure. Reading it as zero drags the bar to the start.
        assertNull(UpnpPlayer.asMillis("NOT_IMPLEMENTED"))
        assertNull(UpnpPlayer.asMillis(null))
        assertNull(UpnpPlayer.asMillis(""))
        assertNull(UpnpPlayer.asMillis("01:30"))
        assertNull(UpnpPlayer.asMillis("aa:bb:cc"))
        assertNull(UpnpPlayer.asMillis("00:99:00"))
        assertNull(UpnpPlayer.asMillis("00:00:99"))
    }

    @Test
    fun aSeekTargetIsWrittenAsTheClockARendererExpects() {
        assertEquals("00:01:30", UpnpPlayer.asClock(90_000))
        assertEquals("00:00:00", UpnpPlayer.asClock(0))
        assertEquals("01:01:01", UpnpPlayer.asClock(3_661_000))
        assertEquals("10:00:00", UpnpPlayer.asClock(36_000_000))
    }

    @Test
    fun aPositionBeforeTheStartIsClampedInsteadOfWrittenNegative() {
        assertEquals("00:00:00", UpnpPlayer.asClock(-5_000))
    }

    @Test
    fun aPositionSurvivesTheRoundTrip() {
        for (seconds in listOf(0L, 1L, 59L, 60L, 3599L, 3600L, 7_231L)) {
            assertEquals(seconds * 1000, UpnpPlayer.asMillis(UpnpPlayer.asClock(seconds * 1000)))
        }
    }

    @Test
    fun withRepeatOffTheNextTrackFollowsTheCurrentOne() {
        assertEquals(2, UpnpPlayer.nextIndexOf(1, 4, Player.REPEAT_MODE_OFF))
    }

    @Test
    fun withRepeatOffTheLastTrackHasNoNextTrack() {
        assertNull(UpnpPlayer.nextIndexOf(3, 4, Player.REPEAT_MODE_OFF))
    }

    @Test
    fun withRepeatOneTheNextTrackIsTheCurrentOne() {
        assertEquals(1, UpnpPlayer.nextIndexOf(1, 4, Player.REPEAT_MODE_ONE))
        assertEquals(3, UpnpPlayer.nextIndexOf(3, 4, Player.REPEAT_MODE_ONE))
    }

    @Test
    fun withRepeatAllTheLastTrackIsFollowedByTheFirst() {
        assertEquals(0, UpnpPlayer.nextIndexOf(3, 4, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun withRepeatAllAMiddleTrackIsFollowedByTheNextOne() {
        assertEquals(2, UpnpPlayer.nextIndexOf(1, 4, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun withRepeatAllAOneSongQueueIsFollowedByItself() {
        assertEquals(0, UpnpPlayer.nextIndexOf(0, 1, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun anEmptyQueueHasNoNextTrack() {
        assertNull(UpnpPlayer.nextIndexOf(0, 0, Player.REPEAT_MODE_OFF))
        assertNull(UpnpPlayer.nextIndexOf(0, 0, Player.REPEAT_MODE_ONE))
        assertNull(UpnpPlayer.nextIndexOf(0, 0, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun anIndexOutsideTheQueueHasNoNextTrack() {
        assertNull(UpnpPlayer.nextIndexOf(4, 4, Player.REPEAT_MODE_ALL))
        assertNull(UpnpPlayer.nextIndexOf(-1, 4, Player.REPEAT_MODE_ONE))
        assertNull(UpnpPlayer.nextIndexOf(5, 4, Player.REPEAT_MODE_OFF))
    }
}
