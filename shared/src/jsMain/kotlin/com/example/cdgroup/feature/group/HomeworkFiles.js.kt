package com.example.cdgroup.feature.group

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.HtmlElementView
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.Uint8Array
import org.khronos.webgl.get
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLAudioElement
import org.w3c.dom.HTMLDivElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLIFrameElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.parsing.DOMParser
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag
import org.w3c.dom.url.URL
import kotlin.js.Promise

@JsModule("docx-preview")
@JsNonModule
private external object WordRenderer {
    fun renderAsync(data: dynamic, body: HTMLElement, styles: HTMLElement, options: dynamic): Promise<dynamic>
}

@JsModule("fflate")
@JsNonModule
private external object OfficeArchive {
    fun unzipSync(bytes: dynamic, options: dynamic): dynamic
    fun strFromU8(bytes: dynamic): String
}

@Composable
internal actual fun rememberHomeworkFilePicker(
    slots: Int,
    remainingBytes: Int,
    onProcessing: (Boolean) -> Unit,
    onResult: (HomeworkFileSelection) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val options by rememberUpdatedState(slots to remainingBytes)
    val result by rememberUpdatedState(onResult)
    val processing by rememberUpdatedState(onProcessing)
    return {
        val input = document.createElement("input") as HTMLInputElement
        input.type = "file"
        input.multiple = true
        input.onchange = {
            val files = input.files
            if (files != null && files.length > 0) {
                processing(true)
                val (count, available) = options
                scope.launch {
                    try {
                        var remaining = available
                        val picked = mutableListOf<PickedHomeworkFile>()
                        for (index in 0 until files.length) {
                            if (picked.size >= count || remaining == 0) break
                            val file = files.item(index) ?: continue
                            val size = file.size.toDouble()
                            if (size <= 0 || size > minOf(HomeworkFileBytes, remaining)) continue
                            try {
                                val bytes = Int8Array((file.asDynamic().arrayBuffer() as Promise<ArrayBuffer>).await())
                                picked.add(PickedHomeworkFile(homeworkFileName(file.name), ByteArray(bytes.length) { bytes[it] }))
                                remaining -= bytes.length
                            } catch (cause: CancellationException) {
                                throw cause
                            } catch (_: Exception) {
                                continue
                            }
                        }
                        result(HomeworkFileSelection(picked, picked.size != files.length))
                    } finally {
                        processing(false)
                    }
                }
            }
        }
        input.click()
    }
}

private fun homeworkBlob(bytes: ByteArray, mime: String) =
    Blob(arrayOf(bytes.unsafeCast<Int8Array>()), BlobPropertyBag(type = mime))

private fun ByteArray.asUnsignedBytes(): Uint8Array {
    val view = unsafeCast<Int8Array>()
    return Uint8Array(view.buffer, view.byteOffset, view.length)
}

@Composable
internal actual fun rememberSaveHomeworkFile(onError: () -> Unit): (HomeworkFile, ByteArray) -> Unit = { file, bytes ->
    try {
        val url = URL.createObjectURL(homeworkBlob(bytes, "application/octet-stream"))
        try {
            val link = document.createElement("a") as HTMLAnchorElement
            link.href = url
            link.download = homeworkFileName(file.name)
            link.click()
        } finally {
            window.setTimeout({ URL.revokeObjectURL(url) }, 30_000)
        }
    } catch (_: Exception) {
        onError()
    }
}

