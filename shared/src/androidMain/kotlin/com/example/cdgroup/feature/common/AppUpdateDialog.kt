package com.example.cdgroup.feature.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_refresh
import com.example.cdgroup.resources.ic_system_update
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.painterResource

@Composable
fun AppUpdateDialog(
    versionName: String,
    downloading: Boolean,
    onUpdate: () -> Unit,
    onSkip: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    val actionShape = RoundedCornerShape(16.dp)
    val actionPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    val updateIcon = painterResource(Res.drawable.ic_refresh)

    GlassDialog(
        onDismissRequest = onDismiss,
        dismissEnabled = !downloading && onSkip != null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(56.dp).background(colors.accentBlue.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_system_update),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = colors.accentBlue
                    )
                }
                Text(
                    text = "Версия $versionName",
                    modifier = Modifier.background(colors.accentBlue.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    color = colors.accentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Доступно обновление",
                    modifier = Modifier.semantics { heading() },
                    color = colors.primaryText,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = "Вышла новая версия CDGroup с улучшениями и исправлениями",
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundedButton(
                    onClick = onUpdate,
                    enabled = !downloading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = actionShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentBlue,
                        contentColor = Color.White,
                        disabledContainerColor = colors.accentBlue.copy(alpha = 0.65f),
                        disabledContentColor = Color.White
                    ),
                    contentPadding = actionPadding
                ) {
                    if (downloading) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(updateIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (downloading) "Скачиваем обновление…" else "Обновить",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                if (onSkip != null) {
                    RoundedButton(
                        onClick = onSkip,
                        enabled = !downloading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        shape = actionShape,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.subtleFill,
                            contentColor = colors.secondaryText
                        ),
                        contentPadding = actionPadding
                    ) {
                        Text("Пропустить эту версию", textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
