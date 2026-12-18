package com.eddyizm.tempus.cast

import android.content.ContentResolver
import android.net.Uri
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.glide.CustomGlideRequest
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.MusicUtil
import com.eddyizm.tempus.util.Preferences
import com.google.android.gms.cast.MediaQueueItem

/**
 * Cast receivers fetch artwork and streams by URL over the network, so content:// artwork
 * (issue #115) and downloaded tracks' local URIs are rewritten to server URLs. Items also carry
 * the MIME type "audio", which is not valid; receivers need a real one since stream URLs have no
 * extension. See [CastMimeType] for how it is picked.
 */
@UnstableApi
class CastMediaItemConverter : MediaItemConverter {

    private val delegate = DefaultMediaItemConverter()

    private val sentItems = object : LinkedHashMap<String, MediaItem>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaItem>) =
            size > MAX_SENT_ITEMS
    }

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val queueItem = delegate.toMediaQueueItem(withRemoteStream(withRemoteArtwork(mediaItem)))
        queueItem.media?.contentId?.let { synchronized(sentItems) { sentItems[it] = mediaItem } }
        return queueItem
    }

    /**
     * Hands back the item this converter was given for the same content id. Media3 drops its own
     * copy when a reloaded queue keeps a song from the old queue, and [DefaultMediaItemConverter]
     * rebuilds the item without the extras the player screen reads.
     */
    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem =
        mediaQueueItem.media?.contentId?.let { synchronized(sentItems) { sentItems[it] } }
            ?: delegate.toMediaItem(mediaQueueItem)

    private fun withRemoteArtwork(item: MediaItem): MediaItem {
        val artwork = item.mediaMetadata.artworkUri ?: return item
        if (artwork.scheme != ContentResolver.SCHEME_CONTENT) return item

        // content://.../albumArt/<id> — the last segment is the cover-art id. Radio covers (rl_/ir_)
        // aren't server cover ids (local file / arbitrary URL), so leave those untouched.
        val coverArtId = artwork.lastPathSegment ?: return item
        if (coverArtId.startsWith("rl_") || coverArtId.startsWith("ir_")) return item

        val httpUrl = Uri.parse(CustomGlideRequest.createUrl(coverArtId, Preferences.getImageSize()))
        return item.buildUpon()
            .setMediaMetadata(item.mediaMetadata.buildUpon().setArtworkUri(httpUrl).build())
            .build()
    }

    private fun withRemoteStream(item: MediaItem): MediaItem {
        val localConfiguration = item.localConfiguration ?: return item
        val extras = item.mediaMetadata.extras ?: item.requestMetadata.extras
        val type = extras?.getString("type")

        var uri = localConfiguration.uri
        val fromDownload = type == Constants.MEDIA_TYPE_MUSIC && isLocal(uri) && item.mediaId.isNotEmpty()
        if (fromDownload) {
            uri = MusicUtil.getStreamUri(item.mediaId)
        }

        val mimeType = localConfiguration.mimeType?.takeIf { it.contains('/') }
            ?: if (type == Constants.MEDIA_TYPE_RADIO) {
                CastMimeType.forRadio(uri.lastPathSegment)
            } else {
                val format = runCatching { uri.getQueryParameter("format") }.getOrNull()
                CastMimeType.forStream(format, extras)
            }

        val metadata = if (item.mediaMetadata.mediaType == null) {
            item.mediaMetadata.buildUpon().setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build()
        } else {
            item.mediaMetadata
        }

        return item.buildUpon()
            .setUri(uri)
            .setMimeType(mimeType)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun isLocal(uri: Uri): Boolean =
        uri.scheme == ContentResolver.SCHEME_CONTENT || uri.scheme == ContentResolver.SCHEME_FILE

    private companion object {
        const val MAX_SENT_ITEMS = 1000
    }
}
