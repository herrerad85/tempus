package com.eddyizm.tempus.util

import android.content.SharedPreferences
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.eddyizm.tempus.App
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class SeekIncrementsTest {

    private val media3Defaults =
        SeekIncrements(C.DEFAULT_SEEK_BACK_INCREMENT_MS, C.DEFAULT_SEEK_FORWARD_INCREMENT_MS)

    private fun withPreferences(stored: Map<String, Any>, block: () -> Unit) {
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

    private fun itemOfType(type: String): MediaItem {
        val extras = mock<Bundle>()
        whenever(extras.getString("type")).thenReturn(type)
        return MediaItem.Builder().setMediaId("id")
            .setMediaMetadata(MediaMetadata.Builder().setExtras(extras).build()).build()
    }

    @Test
    fun aPodcastSkipsByThePodcastSettings() {
        withPreferences(mapOf(Preferences.PODCAST_SEEK_BACK to "30", Preferences.PODCAST_SEEK_FORWARD to "45")) {
            assertEquals(SeekIncrements(30_000, 45_000), seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_PODCAST)))
        }
    }

    @Test
    fun aPodcastSkipsFiveBackAndFifteenForwardUntilChanged() {
        withPreferences(emptyMap()) {
            assertEquals(SeekIncrements(5_000, 15_000), seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_PODCAST)))
        }
    }

    @Test
    fun musicSkipsByTheMusicSettingsWhileTheButtonsAreOn() {
        withPreferences(mapOf(
            Preferences.MUSIC_SEEK_BUTTONS to true,
            Preferences.MUSIC_SEEK_BACK to "20",
            Preferences.MUSIC_SEEK_FORWARD to "30"
        )) {
            assertEquals(SeekIncrements(20_000, 30_000), seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_MUSIC)))
        }
    }

    @Test
    fun musicSkipsTenEachWayWhenTheButtonsAreTurnedOnAlone() {
        withPreferences(mapOf(Preferences.MUSIC_SEEK_BUTTONS to true)) {
            assertEquals(SeekIncrements(10_000, 10_000), seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_MUSIC)))
        }
    }

    @Test
    fun musicKeepsTheMedia3DefaultsWhileTheButtonsAreOff() {
        withPreferences(mapOf(Preferences.MUSIC_SEEK_BACK to "20", Preferences.MUSIC_SEEK_FORWARD to "30")) {
            assertEquals(media3Defaults, seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_MUSIC)))
        }
    }

    @Test
    fun radioKeepsTheMedia3Defaults() {
        withPreferences(mapOf(Preferences.MUSIC_SEEK_BUTTONS to true, Preferences.MUSIC_SEEK_BACK to "20")) {
            assertEquals(media3Defaults, seekIncrementsOf(itemOfType(Constants.MEDIA_TYPE_RADIO)))
        }
    }

    @Test
    fun noItemKeepsTheMedia3Defaults() {
        withPreferences(mapOf(Preferences.MUSIC_SEEK_BUTTONS to true, Preferences.MUSIC_SEEK_BACK to "20")) {
            assertEquals(media3Defaults, seekIncrementsOf(null))
        }
    }
}
