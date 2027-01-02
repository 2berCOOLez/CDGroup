package com.example.cdgroup.feature.group

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.Serializable

internal const val HomeworkFileCount = 5
internal const val HomeworkFileMiB = 16
internal const val HomeworkFilesTotalMiB = 24
internal const val HomeworkFileBytes = HomeworkFileMiB * 1024 * 1024
internal const val HomeworkFilesTotalBytes = HomeworkFilesTotalMiB * 1024 * 1024

@Serializable
data class HomeworkFile(val id: String, val name: String, val size: Int) {
    internal val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

internal data class HomeworkFileDraft(val info: HomeworkFile, val bytes: ByteArray? = null)
internal data class PickedHomeworkFile(val name: String, val bytes: ByteArray)
internal data class HomeworkFileSelection(val files: List<PickedHomeworkFile>, val skipped: Boolean)

internal enum class HomeworkPreviewKind(val mime: String) {
    Pdf("application/pdf"),
    Word("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    Spreadsheet("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    Slides("application/vnd.openxmlformats-officedocument.presentationml.presentation"),
    Mp3("audio/mpeg"), M4a("audio/mp4"), Ogg("audio/ogg"), Opus("audio/ogg"),
    Wav("audio/wav"), Webm("audio/webm"), Aac("audio/aac"), Flac("audio/flac");

    val audio: Boolean get() = mime.startsWith("audio/")
}

internal fun HomeworkFile.previewKind(): HomeworkPreviewKind? = when (extension) {
    "pdf" -> HomeworkPreviewKind.Pdf
    "docx" -> HomeworkPreviewKind.Word
    "xlsx" -> HomeworkPreviewKind.Spreadsheet
    "pptx" -> HomeworkPreviewKind.Slides
    "mp3" -> HomeworkPreviewKind.Mp3
    "m4a", "mp4a" -> HomeworkPreviewKind.M4a
    "ogg", "oga" -> HomeworkPreviewKind.Ogg
    "opus" -> HomeworkPreviewKind.Opus
    "wav" -> HomeworkPreviewKind.Wav
    "webm" -> HomeworkPreviewKind.Webm
    "aac" -> HomeworkPreviewKind.Aac
    "flac" -> HomeworkPreviewKind.Flac
    else -> null
}

internal fun homeworkFileName(name: String): String =
    name.substringAfterLast('/').substringAfterLast('\\').filterNot(Char::isISOControl).trim()
        .let { value ->
            if (value.length <= 200) value else {
                val suffix = value.substringAfterLast('.', "").take(24)
                value.take(199 - suffix.length) + "." + suffix
            }
        }.takeUnless { it.isBlank() || it == "." || it == ".." } ?: "Вложение"

@Composable
internal expect fun rememberHomeworkFilePicker(
    slots: Int,
    remainingBytes: Int,
    onProcessing: (Boolean) -> Unit,
    onResult: (HomeworkFileSelection) -> Unit
): () -> Unit

@Composable
internal expect fun rememberSaveHomeworkFile(onError: () -> Unit): (HomeworkFile, ByteArray) -> Unit

internal expect fun HomeworkPreviewKind.supportedInApp(): Boolean

@Composable
internal expect fun HomeworkFilePreview(
    kind: HomeworkPreviewKind,
    bytes: ByteArray,
    modifier: Modifier = Modifier,
    onError: () -> Unit
)
