package com.example.cdgroup.platform

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberHomeworkArchiveNoticeStore(): HomeworkArchiveNoticeStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("homework_archive_notice", Context.MODE_PRIVATE)
        object : HomeworkArchiveNoticeStore {
            override fun isAcknowledged(account: String) = preferences.getBoolean(account, false)

            override fun acknowledge(account: String) {
                preferences.edit().putBoolean(account, true).apply()
            }
        }
    }
}
