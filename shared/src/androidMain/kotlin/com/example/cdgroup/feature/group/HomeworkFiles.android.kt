package com.example.cdgroup.feature.group

import android.media.MediaDataSource
import android.media.MediaPlayer
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberHomeworkFilePicker(
    slots: Int,
    remainingBytes: Int,
    onProcessing: (Boolean) -> Unit,
    onResult: (HomeworkFileSelection) -> Unit
): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val options by rememberUpdatedState(slots to remainingBytes)
    val result by rememberUpdatedState(onResult)
    val processing by rememberUpdatedState(onProcessing)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            processing(true)
            val (count, available) = options
            scope.launch {
                try {
                    result(withContext(Dispatchers.IO) {
                        var remaining = available
                        val picked = mutableListOf<PickedHomeworkFile>()
                        for (uri in uris) {
                            if (picked.size >= count || remaining == 0) break
                            val limit = minOf(HomeworkFileBytes, remaining)
                            val file = runCatching {
                                val metadata = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                                    null, null, null)?.use {
                                    if (it.moveToFirst()) it.getString(0) to it.getLong(1) else null
                                }
                                if ((metadata?.second ?: 0) > limit) return@runCatching null
                                val bytes = resolver.openInputStream(uri)?.use { input ->
                                    val buffer = ByteArray(8192)
                                    val output = ByteArrayOutputStream()
                                    while (true) {
                                        val n = input.read(buffer)
                                        if (n < 0) break
                                        if (output.size() + n > limit) return@runCatching null
                                        output.write(buffer, 0, n)
                                    }
                                    output.toByteArray()
                                }
                                bytes?.takeIf { it.isNotEmpty() }?.let {
                                    PickedHomeworkFile(homeworkFileName(metadata?.first ?: "Вложение"), it)
                                }
                            }.getOrNull()
                            if (file != null) {
                                picked.add(file)
                                remaining -= file.bytes.size
                            }
                        }
                        HomeworkFileSelection(picked, picked.size != uris.size)
                    })
                } finally {
                    processing(false)
                }
            }
        }
    }
    return { picker.launch("*/*") }
}

@Composable
internal actual fun rememberSaveHomeworkFile(onError: () -> Unit): (HomeworkFile, ByteArray) -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val error by rememberUpdatedState(onError)
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val bytes = pending
        pending = null
        if (uri != null && bytes != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { resolver.openOutputStream(uri)?.use { it.write(bytes) } != null }.getOrDefault(false)
            }
            if (!saved) error()
        }
    }
    return { file, bytes ->
        if (pending == null) {
            pending = bytes
            try {
                picker.launch(file.name)
            } catch (_: android.content.ActivityNotFoundException) {
                pending = null
                error()
            }
        }
    }
}

internal actual fun HomeworkPreviewKind.supportedInApp() = audio

@Composable
internal actual fun HomeworkFilePreview(
    kind: HomeworkPreviewKind,
    bytes: ByteArray,
    modifier: Modifier,
    onError: () -> Unit
) {
    var player by remember(bytes) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(bytes) { mutableStateOf(false) }
    val error by rememberUpdatedState(onError)
    DisposableEffect(kind, bytes) {
        val media = MediaPlayer()
        val source = object : MediaDataSource() {
            override fun getSize() = bytes.size.toLong()
            override fun close() = Unit
            override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                if (position < 0 || position >= bytes.size) return -1
                val start = position.toInt()
                val count = minOf(size, bytes.size - start)
                bytes.copyInto(buffer, offset, start, start + count)
                return count
            }
        }
        media.setOnPreparedListener { player = it }
        media.setOnCompletionListener { playing = false }
        media.setOnErrorListener { _, _, _ -> player = null; playing = false; error(); true }
        runCatching { media.setDataSource(source); media.prepareAsync() }.onFailure { error() }
        onDispose { media.release(); source.close() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        HomeworkWorkButton(if (playing) "Пауза" else "Воспроизвести", {
            val media = player ?: return@HomeworkWorkButton
            runCatching {
                if (playing) media.pause() else media.start()
                playing = media.isPlaying
            }.onFailure { error() }
        }, enabled = player != null, primary = true)
    }
}
