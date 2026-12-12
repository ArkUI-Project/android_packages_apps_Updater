/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The ArkUI Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.data.source.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import org.lineageos.updater.data.Update

/**
 * DAO for the updates table.
 */
@Dao
abstract class UpdateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertOrReplace(update: UpdateEntity)

    @Query("DELETE FROM updates WHERE download_id = :downloadId")
    abstract fun delete(downloadId: String)

    @Query("UPDATE updates SET status = :status WHERE download_id = :downloadId")
    abstract fun changeStatus(downloadId: String, status: Int)

    @Query("SELECT * FROM updates ORDER BY timestamp DESC")
    abstract fun getUpdates(): List<UpdateEntity>

    @Query("SELECT * FROM updates ORDER BY timestamp DESC")
    abstract fun observeUpdates(): Flow<List<UpdateEntity>>

    /** Merge the channel and download state from a single database snapshot. */
    @Transaction
    open fun refreshChannel(channel: String, incoming: List<UpdateEntity>): Boolean {
        val local = getUpdates().associateBy { it.downloadId }
        val ids = incoming.mapTo(hashSetOf()) { it.downloadId }
        incoming.forEach { update ->
            val previous = local[update.downloadId]
            val merged = if (previous != null && previous.status > 0) {
                update.copy(status = previous.status, path = previous.path)
            } else update
            if (merged != previous) insertOrReplace(merged)
        }
        local.values.forEach {
            if (it.downloadId !in ids && it.downloadId != Update.LOCAL_ID &&
                it.type == "OFFICIAL" && it.channel == channel &&
                it.status == 0 && it.downloadUrl != null
            ) {
                delete(it.downloadId)
            }
        }
        return ids.any { it !in local }
    }
}
