package com.example.cdgroup.feature.common

internal actual fun firstCurrencySymbol(value: String): String {
    val text = value.trim()
    if (text.isEmpty()) return ""
    val segmenter = js("new Intl.Segmenter(undefined, { granularity: 'grapheme' })")
    return segmenter.segment(text)[js("Symbol.iterator")]().next().value.segment as String
}
