package com.example.studentaihelper.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey
    val id: String, // Notice detail URL or unique hash
    val noticeUrl: String,
    val title: String,
    val publishedDate: String,
    val category: String = "General",
    val content: String = "",
    val attachmentUrl: String? = null,
    val deadline: String? = null,
    val aiSummary: String? = null,
    val importance: String = ImportanceLevel.MEDIUM.name,
    val targetStudents: String? = null,
    val requiredAction: String? = null,
    val isProcessed: Boolean = false,
    val isNotified: Boolean = false,
    val aiStatus: String = AiStatus.NOT_REQUESTED.name,
    val contentHash: String = "",
    val firstDetectedAt: Long = System.currentTimeMillis(),
    val lastCheckedAt: Long = System.currentTimeMillis()
)
