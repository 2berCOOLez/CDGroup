package com.example.cdgroup.feature.auth

import com.example.cdgroup.config.SupabaseConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

internal object SupabaseClientFactory {
    fun createClient() = createSupabaseClient(SupabaseConfig.url, SupabaseConfig.key) {
        install(Auth) {
            flowType = FlowType.PKCE
        }
        install(Postgrest)
        install(Storage)
    }
}
