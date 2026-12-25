package com.eddyizm.tempus.queue

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.SessionCommands
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class PlatformQueueTest {

    private val sessionCommands = mock<SessionCommands>()
    private val withoutQueue: Player.Commands =
        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
            .remove(Player.COMMAND_GET_TIMELINE)
            .build()
    private val player = mock<Player>()
    private val session = mock<MediaSession>()
    private val notification = mock<ControllerInfo>()
    private val platformQueue = PlatformQueue(sessionCommands, withoutQueue)

    private fun queueOf(size: Int) {
        whenever(player.mediaItemCount).thenReturn(size)
    }

    private fun attached(): PlatformQueue {
        whenever(session.player).thenReturn(player)
        whenever(session.mediaNotificationControllerInfo).thenReturn(notification)
        platformQueue.attach(session)
        return platformQueue
    }

    private fun sentCommands(count: Int): List<Player.Commands> {
        val commands = argumentCaptor<Player.Commands>()
        verify(session, times(count))
            .setAvailableCommands(eq(notification), eq(sessionCommands), commands.capture())
        return commands.allValues
    }

    private fun timelineChanged() {
        platformQueue.onTimelineChanged(
            mock<Timeline>(),
            Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED
        )
    }

    @Test
    fun notificationControllerConnecting_withAQueueAtTheLimit_getsTheQueue() {
        queueOf(PLATFORM_QUEUE_LIMIT)
        attached()

        assertSame(platformQueue.withQueue, platformQueue.connectNotificationController(session))
    }

    @Test
    fun notificationControllerConnecting_withAQueueOverTheLimit_getsNoQueue() {
        queueOf(PLATFORM_QUEUE_LIMIT + 1)
        attached()

        assertSame(withoutQueue, platformQueue.connectNotificationController(session))
    }

    @Test
    fun queueGrowingPastTheLimit_takesTheQueueBack() {
        queueOf(10)
        attached().connectNotificationController(session)
        queueOf(PLATFORM_QUEUE_LIMIT + 1)
        timelineChanged()

        assertSame(withoutQueue, sentCommands(1).last())
    }

    @Test
    fun queueShrinkingToTheLimit_showsTheQueue() {
        queueOf(PLATFORM_QUEUE_LIMIT + 1)
        attached().connectNotificationController(session)
        queueOf(PLATFORM_QUEUE_LIMIT)
        timelineChanged()

        assertSame(platformQueue.withQueue, sentCommands(1).last())
    }

    @Test
    fun queueShrinkingBackToTheLimit_showsTheQueueAgain() {
        queueOf(10)
        attached().connectNotificationController(session)
        queueOf(PLATFORM_QUEUE_LIMIT + 1)
        timelineChanged()
        queueOf(PLATFORM_QUEUE_LIMIT)
        timelineChanged()

        assertSame(platformQueue.withQueue, sentCommands(2).last())
    }

    @Test
    fun queueStayingUnderTheLimit_sendsNothing() {
        queueOf(10)
        attached().connectNotificationController(session)
        queueOf(20)
        timelineChanged()

        verify(session, never()).setAvailableCommands(any(), any(), any())
    }

    @Test
    fun notificationControllerReconnectingAfterTheQueueGrew_getsNoQueue() {
        queueOf(10)
        attached().connectNotificationController(session)
        whenever(session.mediaNotificationControllerInfo).thenReturn(null)
        queueOf(PLATFORM_QUEUE_LIMIT + 1)
        timelineChanged()

        assertSame(withoutQueue, platformQueue.connectNotificationController(session))
    }

    @Test
    fun follow_movesTheListenerToTheNewPlayer() {
        val first = mock<Player>()
        val second = mock<Player>()

        platformQueue.follow(first)
        platformQueue.follow(second)
        platformQueue.follow(second)

        verify(first).addListener(platformQueue)
        verify(first).removeListener(platformQueue)
        verify(second, times(1)).addListener(platformQueue)
        verify(second, never()).removeListener(platformQueue)
    }
}
