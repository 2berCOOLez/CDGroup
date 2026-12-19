package com.example.cdgroup.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.auth.AuthAccount
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.feature.common.PhotoActionMenu
import com.example.cdgroup.feature.common.ProfileRules
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.rememberPhotoPicker
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_edit
import com.example.cdgroup.resources.ic_envelope
import com.example.cdgroup.resources.ic_exit
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.FixedBackButtonLayout
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton
import org.jetbrains.compose.resources.painterResource

private val ProfileActionShape = RoundedCornerShape(18.dp)
private val SignOutColor = Color(0xFFA33747)

@Composable
fun ProfileScreen(
    account: AuthAccount,
    state: ProfileUiState,
    onNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onAvatarSelected: (ByteArray?) -> Unit,
    onAvatarRemove: () -> Unit,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    accountActions: @Composable () -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    var showAvatarMenu by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<Photo?>(null) }
    val editing = state.editing || !state.complete
    val goBack = onBack?.let { if (state.editing && state.complete) onCancel else it }
    BackHandler(enabled = goBack != null) { goBack?.invoke() }
    val picker = rememberPhotoPicker(512) { bytes ->
        if (bytes != null && !editing) onEdit()
        onAvatarSelected(bytes)
    }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val scrollState = rememberScrollState()
        FixedBackButtonLayout(
            label = if (editing) "К профилю" else "Назад",
            onBack = goBack,
            scrollState = scrollState,
            modifier = Modifier.fillMaxSize()
        ) { backButtonAnchor ->
            Column(
                Modifier.fillMaxSize().verticalScroll(scrollState).heightIn(min = maxHeight)
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    Modifier.widthIn(max = 520.dp).fillMaxWidth().glassCard(28.dp, opacity = 0.68f).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (goBack != null) {
                            Spacer(backButtonAnchor.size(48.dp))
                        }
                        Text(
                            when {
                                state.loading -> "Мой профиль"
                                !state.complete -> "Создание профиля"
                                editing -> "Редактировать профиль"
                                else -> "Мой профиль"
                            },
                            modifier = Modifier.weight(1f),
                            color = GlassInk, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (state.loading) {
                        Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = GlassAccent)
                        }
                    } else if (state.error != null && !state.editing && !state.complete) {
                        Text(state.error, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetry) { Text("Повторить", color = GlassAccent) }
                        ProfileSignOutButton(onSignOut)
                        accountActions()
                    } else {
                        Box(
                            Modifier.size(96.dp).clip(CircleShape)
                                .background(Color(0xFFE9EEFF)).border(3.dp, Color.White, CircleShape)
                                .clickable(onClickLabel = "Действия с фото профиля") { showAvatarMenu = true }
                                .padding(3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val bitmap = remember(state.avatar) { state.avatar?.decode() }
                            if (bitmap != null) {
                                Image(bitmap, "Фото профиля", Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop)
                            } else {
                                Text(state.fullName.trim().firstOrNull()?.uppercase() ?: "П",
                                    color = GlassAccent, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (editing) {
                            val fieldsVisible = !showAvatarMenu && viewingPhoto == null
                            val colors = LocalAppColors.current
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White.copy(alpha = if (colors.isDark) 0.07f else 0.60f),
                                unfocusedContainerColor = Color.White.copy(alpha = if (colors.isDark) 0.07f else 0.48f),
                                focusedTextColor = GlassInk, unfocusedTextColor = GlassInk,
                                focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else GlassAccent,
                                unfocusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else GlassMuted.copy(alpha = 0.5f),
                                focusedPlaceholderColor = colors.secondaryText, unfocusedPlaceholderColor = colors.secondaryText,
                                cursorColor = GlassAccent
                            )
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Column {
                                    ProfileLabel("ИМЯ И ФАМИЛИЯ")
                                    PlatformProfileField(ProfileFieldKind.FullName, state.fullName, onNameChange, fieldsVisible) {
                                        OutlinedTextField(
                                            value = state.fullName, onValueChange = onNameChange,
                                            placeholder = { Text(ProfileFieldKind.FullName.placeholder) }, singleLine = true,
                                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), colors = fieldColors
                                        )
                                    }
                                }
                                Column {
                                    ProfileLabel("ЮЗЕРНЕЙМ")
                                    PlatformProfileField(ProfileFieldKind.Username, state.username, onUsernameChange, fieldsVisible) {
                                        OutlinedTextField(
                                            value = state.username, onValueChange = onUsernameChange,
                                            prefix = { Text("@") }, placeholder = { Text(ProfileFieldKind.Username.placeholder) }, singleLine = true,
                                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), colors = fieldColors
                                        )
                                    }
                                }
                                Column {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        ProfileLabel("О СЕБЕ")
                                        Text("${state.bio.length}/${ProfileRules.bioMaxLength}", color = GlassMuted, fontSize = 11.sp)
                                    }
                                    PlatformProfileField(ProfileFieldKind.Bio, state.bio, onBioChange, fieldsVisible) {
                                        OutlinedTextField(
                                            value = state.bio, onValueChange = onBioChange,
                                            placeholder = { Text(ProfileFieldKind.Bio.placeholder) }, minLines = 3, maxLines = 4,
                                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), colors = fieldColors
                                        )
                                    }
                                }
                                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(state.fullName, color = GlassInk, fontSize = 27.sp, lineHeight = 32.sp,
                                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Text("@${state.username}", color = GlassMuted, textAlign = TextAlign.Center)
                                if (state.bio.isNotBlank()) {
                                    Text(state.bio, color = GlassInk, modifier = Modifier.padding(top = 7.dp),
                                        textAlign = TextAlign.Center)
                                }
                            }
                        }
                        Row(
                            Modifier.glassCard(18.dp, opacity = 0.56f).padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(painterResource(Res.drawable.ic_envelope), null, Modifier.size(17.dp), tint = GlassMuted)
                            Text(account.email, color = GlassInk, fontSize = 13.sp)
                        }
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RoundedButton(
                                onClick = if (editing) onSave else onEdit, enabled = !editing || !state.saving,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                                shape = ProfileActionShape,
                                colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
                            ) {
                                if (editing && state.saving) {
                                    CircularProgressIndicator(Modifier.size(23.dp), color = Color.White)
                                } else if (editing) {
                                    Text(if (state.complete) "Сохранить" else "Продолжить", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(painterResource(Res.drawable.ic_edit), null, Modifier.size(18.dp))
                                    Text("Редактировать профиль", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
                                }
                            }
                            if (!editing || !state.complete) {
                                ProfileSignOutButton(onSignOut)
                                accountActions()
                            }
                        }
                    }
                }
            }
        }
    }
    if (showAvatarMenu) PhotoActionMenu(
        title = "Фото профиля",
        hasPhoto = state.avatar != null,
        canEdit = true,
        onView = { viewingPhoto = state.avatar },
        onChange = picker,
        onDelete = { if (!editing) onEdit(); onAvatarRemove() },
        onDismiss = { showAvatarMenu = false }
    )
    viewingPhoto?.let { photo -> FullscreenPhotoViewer(photo, onDismiss = { viewingPhoto = null }) }
}

@Composable
private fun ProfileLabel(text: String) {
    Text(text, color = GlassMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun ProfileSignOutButton(onSignOut: () -> Unit) {
    val dark = LocalAppColors.current.isDark
    RoundedButton(
        onClick = onSignOut,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = ProfileActionShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = if (dark) 0.07f else 0.48f),
            contentColor = if (dark) Color(0xFFF87171) else SignOutColor
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.12f else 0.9f))
    ) {
        Icon(painterResource(Res.drawable.ic_exit), null, Modifier.size(18.dp))
        Text("Выйти из аккаунта", Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
    }
}
