package com.personal.tiknotortak.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "shared_tasks")
data class SharedTaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val roomCode: String = "",
    val title: String,
    val note: String = "",
    val assignee: String = "BOTH", // "A", "B", "BOTH"
    val category: String = "genel", // "genel", "market", "rutin"
    val createdBy: String = "A",
    val isDone: Boolean = false,
    val reminderTimeMillis: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false
)
