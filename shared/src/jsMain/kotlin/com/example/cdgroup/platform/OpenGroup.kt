package com.example.cdgroup.platform

import kotlinx.browser.window

internal actual fun restoreOpenGroup(account: String): String? =
    runCatching { window.sessionStorage.getItem("cdgroup.openGroup.$account") }.getOrNull()

internal actual fun saveOpenGroup(account: String, groupId: String?) {
    runCatching {
        val key = "cdgroup.openGroup.$account"
        if (groupId == null) window.sessionStorage.removeItem(key)
        else window.sessionStorage.setItem(key, groupId)
    }
}
