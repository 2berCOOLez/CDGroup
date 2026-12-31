package com.example.cdgroup.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.window

@Composable
internal actual fun rememberHomeworkArchiveNoticeStore(): HomeworkArchiveNoticeStore = remember {
    object : HomeworkArchiveNoticeStore {
        override fun isAcknowledged(account: String): Boolean =
            runCatching { window.localStorage.getItem("cdgroup.homeworkArchiveNotice.$account") == "1" }
                .getOrDefault(false)

        override fun acknowledge(account: String) {
            runCatching { window.localStorage.setItem("cdgroup.homeworkArchiveNotice.$account", "1") }
        }
    }
}
