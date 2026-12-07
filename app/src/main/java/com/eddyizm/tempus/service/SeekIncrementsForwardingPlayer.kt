package com.eddyizm.tempus.service

import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.util.SeekIncrements
import com.eddyizm.tempus.util.seekIncrementsOf

/**
 * A [Player] whose skip back and skip forward amounts are [seekIncrementsOf] its current item,
 * for a wrapped player that fixes its own amounts when it is built.
 */
@UnstableApi
class SeekIncrementsForwardingPlayer(player: Player) : ForwardingPlayer(player) {
    private val listeners = mutableListOf<Player.Listener>()
    private var announced: SeekIncrements = seekIncrementsOf(player.currentMediaItem)

    init {
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                refreshSeekIncrements()
            }
        })
    }

    override fun addListener(listener: Player.Listener) {
        super.addListener(listener)
        if (listeners.none { it === listener }) listeners.add(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        super.removeListener(listener)
        listeners.removeAll { it === listener }
    }

    override fun getSeekBackIncrement(): Long = seekIncrementsOf(currentMediaItem).backMs

    override fun getSeekForwardIncrement(): Long = seekIncrementsOf(currentMediaItem).forwardMs

    override fun seekBack() {
        if (isCommandAvailable(Player.COMMAND_SEEK_BACK)) seekToOffset(-seekBackIncrement)
    }

    override fun seekForward() {
        if (isCommandAvailable(Player.COMMAND_SEEK_FORWARD)) seekToOffset(seekForwardIncrement)
    }

    fun refreshSeekIncrements() {
        val current = seekIncrementsOf(currentMediaItem)
        val previous = announced
        if (current == previous) return
        announced = current
        val changed = FlagSet.Builder()
            .addIf(Player.EVENT_SEEK_BACK_INCREMENT_CHANGED, current.backMs != previous.backMs)
            .addIf(Player.EVENT_SEEK_FORWARD_INCREMENT_CHANGED, current.forwardMs != previous.forwardMs)
            .build()
        for (listener in listeners.toList()) {
            if (current.backMs != previous.backMs) listener.onSeekBackIncrementChanged(current.backMs)
            if (current.forwardMs != previous.forwardMs) listener.onSeekForwardIncrementChanged(current.forwardMs)
            listener.onEvents(this, Player.Events(changed))
        }
    }

    private fun seekToOffset(offsetMs: Long) {
        var positionMs = currentPosition + offsetMs
        val durationMs = duration
        if (durationMs != C.TIME_UNSET) positionMs = minOf(positionMs, durationMs)
        seekTo(maxOf(positionMs, 0L))
    }
}
