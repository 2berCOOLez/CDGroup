package com.example.cdgroup.feature.auth

import io.github.jan.supabase.auth.AuthConfig

internal actual fun AuthConfig.configureRecoveryPlatform() {
    disableUrlChecking = true
}