internal actual fun HomeworkPreviewKind.supportedInApp() = true

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun HomeworkFilePreview(
    kind: HomeworkPreviewKind,
    bytes: ByteArray,
    modifier: Modifier,
    onError: () -> Unit
) {
    val error by rememberUpdatedState(onError)
    var source by remember(kind, bytes) { mutableStateOf("") }
    var html by remember(kind, bytes) { mutableStateOf("") }

    if (kind.audio || kind == HomeworkPreviewKind.Pdf) {
        DisposableEffect(kind, bytes) {
            val valid = kind != HomeworkPreviewKind.Pdf || bytes.take(5).toByteArray().decodeToString() == "%PDF-"
            val url = if (valid) URL.createObjectURL(homeworkBlob(bytes, kind.mime)) else ""
            if (valid) source = url else error()
            onDispose { if (url.isNotEmpty()) URL.revokeObjectURL(url) }
        }
    } else {
        LaunchedEffect(kind, bytes) {
            try {
                val files = officeFiles(bytes, kind)
                val body = document.createElement("div") as HTMLDivElement
                when (kind) {
                    HomeworkPreviewKind.Word -> {
                        val styles = document.createElement("div") as HTMLDivElement
                        val options = js("({ renderAltChunks: false, useBase64URL: true })")
                        WordRenderer.renderAsync(bytes.asUnsignedBytes(), body, styles, options).await()
                        body.insertBefore(styles, body.firstChild)
                    }
                    HomeworkPreviewKind.Spreadsheet -> renderWorkbook(files, body)
                    HomeworkPreviewKind.Slides -> renderSlides(files, body)
                    else -> Unit
                }
                val active = body.querySelectorAll("script, iframe, object, embed, meta, link, base, form")
                for (index in 0 until active.length) {
                    val node = active.item(index)
                    node?.parentNode?.removeChild(node)
                }
                val links = body.querySelectorAll("a[href]")
                for (index in 0 until links.length) {
                    (links.item(index) as? HTMLElement)?.removeAttribute("href")
                }
                html = """
                    <!doctype html><meta charset="utf-8">
                    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; font-src data:; style-src 'unsafe-inline'">
                    <style>
                    body{margin:${if (kind == HomeworkPreviewKind.Word) "0" else "12px"};background:#fff;color:#182230;font:16px system-ui,sans-serif}
                    img{max-width:100%;height:auto}table{border-collapse:collapse;margin-bottom:20px}
                    td{padding:6px 9px;border:1px solid #bcc6d3;min-width:2em;white-space:pre-wrap}
                    section{margin-bottom:16px;padding:12px;border:1px solid #bcc6d3}
                    </style>
                """.trimIndent() + body.innerHTML + if (kind == HomeworkPreviewKind.Word) """
                    <style>
                    .docx-wrapper{background:#fff;padding:0;align-items:flex-start}
                    .docx-wrapper > section.docx{border:0;box-shadow:none;margin-inline:auto;margin-bottom:0}
                    .docx-wrapper > section.docx + section.docx{border-top:1px solid #e2e8f0}
                    </style>
                """.trimIndent() else ""
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                error()
            }
        }
    }
    if (source.isEmpty() && html.isEmpty()) return
    key(kind, bytes) {
        HtmlElementView(
            modifier = if (kind.audio) modifier.height(54.dp) else modifier,
            factory = {
                if (kind.audio) {
                    (document.createElement("audio") as HTMLAudioElement).apply {
                        controls = true
                        preload = "metadata"
                        style.cssText = "display:block;width:100%;height:100%;margin:0;"
                        src = source
                        addEventListener("error", { error() })
                    }
                } else {
                    (document.createElement("iframe") as HTMLIFrameElement).apply {
                        title = "Предпросмотр вложения"
                        style.cssText = "display:block;border:0;border-radius:19px;width:100%;height:100%;background:#fff;"
                        if (kind == HomeworkPreviewKind.Pdf) {
                            src = source
                        } else {
                            setAttribute("sandbox", "")
                            setAttribute("srcdoc", html)
                        }
                    }
                }
            },
            onRelease = {
                if (it is HTMLAudioElement) {
                    it.pause()
                    it.removeAttribute("src")
                    it.load()
                }
            }
        )
    }
}

private fun officeFiles(bytes: ByteArray, kind: HomeworkPreviewKind): dynamic {
    var total = 0L
    var count = 0
    val options = js("({})")
    options.filter = { entry: dynamic ->
        val size = (entry.originalSize as Number).toLong()
        total += size
        count++
        check(size >= 0 && total <= 32 * 1024 * 1024 && count <= 1_500)
        val name = entry.name as String
        when (kind) {
            HomeworkPreviewKind.Spreadsheet -> name == "xl/sharedStrings.xml" || sheetPattern.matches(name)
            HomeworkPreviewKind.Slides -> slidePattern.matches(name)
            else -> false
        }
    }
    return OfficeArchive.unzipSync(bytes.asUnsignedBytes(), options)
}

