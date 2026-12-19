package com.example.cdgroup.feature.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import com.example.cdgroup.ui.theme.LocalAppColors
import com.example.cdgroup.ui.components.GlassCheckbox
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.platform.BackHandler
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.KeyboardAwareDialog
import com.example.cdgroup.ui.components.RoundedButton
import androidx.compose.ui.text.input.VisualTransformation
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_warning
import com.example.cdgroup.resources.ic_visibility
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
internal fun ConsentControls(state: AuthUiState, onConsent: (Boolean) -> Unit, onAge: (Boolean) -> Unit) {
    val colors = LocalAppColors.current
    val openDocument = LocalLegalDocumentOpener.current
    val onTerms = LocalTermsChange.current
    val release = state.legalRelease
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = if (colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB),
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        ),
        focusedStyle = SpanStyle(textDecoration = TextDecoration.Underline),
        hoveredStyle = SpanStyle(textDecoration = TextDecoration.Underline)
    )
    val terms = buildAnnotatedString {
        append("Принимаю ")
        documentLink("условия пользования", LegalDocumentKind.Terms, release, linkStyles, openDocument)
    }
    val consent = buildAnnotatedString {
        append("Даю ")
        documentLink("согласие", LegalDocumentKind.Consent, release, linkStyles, openDocument)
        append(" на обработку персональных данных согласно ")
        documentLink("политике", LegalDocumentKind.Policy, release, linkStyles, openDocument)
    }
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, start = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ConsentCheckRow(AnnotatedString("Мне исполнилось 14 лет"), state.age14Checked, !state.isLoading, onAge)
        ConsentCheckRow(terms, state.termsChecked, release != null && !state.isLoading, onTerms)
        ConsentCheckRow(consent, state.consentChecked, release != null && !state.isLoading, onConsent)
        if (release == null) Text("Документы пока не опубликованы или не загружены",
            color = colors.secondaryText, fontSize = 12.sp)
    }
}

private fun AnnotatedString.Builder.documentLink(
    label: String,
    kind: LegalDocumentKind,
    release: LegalRelease?,
    styles: TextLinkStyles,
    openDocument: (LegalDocument) -> Unit
) {
    withLink(LinkAnnotation.Clickable(kind.name, styles) {
        openDocument(LegalDocument(kind.title, release?.let(kind::text), kind))
    }) {
        append(label)
    }
}

internal val LocalTermsChange = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

internal enum class LegalDocumentKind(val title: String) {
    Policy("Политика обработки персональных данных"),
    Consent("Согласие на обработку данных"),
    Terms("Условия пользования");

    fun text(release: LegalRelease): String = when (this) {
        Policy -> release.policyText
        Consent -> release.consentText
        Terms -> release.termsText
    }
}

internal data class LegalDocument(
    val title: String,
    val text: String? = null,
    val kind: LegalDocumentKind? = null
)
internal val LocalLegalDocumentOpener = staticCompositionLocalOf<(LegalDocument) -> Unit> { {} }

@Composable
internal fun LegalDocumentScreen(
    document: LegalDocument,
    onBack: () -> Unit,
    loading: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val titleInk = if (colors.isDark) colors.primaryText else Color(0xFF1E293B)
    val paragraphInk = if (colors.isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
    val tableInk = if (colors.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val tableFill = if (colors.isDark) Color.White.copy(alpha = 0.07f) else Color(0xFFF1F5F9)
    BackHandler { onBack() }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 20.dp),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GlassBackButton("Назад", onBack, bordered = true)
                val policy = document.title.startsWith("Политика")
                Text(if (policy) "Политика обработки\nперсональных данных" else document.title,
                    Modifier.weight(1f), fontSize = if (policy) 16.sp else 14.sp,
                    lineHeight = 21.sp, maxLines = if (policy) 2 else 1, softWrap = policy,
                    fontWeight = FontWeight.SemiBold, color = titleInk)
            }
            Column(Modifier.weight(1f).fillMaxWidth().glassCard(28.dp, opacity = 0.8f)
                .verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val text = document.text
                if (text == null) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (loading) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = colors.accentBlue)
                            Text("Загружаем документ…", color = paragraphInk)
                        } else {
                            Text(error ?: "Документ пока недоступен", color = paragraphInk)
                            TextButton(onClick = onRetry) { Text("Повторить", color = colors.accentBlue) }
                        }
                    }
                }
                text?.lines()?.filter { it.isNotBlank() }?.forEach { line ->
                    if ('|' in line) {
                        val cells = line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                        val separator = cells.all { cell -> cell.all { it == '-' || it == ':' || it.isWhitespace() } }
                        if (cells.isNotEmpty() && !separator) {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(tableFill).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(cells.first(), fontWeight = FontWeight.SemiBold, color = titleInk)
                                cells.drop(1).forEach { Text(it, color = tableInk, fontSize = 14.sp) }
                            }
                        }
                        return@forEach
                    }
                    val major = line.startsWith("# ")
                    val minor = line.startsWith("## ")
                    Text(when { major -> line.drop(2); minor -> line.drop(3); else -> line },
                        fontSize = if (major) 20.sp else if (minor) 16.sp else 14.sp,
                        fontWeight = if (major) FontWeight.Bold else if (minor) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (colors.isDark && (major || minor)) colors.primaryText else paragraphInk, modifier = Modifier.padding(top = if (major || minor) 10.dp else 0.dp))
                }
            }
        }
    }
}

