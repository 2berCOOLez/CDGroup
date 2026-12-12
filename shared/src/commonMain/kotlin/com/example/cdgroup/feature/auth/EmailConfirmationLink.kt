package com.example.cdgroup.feature.auth

internal class EmailConfirmationLink(val redirectUrl: String) {
    private val redirectBase = redirectUrl.substringBefore('?')
    private val redirectQuery = redirectUrl.substringAfter('?', "")

    fun matches(url: String): Boolean {
        val location = url.substringBefore('#')
        if (location.substringBefore('?') != redirectBase) return false
        return redirectQuery.isEmpty() || redirectQuery in location.substringAfter('?', "").split('&')
    }

    fun hasError(url: String): Boolean {
        val query = url.substringBefore('#').substringAfter('?', "")
        val fragment = url.substringAfter('#', "")
        return sequenceOf(query, fragment).any { parameters ->
            parameters.split('&').any {
                it.substringBefore('=') in setOf("error", "error_code")
            }
        }
    }
}