private val sheetPattern = Regex("xl/worksheets/sheet(\\d+)\\.xml")
private val slidePattern = Regex("ppt/slides/slide(\\d+)\\.xml")
private val cellPattern = Regex("([A-Z]+)([0-9]+)")

private fun xml(bytes: dynamic) = DOMParser().parseFromString(OfficeArchive.strFromU8(bytes), "application/xml")

private fun org.w3c.dom.Element.parts(name: String): List<org.w3c.dom.Element> {
    val nodes = getElementsByTagNameNS("*", name)
    return (0 until nodes.length).mapNotNull { nodes.item(it) }
}

private fun HTMLElement.add(tag: String, text: String? = null): HTMLElement =
    (ownerDocument!!.createElement(tag) as HTMLElement).also { element ->
        if (text != null) element.textContent = text
        appendChild(element)
    }

private fun entries(files: dynamic, pattern: Regex): List<Pair<Int, String>> {
    val names = js("Object.keys(files)").unsafeCast<Array<String>>()
    return names.mapNotNull { path -> pattern.matchEntire(path)?.groupValues?.get(1)?.toIntOrNull()?.let { it to path } }
        .sortedBy { it.first }
}

private fun renderWorkbook(files: dynamic, body: HTMLElement) {
    val sheets = entries(files, sheetPattern)
    check(sheets.isNotEmpty())
    val sharedFile = files["xl/sharedStrings.xml"]
    val shared = if (sharedFile == null) emptyList() else {
        xml(sharedFile).documentElement?.parts("si")
            ?.map { rich -> rich.parts("t").joinToString("") { it.textContent.orEmpty() } }.orEmpty()
    }
    for ((number, path) in sheets.take(12)) {
        body.add("h2", "Лист $number")
        val rows = xml(files[path]).documentElement?.parts("row").orEmpty()
        val table = body.add("table")
        var clipped = rows.size > 200
        for (row in rows.take(200)) {
            val tr = table.add("tr")
            var previousColumn = 0
            for (cell in row.parts("c")) {
                val ref = cellPattern.matchEntire(cell.getAttribute("r").orEmpty())
                val column = ref?.groupValues?.get(1)?.take(3)?.fold(0) { result, ch -> result * 26 + (ch - 'A' + 1) }
                    ?: (previousColumn + 1)
                if (column !in 1..30) {
                    clipped = true
                    continue
                }
                while (previousColumn + 1 < column) {
                    tr.add("td")
                    previousColumn++
                }
                val raw = cell.parts("v").firstOrNull()?.textContent.orEmpty()
                val value = when (cell.getAttribute("t")) {
                    "s" -> raw.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                    "inlineStr" -> cell.parts("t").joinToString("") { it.textContent.orEmpty() }
                    else -> raw
                }
                tr.add("td", value.take(4000))
                previousColumn = column
            }
        }
        if (clipped) body.add("p", "В предпросмотре до 200 строк и 30 столбцов. Полная таблица доступна в оригинале.")
    }
    if (sheets.size > 12) body.add("p", "Показано до 12 листов.")
}

private fun renderSlides(files: dynamic, body: HTMLElement) {
    val slides = entries(files, slidePattern)
    check(slides.isNotEmpty())
    body.add("p", "Текстовый предпросмотр презентации")
    for ((number, path) in slides.take(100)) {
        val section = body.add("section")
        section.add("h2", "Слайд $number")
        val paragraphs = xml(files[path]).documentElement?.parts("p").orEmpty()
        for (paragraph in paragraphs.take(150)) {
            val line = paragraph.parts("t").joinToString("") { it.textContent.orEmpty() }.take(4000)
            if (line.isNotBlank()) section.add("p", line)
        }
    }
    if (slides.size > 100) body.add("p", "Показано до 100 слайдов.")
}
