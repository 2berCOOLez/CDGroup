package com.example.cdgroup.feature.teacher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.feature.common.GroupCurrency
import com.example.cdgroup.feature.group.GroupCurrencyEditor
import com.example.cdgroup.ui.navigation.ScreenHost
import com.example.cdgroup.feature.common.UsernameRules
import com.example.cdgroup.feature.group.GroupBadgeColor
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.rememberPhotoPicker
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.FixedBackButtonLayout
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateGroupScreen(
    invitees: String,
    invalidUsername: Boolean,
    creating: Boolean,
    error: String?,
    onInviteesChange: (String) -> Unit,
    onBack: () -> Unit,
    onCreate: (name: String, description: String, badgeColor: String, cover: Photo?, avatar: Photo?, emoji: String, currencyName: String) -> Unit
) {
    var currencyStep by rememberSaveable { mutableStateOf(false) }
    var emoji by rememberSaveable { mutableStateOf(GroupCurrency.defaultEmoji) }
    var currencyName by rememberSaveable { mutableStateOf(GroupCurrency.defaultName) }
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var badgeKey by rememberSaveable { mutableStateOf(GroupBadgeColor.Mint.key) }
    var showInvitations by rememberSaveable { mutableStateOf(invitees.isNotBlank()) }
    val badge = remember(badgeKey) { GroupBadgeColor.entries.first { it.key == badgeKey } }
    var cover by remember { mutableStateOf<Photo?>(null) }
    var avatar by remember { mutableStateOf<Photo?>(null) }
    val fieldShape = RoundedCornerShape(16.dp)
    val colors = LocalAppColors.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else GlassAccent,
        focusedLabelColor = GlassAccent,
        cursorColor = GlassAccent,
        focusedContainerColor = Color.White.copy(alpha = if (colors.isDark) 0.07f else 0.62f),
        unfocusedContainerColor = Color.White.copy(alpha = if (colors.isDark) 0.07f else 0.42f),
        unfocusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF8190A8),
        focusedPlaceholderColor = colors.secondaryText,
        unfocusedPlaceholderColor = colors.secondaryText,
        unfocusedLabelColor = GlassMuted,
        focusedTextColor = GlassInk,
        unfocusedTextColor = GlassInk
    )

    val goBack = { if (!creating) { if (currencyStep) currencyStep = false else onBack() } }
    BackHandler { goBack() }
    ScreenHost(target = currencyStep, screenKey = { it }, isBack = { from, to -> from && !to }) { secondStep ->
        if (secondStep) {
            GroupCurrencyStep(
                emoji = emoji, currencyName = currencyName,
                onEmojiChange = { emoji = it }, onNameChange = { currencyName = it },
                creating = creating, error = error, onBack = goBack,
                onCreate = { onCreate(name, description, badgeKey, cover, avatar, emoji, currencyName.trim()) }
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                val scrollState = rememberScrollState()
                FixedBackButtonLayout(
                    label = "Назад к списку групп",
                    onBack = onBack,
                    scrollState = scrollState,
                    modifier = Modifier.fillMaxSize(),
                    bordered = true,
                    enabled = !creating
                ) { backButtonAnchor ->
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scrollState)
                            .heightIn(min = maxHeight).padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().glassCard(28.dp, opacity = 0.68f)) {
                            Column(
                                Modifier.fillMaxWidth().padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(Modifier.padding(start = 44.dp, bottom = 4.dp)) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Новая группа", color = GlassInk, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Шаг 1 из 2", modifier = Modifier.align(Alignment.CenterVertically), color = GlassAccent, fontSize = 12.sp)
                                    }
                                    Text("Заполните данные для учеников", color = GlassMuted, fontSize = 14.sp)
                                }
                                GroupAppearancePreview(
                                    name = name,
                                    badge = badge,
                                    cover = cover,
                                    avatar = avatar,
                                    enabled = !creating,
                                    onPreset = { badgeKey = it.key; cover = null },
                                    onCover = { if (!creating) cover = it },
                                    onAvatar = { if (!creating) avatar = it }
                                )
                                PlatformTextField(
                                    name, { name = it.take(GroupRules.nameMaxLength) }, "Название группы",
                                    modifier = Modifier.fillMaxWidth(), enabled = !creating,
                                    placeholder = "Основы Kotlin", maxLength = GroupRules.nameMaxLength,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                                ) {
                                    OutlinedTextField(
                                        name, { name = it.take(GroupRules.nameMaxLength) }, enabled = !creating, singleLine = true,
                                        label = { Text("Название группы") },
                                        placeholder = { Text("Основы Kotlin", color = GlassMuted) },
                                        shape = fieldShape, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                PlatformTextField(
                                    description, { description = it.take(GroupRules.descriptionMaxLength) }, "О группе (необязательно)",
                                    modifier = Modifier.fillMaxWidth(), enabled = !creating,
                                    singleLine = false, minLines = 2, maxLength = GroupRules.descriptionMaxLength,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                                ) {
                                    OutlinedTextField(
                                        description, { description = it.take(GroupRules.descriptionMaxLength) }, enabled = !creating,
                                        label = { Text("О группе (необязательно)") },
                                        minLines = 2, maxLines = 3,
                                        shape = fieldShape, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (showInvitations) {
                                    PlatformTextField(
                                        invitees, onInviteesChange, "Пригласить учеников (необязательно)",
                                        modifier = Modifier.fillMaxWidth(), enabled = !creating,
                                        placeholder = "@anna, @max", singleLine = false, minLines = 2,
                                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                                        isError = invalidUsername,
                                        supportingText = if (invalidUsername) UsernameRules.validationMessage else null
                                    ) {
                                        OutlinedTextField(
                                            invitees, onInviteesChange, enabled = !creating, isError = invalidUsername,
                                            label = { Text("Пригласить учеников (необязательно)") },
                                            placeholder = { Text("@anna, @max") },
                                            supportingText = if (invalidUsername) {
                                                { Text(UsernameRules.validationMessage) }
                                            } else null,
                                            maxLines = 3, shape = fieldShape, colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    TextButton(onClick = { showInvitations = true }, enabled = !creating) {
                                        Text("Пригласить учеников", color = GlassAccent)
                                    }
                                }
                                if (error != null) Text(error, color = Color(0xFFB3261E), fontSize = 14.sp)
                                Button(
                                    onClick = { currencyStep = true },
                                    enabled = name.isNotBlank() && !invalidUsername && !creating,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                                    shape = fieldShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GlassAccent, contentColor = Color.White,
                                        disabledContainerColor = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFD0D9EE),
                                        disabledContentColor = if (LocalAppColors.current.isDark) Color(0xFF64748B) else GlassMuted
                                    )
                                ) {
                                    Text(
                                        "Далее",
                                        fontSize = 16.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.align(Alignment.TopStart).padding(12.dp).then(backButtonAnchor).size(48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCurrencyStep(
    emoji: String,
    currencyName: String,
    onEmojiChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    creating: Boolean,
    error: String?,
    onBack: () -> Unit,
    onCreate: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        val scrollState = rememberScrollState()
        FixedBackButtonLayout(
            label = "Назад", onBack = onBack, scrollState = scrollState,
            modifier = Modifier.fillMaxSize(), bordered = true, enabled = !creating
        ) { backButtonAnchor ->
            Column(
                Modifier.fillMaxSize().verticalScroll(scrollState)
                    .heightIn(min = maxHeight).padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().glassCard(28.dp, opacity = 0.68f)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(Modifier.padding(start = 44.dp)) {
                            Text("Валюта группы", color = GlassInk, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                            Text("Шаг 2 из 2", color = GlassAccent, fontSize = 12.sp)
                        }
                        GroupCurrencyEditor(emoji, currencyName, onEmojiChange, onNameChange, enabled = !creating)
                        if (error != null) Text(error, color = Color(0xFFB3261E), fontSize = 14.sp)
                        val shape = RoundedCornerShape(16.dp)
                        RoundedButton(
                            onClick = onCreate,
                            enabled = !creating && GroupCurrency.isValid(emoji, currencyName),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            shape = shape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassAccent, contentColor = Color.White,
                                disabledContainerColor = Color(0xFFD0D9EE), disabledContentColor = GlassMuted
                            )
                        ) {
                            Text(if (creating) "Создаём…" else "Создать группу", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.align(Alignment.TopStart).padding(12.dp).then(backButtonAnchor).size(48.dp))
                }
            }
        }
    }
}

@Composable
private fun GroupAppearancePreview(
    name: String,
    badge: GroupBadgeColor,
    cover: Photo?,
    avatar: Photo?,
    enabled: Boolean,
    onPreset: (GroupBadgeColor) -> Unit,
    onCover: (Photo) -> Unit,
    onAvatar: (Photo) -> Unit
) {
    val pickCover = rememberPhotoPicker(1200) { bytes -> bytes?.let { onCover(Photo(it)) } }
    val pickAvatar = rememberPhotoPicker(512) { bytes -> bytes?.let { onAvatar(Photo(it)) } }
    val coverBitmap = remember(cover) { cover?.decode() }
    val avatarBitmap = remember(avatar) { avatar?.decode() }
    val avatarShape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(148.dp)) {
            GroupPhotoTarget(
                modifier = Modifier.fillMaxWidth().height(120.dp)
                    .clip(RoundedCornerShape(20.dp)).background(badge.coverBrush),
                label = "Изменить шапку",
                photo = cover,
                enabled = enabled,
                onClick = pickCover
            ) {
                if (coverBitmap != null) {
                    Image(coverBitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            GroupPhotoTarget(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp).size(68.dp)
                    .clip(avatarShape).background(badge.deep).border(3.dp, Color.White, avatarShape),
                label = "Изменить аватарку",
                photo = avatar,
                enabled = enabled,
                onClick = pickAvatar
            ) {
                if (avatarBitmap != null) {
                    Image(
                        avatarBitmap, null,
                        Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(15.dp)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        name.trim().firstOrNull()?.uppercase() ?: "Г",
                        color = badge.ink, fontSize = 25.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text("Фон шапки", color = GlassMuted, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (option in GroupBadgeColor.entries) {
                val selected = cover == null && option == badge
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.weight(1f).height(44.dp).clip(shape)
                        .background(option.coverBrush)
                        .border(BorderStroke(2.dp, if (selected) GlassAccent else Color.Transparent), shape)
                        .selectable(selected, enabled = enabled, role = Role.RadioButton) { onPreset(option) }
                        .semantics { contentDescription = option.label }
                )
            }
        }
    }
}

@Composable
private fun GroupPhotoTarget(
    modifier: Modifier,
    label: String,
    photo: Photo?,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    // A file picker can return without moving the pointer or changing Compose focus.
    var ignoreHover by remember(photo) { mutableStateOf(photo != null && hovered) }
    var ignoreFocus by remember(photo) { mutableStateOf(photo != null && focused) }
    LaunchedEffect(photo, hovered, focused) {
        if (!hovered) ignoreHover = false
        if (!focused) ignoreFocus = false
    }
    val showOverlay = enabled && (pressed || (hovered && !ignoreHover) || (focused && !ignoreFocus))
    val overlayAlpha = animateFloatAsState(if (showOverlay) 1f else 0f)
    val overlayVisible by remember(overlayAlpha) {
        derivedStateOf(structuralEqualityPolicy()) { overlayAlpha.value > 0f }
    }

    Box(
        modifier
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        content()
        if (overlayVisible) {
            Box(
                Modifier.matchParentSize().graphicsLayer { alpha = overlayAlpha.value }.background(Color(0x88262626)),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
