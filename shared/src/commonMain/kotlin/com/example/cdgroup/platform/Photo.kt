package com.example.cdgroup.platform

import androidx.compose.runtime.Immutable

@Immutable
class Photo(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    internal fun decode() = decodePhoto(bytes)

    internal fun copyBytes() = bytes.copyOf()
}
