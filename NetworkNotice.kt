package com.example.studentaihelper.network

data class NetworkNotice(
    val title: String,
    val noticeUrl: String,
    val publishedDate: String,
    val category: String = "General",
    val content: String = "",
    val attachmentUrl: String? = null
)
