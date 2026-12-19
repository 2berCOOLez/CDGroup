package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_delete
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private val MemberRemovalActionShape = RoundedCornerShape(16.dp)

@Composable
internal fun MemberRemovalDialog(
    member: GroupMember,
    confirming: Boolean,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onRequestConfirmation: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalAppColors.current
    val red = Color(0xFFEF4444)
    val dangerInk = if (colors.isDark) Color(0xFFF87171) else Color(0xFFB3261E)
    val dangerFill = if (colors.isDark) red.copy(alpha = 0.16f) else Color(0xFFFEE2E2)
    val cancelFill = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFF0F2F5)
    val cancelInk = if (colors.isDark) Color(0xFFE2E8F0) else colors.secondaryText
    val name = member.fullName?.takeIf { it.isNotBlank() } ?: member.username ?: "Ученик"
    var secondsLeft by remember(member.userId, confirming) { mutableIntStateOf(3) }
    LaunchedEffect(member.userId, confirming) {
        if (confirming) {
            while (secondsLeft > 0) {
                delay(1000)
                secondsLeft--
            }
        }
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        dismissEnabled = !busy,
        maxWidth = 400.dp,
        cornerRadius = 28.dp,
        backgroundBaseColor = colors.backgroundBase
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier.size(52.dp).background(dangerFill, CircleShape)
                    .then(if (colors.isDark) Modifier.border(1.dp, red.copy(alpha = 0.30f), CircleShape) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(Res.drawable.ic_delete), null, tint = dangerInk)
            }
            Text(name, color = colors.primaryText, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text("Исключить ученика?", color = colors.primaryText, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (confirming) {
                Text("Участник потеряет доступ к группе. Его баллы и стрики в этой группе будут удалены.",
                    color = colors.secondaryText, textAlign = TextAlign.Center)
                error?.let { Text(it, color = dangerInk, textAlign = TextAlign.Center) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundedButton(
                    onClick = onDismiss,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = MemberRemovalActionShape,
                    border = if (colors.isDark) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cancelFill, contentColor = cancelInk,
                        disabledContainerColor = cancelFill, disabledContentColor = cancelInk.copy(alpha = 0.5f)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) { Text("Отмена", fontWeight = FontWeight.SemiBold) }
                RoundedButton(
                    onClick = if (confirming) onConfirm else onRequestConfirmation,
                    enabled = !busy && (!confirming || secondsLeft == 0),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = MemberRemovalActionShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = red, contentColor = Color.White,
                        disabledContainerColor = red.copy(alpha = 0.5f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(when {
                        busy -> "Исключаем…"
                        confirming && secondsLeft > 0 -> "Исключить ($secondsLeft)"
                        else -> "Исключить"
                    }, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
