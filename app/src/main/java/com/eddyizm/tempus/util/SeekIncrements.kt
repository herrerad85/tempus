package com.eddyizm.tempus.util

import androidx.media3.common.C
import androidx.media3.common.MediaItem

data class SeekIncrements(val backMs: Long, val forwardMs: Long)

private val MEDIA3_DEFAULT_SEEK_INCREMENTS =
    SeekIncrements(C.DEFAULT_SEEK_BACK_INCREMENT_MS, C.DEFAULT_SEEK_FORWARD_INCREMENT_MS)

fun seekIncrementsOf(item: MediaItem?): SeekIncrements =
    when (item?.mediaMetadata?.extras?.getString("type")) {
        Constants.MEDIA_TYPE_PODCAST -> SeekIncrements(
            Preferences.getPodcastSeekBackSeconds() * 1000L,
            Preferences.getPodcastSeekForwardSeconds() * 1000L
        )
        Constants.MEDIA_TYPE_MUSIC, Constants.MEDIA_TYPE_AUDIOBOOK ->
            if (Preferences.isMusicSeekButtonsEnabled()) {
                SeekIncrements(
                    Preferences.getMusicSeekBackSeconds() * 1000L,
                    Preferences.getMusicSeekForwardSeconds() * 1000L
                )
            } else {
                MEDIA3_DEFAULT_SEEK_INCREMENTS
            }
        else -> MEDIA3_DEFAULT_SEEK_INCREMENTS
    }
