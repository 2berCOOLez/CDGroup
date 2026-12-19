package com.example.cdgroup.feature.common

import android.icu.text.BreakIterator
import java.util.Locale

internal actual fun firstCurrencySymbol(value: String): String {
    val text = value.trim()
    if (text.isEmpty()) return ""
    val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
    iterator.setText(text)
    iterator.first()
    return text.substring(0, iterator.next())
}
