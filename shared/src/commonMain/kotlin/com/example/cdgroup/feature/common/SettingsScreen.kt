package com.example.cdgroup.feature.common

import com.example.cdgroup.ui.haptics.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.auth.LegalDocument
import com.example.cdgroup.feature.auth.LegalRelease
import com.example.cdgroup.feature.auth.LocalLegalDocumentOpener
import com.example.cdgroup.feature.telegram.TelegramConnectionControl
import com.example.cdgroup.feature.telegram.TelegramDisconnectDialog
import com.example.cdgroup.feature.telegram.rememberTelegramConnection
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.resources.*
import com.example.cdgroup.ui.theme.*
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.config.AppVersionName
import com.example.cdgroup.ui.components.glassCard
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

class AppUpdateSettings(
    val versionName: String,
    val checking: Boolean,
    val check: () -> Unit
)

val LocalAppUpdateSettings = staticCompositionLocalOf<AppUpdateSettings?> { null }

private val SettingsBlue: Color @Composable get() = LocalAppColors.current.accentBlue
private val SettingsMuted: Color @Composable get() = LocalAppColors.current.secondaryText

@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    legalRelease: LegalRelease?,
    legalLoading: Boolean,
    legalError: String?,
    onRetryDocuments: () -> Unit
) {
    BackHandler(onBack = onBack)
    val updates = LocalAppUpdateSettings.current
    val theme = LocalThemePreference.current
    val haptics = LocalAppHaptics.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val openDocument = LocalLegalDocumentOpener.current
    val soon = { scope.launch { snackbar.showSnackbar("Скоро добавим ссылку") }; Unit }
    val telegram = rememberTelegramConnection()
    var confirmingTelegramDisconnect by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBackButton("На главную", onBack, bordered = true)
                Text("Настройки", color = GlassInk, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsCard("Интерфейс") {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsIcon(Res.drawable.ic_palette)
                            Text("Тема оформления", color = GlassInk, fontWeight = FontWeight.Medium)
                        }
                        Row(Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(14.dp))
                            .background(LocalAppColors.current.subtleFill).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ThemeMode.entries.forEach { option ->
                                val selected = theme.mode == option
                                Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) SettingsBlue else Color.Transparent)
                                    .selectable(selected, role = Role.RadioButton, onClick = { if (!selected) { theme.select(option); haptics.play(HapticCue.Selection) } })
                                    .padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(option.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else SettingsMuted)
                                }
                            }
                        }
                    }
                    if (haptics.supportsVibration) {
                        val vibration = haptics.enabled
                        SettingsDivider()
                        Row(Modifier.fillMaxWidth().toggleable(vibration, role = Role.Switch, onValueChange = { haptics.selectEnabled(it) })
                            .padding(20.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsIcon(Res.drawable.ic_vibration)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Вибрация", color = GlassInk, fontWeight = FontWeight.Medium)
                                Text("Отклик при нажатиях и отметках", color = SettingsMuted, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                            Switch(checked = vibration, onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = SettingsBlue,
                                    uncheckedThumbColor = SettingsMuted, uncheckedTrackColor = LocalAppColors.current.subtleFill, uncheckedBorderColor = Color.Transparent))
                        }
                    }
                }
                SettingsCard("Связь и поддержка") {
                    TelegramConnectionControl(
                        connection = telegram,
                        onRequestDisconnect = { confirmingTelegramDisconnect = true },
                        entry = { title, subtitle, enabled, loading, onClick ->
                            SettingsLink(Res.drawable.ic_telegram, title, subtitle, onClick, enabled, loading)
                        }
                    )
                    SettingsDivider()
                    SettingsLink(Res.drawable.ic_support, "Написать в поддержку", onClick = soon)
                }
                SettingsCard("О приложении") {
                    if (updates != null) {
                        SettingsLink(
                            Res.drawable.ic_document,
                            "Проверить обновления",
                            onClick = updates.check,
                            enabled = !updates.checking,
                            loading = updates.checking
                        )
                        SettingsDivider()
                    }
                    SettingsLink(Res.drawable.ic_document, "Политика обработки персональных данных", onClick = {
                        legalRelease?.let { openDocument(LegalDocument("Политика обработки персональных данных", it.policyText)) }
                    }, enabled = legalRelease != null)
                    SettingsDivider()
                    SettingsLink(Res.drawable.ic_document, "Согласие на обработку данных", onClick = {
                        legalRelease?.let { openDocument(LegalDocument("Согласие на обработку данных", it.consentText)) }
                    }, enabled = legalRelease != null)
                    SettingsDivider()
                    SettingsLink(Res.drawable.ic_document, "Условия пользования", onClick = {
                        legalRelease?.let { openDocument(LegalDocument("Условия пользования", it.termsText)) }
                    }, enabled = legalRelease != null)
                    if (legalRelease == null) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                            Text(if (legalLoading) "Загружаем документы…" else legalError ?: "Документы пока недоступны",
                                color = SettingsMuted, fontSize = 12.sp)
                            if (!legalLoading) TextButton(onClick = onRetryDocuments) { Text("Повторить", color = SettingsBlue) }
                        }
                    }
                }
                Text("CDGroup • Версия ${updates?.versionName ?: AppVersionName}", Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 28.dp),
                    color = SettingsMuted, fontSize = 12.sp)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
        if (confirmingTelegramDisconnect) {
            TelegramDisconnectDialog(
                onDismiss = { confirmingTelegramDisconnect = false },
                onConfirm = {
                    confirmingTelegramDisconnect = false
                    telegram.disconnect()
                }
            )
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.78f)) {
        Text(title, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
            color = GlassInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = LocalAppColors.current.subtleFill, thickness = 1.dp)
}

@Composable
private fun SettingsIcon(icon: DrawableResource) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(LocalAppColors.current.accentBlue.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(21.dp), tint = SettingsBlue)
    }
}

@Composable
private fun SettingsLink(icon: DrawableResource, title: String, subtitle: String? = null, onClick: () -> Unit, enabled: Boolean = true, loading: Boolean = false) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsIcon(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = if (enabled) GlassInk else SettingsMuted, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            subtitle?.let { Text(it, color = SettingsMuted, fontSize = 12.sp, lineHeight = 17.sp) }
        }
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = SettingsBlue, strokeWidth = 2.dp)
        } else {
            Icon(painterResource(Res.drawable.ic_keyboard_arrow_right), null, Modifier.size(20.dp), tint = SettingsMuted)
        }
    }
}
