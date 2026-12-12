package com.example.cdgroup.feature.profile

import com.example.cdgroup.feature.common.isValidUsername
import com.example.cdgroup.feature.common.normalizeUsername
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_close
import com.example.cdgroup.resources.ic_envelope
import com.example.cdgroup.resources.ic_keyboard_arrow_right
import com.example.cdgroup.resources.ic_search
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.FixedBackButtonLayout
import com.example.cdgroup.ui.components.GlassIconButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.RoleBadge
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.PlatformTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

@Composable
fun PublicProfileScreen(
    userId: String?,
    groupId: String?,
    onFindProfile: suspend (userId: String?, username: String?) -> PublicProfile?,
    onLoadStudentStats: suspend (groupId: String, userId: String) -> StudentProfileStats?,
    onBack: () -> Unit,
    onInvite: (suspend (String) -> String?)? = null
) {
    var input by remember { mutableStateOf("") }
    var submittedUsername by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<PublicProfile?>(null) }
    var showResultProfile by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf<StudentProfileStats?>(null) }
    var loading by remember { mutableStateOf(userId != null) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(userId, submittedUsername, attempt) {
        if (userId == null && submittedUsername == null) return@LaunchedEffect
        loading = true
        result = null
        message = null
        try {
            result = onFindProfile(userId, submittedUsername)
            if (result == null) message = if (userId == null) "Пользователь не найден" else "Профиль не найден"
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            message = "Не удалось загрузить профиль"
        } finally {
            loading = false
        }
    }
    LaunchedEffect(groupId, userId, result) {
        stats = null
        if (groupId != null && userId != null && result?.isTeacher == false) {
            try {
                stats = onLoadStudentStats(groupId, userId)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                message = "Не удалось загрузить показатели ученика"
            }
        }
    }

    if (userId != null || showResultProfile) {
        val goBack = { if (userId == null) showResultProfile = false else onBack() }
        BackHandler(onBack = goBack)
        PublicProfilePage(result, stats, loading, message, goBack, onRetry = { attempt++ })
        return
    }

    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { visibility.targetState = false }
    LaunchedEffect(visibility.isIdle, visibility.currentState, visibility.targetState) {
        if (visibility.isIdle && !visibility.currentState && !visibility.targetState) onBack()
    }
    BackHandler(onBack = close)
    AnimatedVisibility(
        visibleState = visibility, modifier = Modifier.fillMaxSize(),
        enter = EnterTransition.None, exit = ExitTransition.None
    ) {
        val sheetOffset = transition.animateFloat(
            transitionSpec = { tween(if (targetState == EnterExitState.Visible) 300 else 220) },
            label = "Search sheet offset"
        ) { if (it == EnterExitState.Visible) 0f else 1f }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier.matchParentSize()
                    .animateEnterExit(enter = fadeIn(tween(240)), exit = fadeOut(tween(180)))
                    .background(Color(0x40172640)).clearAndSetSemantics { }
                    .clickable(interactionSource = null, indication = null, onClick = close)
            )
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Surface(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().fillMaxHeight(0.82f)
                    .graphicsLayer { translationY = sheetOffset.value * size.height }
                    .border(1.dp, Color.White, shape)
                    .semantics { paneTitle = "Найти человека" },
                shape = shape,
                color = Color(0xFFF8FAFC),
                contentColor = GlassInk
            ) {
                val focusManager = LocalFocusManager.current
                val username = remember(input) { normalizeUsername(input) }
                val validUsername = remember(username) { isValidUsername(username) }
                val canSearch = !loading && validUsername
                val submit = {
                    if (canSearch) {
                        focusManager.clearFocus()
                        submittedUsername = username
                        attempt++
                    }
                }
                PeopleSearchContent(
                    input = input,
                    onInput = {
                        input = it
                        submittedUsername = null
                        result = null
                        message = null
                        loading = false
                    },
                    canSearch = canSearch,
                    onSearch = submit,
                    onClose = {
                        focusManager.clearFocus()
                        close()
                    },
                    loading = loading,
                    result = result,
                    message = message,
                    onResult = { showResultProfile = true },
                    onInvite = onInvite
                )
            }
        }
    }
}