@Composable
private fun ConsentCheckRow(label: AnnotatedString, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .toggleable(
                value = checked, enabled = enabled, role = Role.Checkbox,
                interactionSource = interactionSource, indication = null, onValueChange = onChange
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCheckbox(checked)
        // LinkAnnotation handles and consumes document taps; other text taps reach the row.
        Text(label, Modifier.weight(1f), color = if (colors.isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B),
            fontSize = 14.sp, lineHeight = 21.sp)
    }
}

@Composable
internal fun AccountDeletionControl(busy: Boolean, error: String?, onDelete: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var password by remember(open) { mutableStateOf("") }
    var confirmed by remember(open) { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))) { Text("Удалить аккаунт") }
    var visible by remember(open) { mutableStateOf(false) }
    if (open) KeyboardAwareDialog(onDismissRequest = { if (!busy) open = false }) {
        GlassDialog(onDismissRequest = { open = false }, dismissEnabled = !busy,
            maxWidth = 440.dp, backgroundBaseColor = Color.White, backgroundOpacity = 0.96f,
            cornerRadius = 28.dp, scrimColor = Color.Black.copy(alpha = 0.28f),
            panelModifier = Modifier.imePadding().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFEE2E2)),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(Res.drawable.ic_warning), null, Modifier.size(24.dp), tint = Color(0xFFEF4444))
                    }
                    Text("Удалить аккаунт?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                }
                Text("Будут удалены аккаунт, профиль, фото и учебные данные. Если вы учитель, также удалятся все ваши группы и задания для всех участников. Отменить действие нельзя.",
                    color = Color(0xFF475569), fontSize = 14.sp, lineHeight = 21.sp)
                Text("Очистка выполняется на сервере. Резервные копии и обращения по почте обрабатываются отдельно по правилам хранения.",
                    color = Color(0xFF64748B), fontSize = 13.sp, lineHeight = 19.sp)
                OutlinedTextField(value = password, onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    label = { Text("Пароль для подтверждения") }, singleLine = true, enabled = !busy,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }, enabled = !busy) {
                            Icon(painterResource(Res.drawable.ic_visibility),
                                if (visible) "Скрыть пароль" else "Показать пароль", tint = Color(0xFF64748B))
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF8FAFC), unfocusedContainerColor = Color(0xFFF8FAFC),
                        disabledContainerColor = Color(0xFFF1F5F9),
                        focusedTextColor = Color(0xFF0F172A), unfocusedTextColor = Color(0xFF0F172A),
                        focusedBorderColor = Color(0xFF2563EB), unfocusedBorderColor = Color(0xFFCBD5E1),
                        focusedLabelColor = Color(0xFF2563EB), unfocusedLabelColor = Color(0xFF64748B),
                        cursorColor = Color(0xFF2563EB)))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .toggleable(confirmed, enabled = !busy, role = Role.Checkbox, onValueChange = { confirmed = it })
                    .padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                    Checkbox(checked = confirmed, onCheckedChange = null, enabled = !busy,
                        modifier = Modifier.size(22.dp), colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEF4444)))
                    Text("Понимаю последствия и подтверждаю удаление", Modifier.padding(start = 12.dp),
                        color = Color(0xFF475569), fontSize = 14.sp, lineHeight = 22.sp)
                }
                error?.let { Text(it, color = Color(0xFFEF4444), fontSize = 14.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val shape = RoundedCornerShape(16.dp)
                    RoundedButton(onClick = { open = false }, enabled = !busy,
                        modifier = Modifier.weight(1f).height(48.dp), shape = shape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color(0xFF475569))) {
                        Text("Отмена", fontWeight = FontWeight.SemiBold)
                    }
                    RoundedButton(onClick = { onDelete(password); password = "" }, enabled = confirmed && password.isNotEmpty() && !busy,
                        modifier = Modifier.weight(1f).height(48.dp), shape = shape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White,
                            disabledContainerColor = Color(0xFFFEE2E2), disabledContentColor = Color(0xFFB98585))) {
                        Text(if (busy) "Удаление…" else "Удалить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
