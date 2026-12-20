package com.example.studentaihelper.ai

import com.example.studentaihelper.data.model.AiStatus

data class AiSummaryResult(
    val importance: String = "MEDIUM",
    val summary: String = "",
    val deadline: String? = null,
    val targetStudents: String? = null,
    val requiredAction: String? = null,
    val status: AiStatus = AiStatus.NOT_REQUESTED,
    val errorMessage: String? = null
)
