package com.example.cdgroup.feature.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.FixedBackButtonLayout
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.RoleBadge
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.CancellationException

@Composable
fun PublicProfileScreen(
    userId: String,
    groupId: String?,
    onFindProfile: suspend (userId: String) -> PublicProfile?,
    onLoadStudentStats: suspend (groupId: String, userId: String) -> StudentProfileStats?,
    onBack: () -> Unit
) {
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember(userId) { mutableStateOf<PublicProfile?>(null) }
    var stats by remember(userId, groupId) { mutableStateOf<StudentProfileStats?>(null) }
    var loading by remember(userId) { mutableStateOf(true) }
    var message by remember(userId) { mutableStateOf<String?>(null) }
    LaunchedEffect(userId, groupId, attempt) {
        loading = true
        result = null
        stats = null
        message = null
        try {
            result = onFindProfile(userId)
            if (result == null) message = "Профиль не найден"
            if (groupId != null && result?.isTeacher == false) {
                stats = onLoadStudentStats(groupId, userId)
            }
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            message = "Не удалось загрузить профиль"
        } finally {
            loading = false
        }
    }
    BackHandler(onBack = onBack)
    PublicProfilePage(result, stats, loading, message, onBack, onRetry = { attempt++ })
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
    val colors = LocalAppColors.current
    val avatarBorderWidth = if (colors.isDark) 1.dp else 3.dp
    val avatar = result?.profile?.avatar
    var showPhoto by remember(avatar) { mutableStateOf(false) }
    val backdrop = remember {
        Brush.linearGradient(listOf(Color(0xFFE5F0FF), Color(0xFFF3EDFC), Color(0xFFEAF6F3)))
    }
    val backdropModifier = if (colors.isDark) Modifier else Modifier.background(backdrop)
    Surface(Modifier.fillMaxSize().semantics { paneTitle = "Профиль" }, color = colors.backgroundBase) {
        BoxWithConstraints(Modifier.fillMaxSize().then(backdropModifier).safeDrawingPadding()) {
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
                            .glassCard(28.dp, opacity = 0.72f).padding(24.dp),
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
                            val avatarBackground = if (colors.isDark && photo == null) {
                                Modifier.background(colors.accentBlue.copy(alpha = 0.22f))
                            } else {
                                Modifier.background(avatarBrush)
                            }
                            Box(
                                Modifier.size(96.dp).clip(CircleShape).then(avatarBackground)
                                    .border(avatarBorderWidth, colors.cardBorder, CircleShape)
                                    .padding(avatarBorderWidth),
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
                                    Text(profile.fullName.trim().firstOrNull()?.uppercase() ?: "П", color = colors.primaryText,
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
private fun StudentStatsCards(stats: StudentProfileStats) {
    val colors = LocalAppColors.current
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
                if (!colors.isDark) HorizontalDivider(color = colors.secondaryText.copy(alpha = 0.12f))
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
