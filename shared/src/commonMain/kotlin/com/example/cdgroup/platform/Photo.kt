package com.example.cdgroup.platform

import androidx.compose.runtime.Immutable

@Immutable
class Photo(bytes: ByteArray) {
    private val bytes = bytes.copyOf()

    internal fun decode(maxSide: Int? = null) = decodePhoto(bytes, maxSide)

    internal fun copyBytes() = bytes.copyOf()
}
