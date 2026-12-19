package com.example.cdgroup.feature.common

internal object GroupCurrency {
    const val defaultEmoji = "🍩"
    const val defaultName = "Плюшки"
    const val nameMaxLength = 40

    fun isValid(emoji: String, name: String): Boolean =
        emoji.isNotBlank() && emoji == firstCurrencySymbol(emoji) &&
            name.trim().isNotEmpty() && name.trim().length <= nameMaxLength
}

/** One extended grapheme cluster: preserves flags, skin tones and joined emoji. */
internal expect fun firstCurrencySymbol(value: String): String
