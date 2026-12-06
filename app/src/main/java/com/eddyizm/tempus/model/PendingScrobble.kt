package com.eddyizm.tempus.model

import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "pending_scrobble")
data class PendingScrobble(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    var id: Long = 0,

    @ColumnInfo(name = "server_id")
    val serverId: String,

    @ColumnInfo(name = "song_id")
    val songId: String,

    @ColumnInfo(name = "played_at")
    val playedAt: Long,
)