@Composable
private fun PublicProfilePage(
    result: PublicProfile?,
    stats: StudentProfileStats?,
    loading: Boolean,
    message: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    val avatar = result?.profile?.avatar
    var showPhoto by remember(avatar) { mutableStateOf(false) }
    val backdrop = remember {
        Brush.linearGradient(listOf(Color(0xFFE5F0FF), Color(0xFFF3EDFC), Color(0xFFEAF6F3)))
    }
    Surface(Modifier.fillMaxSize().semantics { paneTitle = "Профиль" }, color = Color(0xFFF8FAFC)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(backdrop).safeDrawingPadding()) {
            val scrollState = rememberScrollState()
            FixedBackButtonLayout(
                label = "Назад",
                onBack = onBack,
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
                        Modifier.widthIn(max = 520.dp).fillMaxWidth()
                            .glassCard(28.dp, opacity = 0.72f, borderColor = Color.White).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(backButtonAnchor.size(48.dp))
                            Text("Профиль", color = GlassInk, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                        if (loading) CircularProgressIndicator(color = GlassAccent)
                        if (message != null) {
                            Text(message, color = GlassMuted, textAlign = TextAlign.Center)
                            if (result == null) TextButton(onClick = onRetry) { Text("Повторить", color = GlassAccent) }
                        }
                        result?.let { publicProfile ->
                            val profile = publicProfile.profile
                            val photo = remember(avatar) { avatar?.decode() }
                            val avatarBrush = remember {
                                Brush.linearGradient(listOf(Color(0xFFE3F1FF), Color(0xFFD9CDF9)))
                            }
                            Box(
                                Modifier.size(96.dp).clip(CircleShape).background(avatarBrush)
                                    .border(3.dp, Color.White, CircleShape).padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (photo != null) {
                                    Image(
                                        photo,
                                        contentDescription = "Фото профиля",
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable(onClickLabel = "Открыть фото профиля", role = Role.Button) {
                                                showPhoto = true
                                            },
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(profile.fullName.trim().firstOrNull()?.uppercase() ?: "П", color = GlassInk,
                                        fontSize = 34.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(profile.fullName, color = GlassInk, fontSize = 27.sp, lineHeight = 32.sp,
                                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                if (profile.username.isNotBlank()) {
                                    Text("@${profile.username}", color = GlassMuted, textAlign = TextAlign.Center)
                                }
                                RoleBadge(publicProfile.isTeacher)
                            }
                            Column(
                                Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.58f).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text("О себе", color = GlassInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(profile.bio.ifBlank { "Пользователь пока ничего не рассказал о себе" },
                                    color = GlassMuted, fontSize = 15.sp, lineHeight = 22.sp)
                            }
                            stats?.let { StudentStatsCards(it) }
                        }
                    }
                }
            }
        }
    }
    if (showPhoto && avatar != null) {
        FullscreenPhotoViewer(avatar, onDismiss = { showPhoto = false })
    }
}

@Composable
private fun PeopleSearchContent(
    input: String,
    onInput: (String) -> Unit,
    canSearch: Boolean,
    onSearch: () -> Unit,
    onClose: () -> Unit,
    loading: Boolean,
    result: PublicProfile?,
    message: String?,
    onResult: () -> Unit,
    onInvite: (suspend (String) -> String?)?
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                .size(40.dp, 4.dp).background(GlassMuted.copy(alpha = 0.35f), CircleShape)
        )
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Найти человека", Modifier.weight(1f), color = GlassInk,
                fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
            GlassIconButton(Res.drawable.ic_close, "Закрыть поиск", onClose)
        }
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformTextField(
                value = input, onValueChange = onInput, label = "Поиск по юзернейму",
                modifier = Modifier.weight(1f), placeholder = "Введите @юзернейм…",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                showLabel = false, onSubmit = onSearch
            ) {
                OutlinedTextField(
                    value = input, onValueChange = onInput, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Введите @юзернейм…", fontSize = 14.sp) },
                    leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null, Modifier.size(20.dp), tint = GlassMuted) },
                    trailingIcon = if (input.isNotEmpty()) {
                        {
                            IconButton(onClick = { onInput("") }) {
                                Icon(painterResource(Res.drawable.ic_close), "Очистить поиск", Modifier.size(18.dp), tint = GlassMuted)
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White.copy(alpha = 0.84f),
                        focusedTextColor = GlassInk, unfocusedTextColor = GlassInk, unfocusedPlaceholderColor = GlassMuted,
                        focusedPlaceholderColor = GlassMuted, focusedBorderColor = GlassAccent,
                        unfocusedBorderColor = GlassMuted.copy(alpha = 0.28f), cursorColor = GlassAccent
                    )
                )
            }
            Button(
                onClick = onSearch, enabled = canSearch,
                modifier = Modifier.heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GlassAccent,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF52669E),
                    disabledContentColor = Color.White
                )
            ) { Text("Найти", fontWeight = FontWeight.SemiBold) }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                loading -> CircularProgressIndicator(color = GlassAccent)
                result != null -> key(result.profile.username) {
                    InvitableSearchResult(result, onResult, onInvite?.takeUnless { result.isTeacher })
                }
                else -> {
                    Icon(painterResource(Res.drawable.ic_search), null, Modifier.size(36.dp),
                        tint = GlassMuted.copy(alpha = 0.42f))
                    Text(
                        message ?: "Начните вводить @юзернейм, чтобы найти ученика или учителя",
                        Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp),
                        color = GlassMuted, textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun InvitableSearchResult(
    result: PublicProfile,
    onClick: () -> Unit,
    onInvite: (suspend (String) -> String?)?
) {
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    ProfileSearchResult(
        result = result,
        onClick = onClick,
        sending = sending,
        sent = sent,
        error = error,
        onInvite = onInvite?.let { invite ->
            {
                sending = true
                error = null
                scope.launch {
                    try {
                        error = invite(result.profile.username)
                        sent = error == null
                    } finally {
                        sending = false
                    }
                }
            }
        }
    )
}

@Composable
private fun ProfileSearchResult(
    result: PublicProfile,
    onClick: () -> Unit,
    sending: Boolean,
    sent: Boolean,
    error: String?,
    onInvite: (() -> Unit)?
) {
    val profile = result.profile
    val bitmap = remember(profile.avatar) {
        profile.avatar?.decode()
    }
    Box(Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.72f).clickable(onClick = onClick)) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFE9EEFF)), contentAlignment = Alignment.Center) {
                if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(profile.fullName.take(1).uppercase(), color = GlassAccent, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(profile.fullName, color = GlassInk, fontWeight = FontWeight.SemiBold)
                Text("@${profile.username}", color = GlassMuted, fontSize = 13.sp)
                Box(Modifier.padding(top = 4.dp)) {
                    RoleBadge(result.isTeacher)
                }
                if (sent) Text("Приглашение отправлено", color = Color(0xFF08772D), fontSize = 12.sp)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            }
            if (onInvite != null) {
                IconButton(
                    onClick = onInvite,
                    enabled = !sending && !sent
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(painterResource(Res.drawable.ic_envelope), contentDescription = "Отправить приглашение",
                        tint = if (sent) GlassMuted else GlassAccent)
                }
            } else {
                Icon(painterResource(Res.drawable.ic_keyboard_arrow_right), null, Modifier.size(24.dp), tint = GlassAccent)
            }
        }
    }
}

@Composable
private fun StudentStatsCards(stats: StudentProfileStats) {
    val numberHeight = with(LocalDensity.current) { 40.sp.toDp() }
    val cards = remember(stats) {
        listOf(stats.buns to "Плюшки", stats.currentStreak to "Текущий\nстрик", stats.bestStreak to "Лучший\nстрик")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { (value, label) ->
            Column(
                Modifier.weight(1f).heightIn(min = 112.dp).glassCard(20.dp, opacity = 0.58f)
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val digits = value.toString()
                Box(Modifier.fillMaxWidth().height(numberHeight), contentAlignment = Alignment.Center) {
                    Text(
                        digits, color = GlassAccent, fontSize = minOf(32, 140 / digits.length).sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 1
                    )
                }
                HorizontalDivider(color = GlassMuted.copy(alpha = 0.12f))
                Box(
                    Modifier.fillMaxWidth().weight(1f).heightIn(min = with(LocalDensity.current) { 30.sp.toDp() }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = GlassMuted, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
