package com.example.cdgroup.feature.group

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.CancellationException

@Composable
internal fun HomeworkPhotoAttachments(
    photos: List<HomeworkAnswerPhoto>,
    attemptId: String?,
    onLoad: suspend (String, String) -> Photo,
    onPreview: (Photo) -> Unit,
    enabled: Boolean = true,
    onRemove: ((String) -> Unit)? = null
) {
    if (photos.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeworkPhotoThumbnails(photos, attemptId, onLoad, onPreview, enabled, onRemove)
    }
}

@Composable
internal fun HomeworkPhotoThumbnails(
    photos: List<HomeworkAnswerPhoto>,
    attemptId: String?,
    onLoad: suspend (String, String) -> Photo,
    onPreview: (Photo) -> Unit,
    enabled: Boolean,
    onRemove: ((String) -> Unit)?,
    tileSize: Dp = 72.dp
) {
    photos.forEachIndexed { index, attachment ->
        key(attemptId, attachment.id) {
            HomeworkPhotoThumbnail(
                attachment = attachment,
                attemptId = attemptId,
                number = index + 1,
                onLoad = onLoad,
                enabled = enabled,
                tileSize = tileSize,
                onPreview = onPreview,
                onRemove = onRemove?.let { remove -> { remove(attachment.id) } }
            )
        }
    }
}

@Composable
private fun HomeworkPhotoThumbnail(
    attachment: HomeworkAnswerPhoto,
    attemptId: String?,
    number: Int,
    onLoad: suspend (String, String) -> Photo,
    enabled: Boolean,
    tileSize: Dp,
    onPreview: (Photo) -> Unit,
    onRemove: (() -> Unit)?
) {
    val colors = LocalAppColors.current
    var downloaded by remember { mutableStateOf<Photo?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        if (attachment.local != null || attemptId == null) return@LaunchedEffect
        failed = false
        try {
            downloaded = onLoad(attemptId, attachment.id)
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            failed = true
        }
    }
    val photo = attachment.local ?: downloaded
    val bitmap = remember(photo) { photo?.decode(HomeworkAnswerPhotoMaxSide) }
    Box(
        Modifier.size(tileSize).clip(RoundedCornerShape(14.dp)).background(colors.subtleFill),
        contentAlignment = Alignment.Center
    ) {
        when {
            photo != null && bitmap != null -> {
                Image(
                    bitmap,
                    contentDescription = "Открыть фото $number",
                    modifier = Modifier.fillMaxSize().clickable(enabled = enabled, role = Role.Button) { onPreview(photo) },
                    contentScale = ContentScale.Crop
                )
            }
            failed || photo != null -> {
                IconButton(onClick = { retry++ }, enabled = enabled && attachment.local == null) {
                    Icon(Icons.Rounded.Refresh, "Не удалось загрузить фото $number. Повторить", tint = colors.secondaryText)
                }
            }
            else -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.accentBlue)
        }
        if (onRemove != null) {
            HomeworkAttachmentRemoveButton(
                onClick = onRemove,
                label = "Удалить фото $number",
                modifier = Modifier.align(Alignment.TopEnd),
                enabled = enabled
            )
        }
    }
}

@Composable
internal fun HomeworkAttachmentRemoveButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier.size(32.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(top = 4.dp, end = 4.dp),
        contentAlignment = Alignment.TopEnd
    ) {
        Icon(
            Icons.Rounded.Close, label,
            Modifier.size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)).padding(3.dp),
            tint = Color.White
        )
    }
}
