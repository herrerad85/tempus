package com.eddyizm.tempus.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.eddyizm.tempus.model.PendingScrobble

@Dao
interface PendingScrobbleDao {
    @Query("SELECT * FROM pending_scrobble WHERE server_id = :serverId ORDER BY played_at, id")
    fun getForServer(serverId: String): List<PendingScrobble>

    @Insert
    fun insert(pendingScrobble: PendingScrobble)

    @Delete
    fun delete(pendingScrobble: PendingScrobble)

    @Query("DELETE FROM pending_scrobble WHERE server_id = :serverId")
    fun deleteForServer(serverId: String)
}
