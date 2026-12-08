package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val aspectRatioName: String,
    val clipCount: Int,
    val totalDurationMs: Long,
    val thumbnailPath: String?,
    val updatedAtMs: Long,
    val createdAtMs: Long,
    val projectJson: String
)
