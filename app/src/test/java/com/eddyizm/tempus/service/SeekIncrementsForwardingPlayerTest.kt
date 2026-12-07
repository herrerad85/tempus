package com.eddyizm.tempus.service

import android.content.SharedPreferences
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.eddyizm.tempus.App
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.Preferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.same
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SeekIncrementsForwardingPlayerTest {

    private val stored = mutableMapOf<String, Any>(
        Preferences.MUSIC_SEEK_BUTTONS to true,
        Preferences.MUSIC_SEEK_BACK to "15",
        Preferences.MUSIC_SEEK_FORWARD to "20"
    )

    private fun withPreferences(block: () -> Unit) {
        val prefs = mock<SharedPreferences>()
        whenever(prefs.getBoolean(anyString(), anyBoolean())).thenAnswer {
            stored[it.getArgument<String>(0)] as Boolean? ?: it.getArgument<Boolean>(1)
        }
        whenever(prefs.getString(anyString(), anyString())).thenAnswer {
            stored[it.getArgument<String>(0)] as String? ?: it.getArgument<String>(1)
        }
        val app = mock<App>()
        whenever(app.preferences).thenReturn(prefs)

        mockStatic(App::class.java).use { appStatic ->
            appStatic.`when`<App> { App.getInstance() }.thenReturn(app)
            block()
        }
    }

    private fun castPlaying(type: String, positionMs: Long, durationMs: Long): Player {
        val extras = mock<Bundle>()
        whenever(extras.getString("type")).thenReturn(type)
        val item = MediaItem.Builder().setMediaId("id")
            .setMediaMetadata(MediaMetadata.Builder().setExtras(extras).build()).build()
        val cast = mock<Player>()
        whenever(cast.currentMediaItem).thenReturn(item)
        whenever(cast.currentPosition).thenReturn(positionMs)
        whenever(cast.duration).thenReturn(durationMs)
        whenever(cast.isCommandAvailable(Player.COMMAND_SEEK_BACK)).thenReturn(true)
        whenever(cast.isCommandAvailable(Player.COMMAND_SEEK_FORWARD)).thenReturn(true)
        return cast
    }

    @Test
    fun skipBackMovesBackByTheSetting() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 60_000, 200_000)
        SeekIncrementsForwardingPlayer(cast).seekBack()
        verify(cast).seekTo(45_000)
    }

    @Test
    fun skipForwardMovesForwardByTheSetting() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 60_000, 200_000)
        SeekIncrementsForwardingPlayer(cast).seekForward()
        verify(cast).seekTo(80_000)
    }

    @Test
    fun skipBackNearTheStartStopsAtTheStart() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 4_000, 200_000)
        SeekIncrementsForwardingPlayer(cast).seekBack()
        verify(cast).seekTo(0)
    }

    @Test
    fun skipForwardNearTheEndStopsAtTheEnd() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 190_000, 200_000)
        SeekIncrementsForwardingPlayer(cast).seekForward()
        verify(cast).seekTo(200_000)
    }

    @Test
    fun skipForwardWithAnUnknownLengthIsNotClamped() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 190_000, C.TIME_UNSET)
        SeekIncrementsForwardingPlayer(cast).seekForward()
        verify(cast).seekTo(210_000)
    }

    @Test
    fun skipIsIgnoredWhileTheCastPlayerCannotSkip() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 60_000, 200_000)
        whenever(cast.isCommandAvailable(Player.COMMAND_SEEK_BACK)).thenReturn(false)
        SeekIncrementsForwardingPlayer(cast).seekBack()
        verify(cast, never()).seekTo(anyLong())
    }

    @Test
    fun theAmountsAreTheSettingsForTheCurrentItem() = withPreferences {
        val player = SeekIncrementsForwardingPlayer(castPlaying(Constants.MEDIA_TYPE_PODCAST, 0, 200_000))
        assertEquals(5_000L, player.seekBackIncrement)
        assertEquals(15_000L, player.seekForwardIncrement)
    }

    @Test
    fun aChangedSettingIsAnnouncedToAListenerAddedThroughIt() = withPreferences {
        val player = SeekIncrementsForwardingPlayer(castPlaying(Constants.MEDIA_TYPE_MUSIC, 0, 200_000))
        val listener = mock<Player.Listener>()
        player.addListener(listener)

        stored[Preferences.MUSIC_SEEK_BACK] = "30"
        player.refreshSeekIncrements()

        verify(listener).onSeekBackIncrementChanged(30_000)
        verify(listener, never()).onSeekForwardIncrementChanged(anyLong())
        verify(listener).onEvents(same(player), any())
    }

    @Test
    fun anItemTransitionThatChangesTheAmountsIsAnnounced() = withPreferences {
        val cast = castPlaying(Constants.MEDIA_TYPE_MUSIC, 0, 200_000)
        val player = SeekIncrementsForwardingPlayer(cast)
        val internal = argumentCaptor<Player.Listener>()
        verify(cast).addListener(internal.capture())
        val listener = mock<Player.Listener>()
        player.addListener(listener)

        val podcast = castPlaying(Constants.MEDIA_TYPE_PODCAST, 0, 200_000).currentMediaItem
        whenever(cast.currentMediaItem).thenReturn(podcast)
        internal.firstValue.onMediaItemTransition(podcast, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)

        verify(listener).onSeekBackIncrementChanged(5_000)
        verify(listener).onSeekForwardIncrementChanged(15_000)
    }

    @Test
    fun aRemovedListenerHearsNothing() = withPreferences {
        val player = SeekIncrementsForwardingPlayer(castPlaying(Constants.MEDIA_TYPE_MUSIC, 0, 200_000))
        val listener = mock<Player.Listener>()
        player.addListener(listener)
        player.removeListener(listener)

        stored[Preferences.MUSIC_SEEK_BACK] = "30"
        player.refreshSeekIncrements()

        verify(listener, never()).onSeekBackIncrementChanged(anyLong())
        verify(listener, never()).onEvents(any(), any())
    }
}
