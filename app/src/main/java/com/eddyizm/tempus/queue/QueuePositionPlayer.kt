package com.eddyizm.tempus.queue

import android.media.MediaMetadata.METADATA_KEY_NUM_TRACKS
import android.media.MediaMetadata.METADATA_KEY_TRACK_NUMBER
import android.os.Bundle
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * The player the session reads, with the current song's place in the queue added to its metadata
 * for Bluetooth. MediaMetadata.equals ignores the values in extras, so the place is also kept in
 * two fields nothing displays; without them Media3 keeps the old place after a reorder.
 */
@UnstableApi
class QueuePositionPlayer(player: Player) : ForwardingPlayer(player) {

    override fun getMediaMetadata(): MediaMetadata {
        val metadata = super.getMediaMetadata()
        val size = mediaItemCount
        if (size == 0) return metadata
        val place = currentMediaItemIndex + 1
        val extras = Bundle(metadata.extras ?: Bundle.EMPTY).apply {
            putLong(METADATA_KEY_TRACK_NUMBER, place.toLong())
            putLong(METADATA_KEY_NUM_TRACKS, size.toLong())
        }
        return metadata.buildUpon()
            .setExtras(extras)
            .setTotalTrackCount(size)
            .setTotalDiscCount(place)
            .build()
    }
}

@UnstableApi
fun Player.withoutQueuePosition(): Player = (this as? QueuePositionPlayer)?.wrappedPlayer ?: this
