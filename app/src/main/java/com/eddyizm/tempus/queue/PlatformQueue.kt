package com.eddyizm.tempus.queue

import androidx.annotation.VisibleForTesting
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommands

internal const val PLATFORM_QUEUE_LIMIT = 500

/**
 * The queue Android hands to Bluetooth and Android Auto, shown only while it holds at most
 * [PLATFORM_QUEUE_LIMIT] items. Must be added to a player before the session's own listener, so a
 * queue that grows past the limit is hidden before the session converts it.
 */
@UnstableApi
class PlatformQueue(
    private val sessionCommands: SessionCommands,
    private val withoutQueue: Player.Commands
) : Player.Listener {

    @VisibleForTesting
    internal val withQueue: Player.Commands =
        withoutQueue.buildUpon().add(Player.COMMAND_GET_TIMELINE).build()

    private var session: MediaSession? = null
    private var player: Player? = null
    private var shown = false

    fun attach(session: MediaSession) {
        this.session = session
    }

    fun follow(player: Player) {
        if (player === this.player) return
        this.player?.removeListener(this)
        player.addListener(this)
        this.player = player
    }

    fun connectNotificationController(session: MediaSession): Player.Commands {
        shown = shouldShow(session)
        return commands()
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) = refresh()

    private fun refresh() {
        val session = session ?: return
        val controller = session.mediaNotificationControllerInfo ?: return
        val show = shouldShow(session)
        if (show == shown) return
        shown = show
        session.setAvailableCommands(controller, sessionCommands, commands())
    }

    private fun shouldShow(session: MediaSession): Boolean =
        session.player.mediaItemCount <= PLATFORM_QUEUE_LIMIT

    private fun commands(): Player.Commands = if (shown) withQueue else withoutQueue
}
