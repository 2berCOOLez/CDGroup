package com.example.cdgroup.feature.telegram

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.cdgroup.resources.ic_telegram
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun TelegramDisconnectDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = LocalAppColors.current
    val coral = Color(0xFFEF4444)
    val confirmFill = Color(0xFFDC2626)
    val iconTint = if (colors.isDark) Color(0xFFF87171) else confirmFill
    val buttonShape = RoundedCornerShape(16.dp)
    val buttonPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    var secondsLeft by remember { mutableIntStateOf(3) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }

    GlassDialog(onDismissRequest = onDismiss, backgroundBaseColor = colors.backgroundBase) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(52.dp)
                    .background(coral.copy(alpha = 0.12f), CircleShape)
                    .border(1.dp, coral.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(Res.drawable.ic_telegram), contentDescription = null, tint = iconTint)
            }
            Text(
                "Отключить Telegram?",
                modifier = Modifier.semantics { heading() },
                color = colors.primaryText,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                "Уведомления CDGroup перестанут приходить в Telegram. Подключить Telegram снова можно в настройках.",
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = buttonShape,
                    border = if (colors.isDark) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFF0F2F5),
                        contentColor = colors.secondaryText
                    ),
                    contentPadding = buttonPadding
                ) {
                    Text("Отмена", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                RoundedButton(
                    onClick = onConfirm,
                    enabled = secondsLeft == 0,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = confirmFill,
                        contentColor = Color.White,
                        disabledContainerColor = coral.copy(alpha = 0.12f),
                        disabledContentColor = iconTint
                    ),
                    contentPadding = buttonPadding
                ) {
                    Text(
                        if (secondsLeft > 0) "Отключить ($secondsLeft)" else "Отключить",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
