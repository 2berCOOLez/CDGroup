package com.example.cdgroup.feature.auth

interface PendingRegistration {
    val email: String?

    fun save(email: String)
    fun clear()
}
