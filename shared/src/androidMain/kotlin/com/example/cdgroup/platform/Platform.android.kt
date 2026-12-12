package com.example.cdgroup.platform

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler as AndroidBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.example.cdgroup.ui.navigation.LocalScreenActive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    AndroidBackHandler(enabled && LocalScreenActive.current, onBack)
}

@Composable
internal actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

@Composable
internal actual fun rememberPhotoPicker(maxSize: Int, onResult: (ByteArray?) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val callback = rememberUpdatedState(onResult)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                try {
                    resolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)?.let { toJpeg(it, maxSize) }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            callback.value(bytes)
        }
    }
    return { picker.launch("image/*") }
}

private fun toJpeg(image: Bitmap, maxSize: Int): ByteArray? {
    val scale = minOf(1f, maxSize.toFloat() / maxOf(image.width, image.height))
    val resized = if (scale < 1f) Bitmap.createScaledBitmap(
        image, (image.width * scale).toInt().coerceAtLeast(1),
        (image.height * scale).toInt().coerceAtLeast(1), true
    ) else image
    return try {
        ByteArrayOutputStream().use { output ->
            if (resized.compress(Bitmap.CompressFormat.JPEG, 82, output)) output.toByteArray() else null
        }
    } finally {
        if (resized !== image) resized.recycle()
        image.recycle()
    }
}

internal actual fun decodePhoto(bytes: ByteArray): ImageBitmap? =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

internal actual fun connectionError(causes: List<Throwable>): String? = when {
    causes.any { it is UnknownHostException || it is ConnectException } ->
        "Нет соединения с сервером. Проверьте интернет"
    causes.any { it is SocketTimeoutException } -> "Сервер не ответил. Попробуйте ещё раз"
    else -> null
}

internal actual fun keyboardDialogProperties() = DialogProperties(decorFitsSystemWindows = false)

@Composable
internal actual fun rememberOpenMailApp(): () -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        openMail@{
            val mail = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
            if (context.packageManager.queryIntentActivities(mail, 0).isEmpty()) {
                return@openMail false
            }
            val chooser = Intent.createChooser(mail, "Открыть почту")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(chooser)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}

@Composable
internal actual fun WebSubmitOnEnter(enabled: Boolean, onSubmit: () -> Unit) = Unit
