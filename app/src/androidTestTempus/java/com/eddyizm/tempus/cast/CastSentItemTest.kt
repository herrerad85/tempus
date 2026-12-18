package com.eddyizm.tempus.cast

import android.os.Bundle
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eddyizm.tempus.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@UnstableApi
@RunWith(AndroidJUnit4::class)
class CastSentItemTest {

    private fun song(id: String, extras: Bundle?): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setUri("https://example.org/rest/stream?id=$id")
            .setMimeType(MimeTypes.AUDIO_MPEG)
            .setMediaMetadata(MediaMetadata.Builder().setTitle("Song").setExtras(extras).build())
            .build()

    @Test
    fun anItemTheReceiverHandsBackKeepsTheExtrasItWasSentWith() {
        val converter = CastMediaItemConverter()
        val extras = Bundle().apply { putString("type", Constants.MEDIA_TYPE_MUSIC) }
        converter.toMediaQueueItem(song("tr-1", extras))

        val fromReceiver = DefaultMediaItemConverter().toMediaQueueItem(song("tr-1", null))

        assertEquals(
            Constants.MEDIA_TYPE_MUSIC,
            converter.toMediaItem(fromReceiver).mediaMetadata.extras?.getString("type"),
        )
    }
}
