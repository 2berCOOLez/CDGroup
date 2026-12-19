package com.example.cdgroup.platform

internal expect fun restoreOpenGroup(account: String): String?
internal expect fun saveOpenGroup(account: String, groupId: String?)
