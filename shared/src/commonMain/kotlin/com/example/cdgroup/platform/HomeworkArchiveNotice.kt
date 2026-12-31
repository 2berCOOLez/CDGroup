package com.example.cdgroup.platform

import androidx.compose.runtime.Composable

internal interface HomeworkArchiveNoticeStore {
    fun isAcknowledged(account: String): Boolean
    fun acknowledge(account: String)
}

@Composable
internal expect fun rememberHomeworkArchiveNoticeStore(): HomeworkArchiveNoticeStore
