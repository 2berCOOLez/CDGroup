package com.example.cdgroup.feature.common

internal object UsernameRules {
    const val minLength = 3
    const val maxLength = 24
    const val validationMessage = "Юзернейм: $minLength–$maxLength латинские буквы, цифры или _"
    val pattern = Regex("[a-z0-9_]{${minLength},${maxLength}}")
}

internal fun normalizeUsername(input: String) = input.trim().removePrefix("@").lowercase()

internal fun isValidUsername(username: String) = UsernameRules.pattern.matches(username)
