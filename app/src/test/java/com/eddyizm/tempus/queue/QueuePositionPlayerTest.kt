package com.eddyizm.tempus.queue

import android.media.MediaMetadata.METADATA_KEY_NUM_TRACKS
import android.media.MediaMetadata.METADATA_KEY_TRACK_NUMBER
import android.os.Bundle
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class QueuePositionPlayerTest {

    private val player = mock<Player>()

    private fun playing(metadata: MediaMetadata, index: Int, size: Int) {
        whenever(player.mediaMetadata).thenReturn(metadata)
        whenever(player.currentMediaItemIndex).thenReturn(index)
        whenever(player.mediaItemCount).thenReturn(size)
    }

    @Test
    fun songInAQueue_carriesItsPlaceAndTheQueueSize() {
        playing(MediaMetadata.EMPTY, index = 3, size = 501)

        mockConstruction(Bundle::class.java).use { bundles ->
            val extras = QueuePositionPlayer(player).mediaMetadata.extras

            assertSame(bundles.constructed().single(), extras)
            verify(extras!!).putLong(METADATA_KEY_TRACK_NUMBER, 4L)
            verify(extras).putLong(METADATA_KEY_NUM_TRACKS, 501L)
        }
    }

    @Test
    fun songMovedInTheQueue_changesAFieldMedia3Compares() {
        playing(MediaMetadata.EMPTY, index = 2, size = 10)
        val before = QueuePositionPlayer(player).mediaMetadata
        playing(MediaMetadata.EMPTY, index = 0, size = 10)
        val after = QueuePositionPlayer(player).mediaMetadata

        assertEquals(listOf(3, 1), listOf(before.totalDiscCount, after.totalDiscCount))
    }

    @Test
    fun songAddedToTheQueue_changesAFieldMedia3Compares() {
        playing(MediaMetadata.EMPTY, index = 0, size = 10)
        val before = QueuePositionPlayer(player).mediaMetadata
        playing(MediaMetadata.EMPTY, index = 0, size = 11)
        val after = QueuePositionPlayer(player).mediaMetadata

        assertEquals(listOf(10, 11), listOf(before.totalTrackCount, after.totalTrackCount))
    }

    @Test
    fun songInAQueue_keepsItsAlbumNumbersAndItsOwnExtras() {
        val songExtras = mock<Bundle>()
        val song = MediaMetadata.Builder()
            .setTrackNumber(6)
            .setDiscNumber(2)
            .setExtras(songExtras)
            .build()
        playing(song, index = 3, size = 10)

        val copiedFrom = mutableListOf<Any?>()
        mockConstruction(Bundle::class.java) { _, context ->
            copiedFrom += context.arguments().single()
        }.use {
            val metadata = QueuePositionPlayer(player).mediaMetadata

            assertEquals(listOf(6, 2), listOf(metadata.trackNumber, metadata.discNumber))
            assertSame(songExtras, copiedFrom.single())
            verifyNoInteractions(songExtras)
        }
    }

    @Test
    fun emptyQueue_leavesTheMetadataAlone() {
        playing(MediaMetadata.EMPTY, index = 0, size = 0)

        assertSame(MediaMetadata.EMPTY, QueuePositionPlayer(player).mediaMetadata)
    }

    @Test
    fun withoutQueuePosition_givesBackTheRealPlayer() {
        assertSame(player, QueuePositionPlayer(player).withoutQueuePosition())
        assertSame(player, player.withoutQueuePosition())
    }
}
