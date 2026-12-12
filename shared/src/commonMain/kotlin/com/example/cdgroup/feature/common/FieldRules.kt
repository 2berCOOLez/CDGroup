package com.example.cdgroup.feature.common

internal object GroupRules {
    const val nameMaxLength = 40
    const val descriptionMaxLength = 500
    const val homeworkMaxLength = 4000
}

internal object ProfileRules {
    const val nameMinLength = 2
    const val nameMaxLength = 80
    const val bioMaxLength = 150
    private val whitespace = Regex("\\s+")

    fun normalizeName(value: String) = value.trim().replace(whitespace, " ")
}
