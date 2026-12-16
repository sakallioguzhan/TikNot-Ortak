package com.personal.tiknotortak.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SharedTaskDao {
    @Query(
        "SELECT * FROM shared_tasks WHERE deleted = 0 " +
            "ORDER BY isDone ASC, " +
            "CASE WHEN reminderTimeMillis IS NULL THEN 1 ELSE 0 END ASC, " +
            "reminderTimeMillis ASC, updatedAt DESC"
    )
    fun observeVisible(): Flow<List<SharedTaskEntity>>

    @Query("SELECT * FROM shared_tasks")
    suspend fun getAllRaw(): List<SharedTaskEntity>

    @Query(
        "SELECT * FROM shared_tasks WHERE deleted = 0 AND isDone = 0 " +
            "AND (assignee = :myRole OR assignee = 'BOTH') " +
            "ORDER BY CASE WHEN reminderTimeMillis IS NULL THEN 1 ELSE 0 END ASC, " +
            "reminderTimeMillis ASC, updatedAt DESC LIMIT 20"
    )
    suspend fun getWidgetTasks(myRole: String): List<SharedTaskEntity>

    @Query("SELECT * FROM shared_tasks WHERE deleted = 0 AND isDone = 0 AND reminderTimeMillis IS NOT NULL")
    suspend fun getScheduledActive(): List<SharedTaskEntity>

    @Query("SELECT * FROM shared_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SharedTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SharedTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SharedTaskEntity>)
}
