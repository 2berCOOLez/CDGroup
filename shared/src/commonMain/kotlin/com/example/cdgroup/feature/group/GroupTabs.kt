package com.example.cdgroup.feature.group

import com.example.cdgroup.ui.haptics.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.navigation.navigationAnimationsEnabled
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_bank
import com.example.cdgroup.resources.ic_group
import com.example.cdgroup.resources.ic_streak
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.painterResource

private val Muted = Color(0xFF63665F)
private const val BunReasonLimit = 240
private val RankingScoreStyle: TextStyle @Composable get() = TextStyle(
    color = GlassInk,
    fontSize = 21.sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum",
    textAlign = TextAlign.Center
)
private val tabs = listOf(
    Res.drawable.ic_group to "Группа",
    Res.drawable.ic_bank to "Банк",
    Res.drawable.ic_streak to "Стрики"
)

@Composable
internal fun GroupDetailLayout(
    groupId: String,
    state: GroupDetailState,
    canAdjustBuns: Boolean,
    onClearBunError: () -> Unit,
    onAdjustBuns: (String, Int, String?, () -> Unit) -> Unit,
    onLoadBunHistory: suspend (String, BunHistoryEntry?) -> List<BunHistoryEntry>,
    onRetry: () -> Unit,
    onLoadBuns: () -> Unit,
    onLoadStreaks: () -> Unit,
    onParticipantClick: (String) -> Unit,
    streaks: @Composable (Dp, Boolean, (() -> Unit)?) -> Unit,
    overview: @Composable (Dp, Boolean) -> Unit
) {
    val haptics = LocalAppHaptics.current
    key(groupId) {
        val groupReady = state.isReadyFor(groupId)
        var editingStudent by remember { mutableStateOf<GroupMember?>(null) }
        val bank: @Composable (Dp, Boolean, (() -> Unit)?) -> Unit = { bottomClearance, compact, onBack ->
            BunsBank(
                state, state.groupId != groupId, onRetry, onParticipantClick, bottomClearance, compact,
                onBack = onBack,
                onRetryBalances = onLoadBuns,
                onBalanceClick = if (canAdjustBuns) ({ student ->
                    onClearBunError()
                    editingStudent = student
                }) else null
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= 900.dp) {
                LaunchedEffect(groupReady) {
                    if (groupReady) {
                        onLoadBuns()
                        onLoadStreaks()
                    }
                }
                Box(
                    Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Row(
                        Modifier.widthIn(max = 1160.dp).fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(Modifier.weight(1.8f)) { overview(0.dp, true) }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                            val bankMaxHeight = maxHeight * 0.4f
                            val card = Modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.65f)
                            // Each lazy list gets a finite viewport even when both cards have many rows.
                            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                Box(Modifier.heightIn(max = bankMaxHeight).then(card)) {
                                    bank(0.dp, true, null)
                                }
                                Box(Modifier.weight(1f, fill = false).then(card)) {
                                    streaks(0.dp, true, null)
                                }
                            }
                        }
                    }
                }
            } else {
                GroupTabs(state.editing, groupReady, onPageVisible = { page ->
                    when (page) {
                        1 -> onLoadBuns()
                        2 -> onLoadStreaks()
                    }
                }) { page, bottomClearance, onBack ->
                    when (page) {
                        0 -> overview(bottomClearance, false)
                        1 -> bank(bottomClearance, false, onBack)
                        2 -> streaks(bottomClearance, false, onBack)
                    }
                }
            }
        }
        editingStudent?.takeIf { canAdjustBuns }?.let { student ->
            BunAdjustmentDialog(
                student = student,
                balance = state.bunBalances?.get(student.userId) ?: 0,
                emoji = state.emoji,
                currencyName = state.currencyName,
                saving = state.updatingBuns || state.loadingBuns,
                error = state.bunUpdateError,
                pending = state.pendingBunAdjustments[student.userId],
                onLoadHistory = { onLoadBunHistory(student.userId, it) },
                onDismiss = { editingStudent = null },
                onAdjust = { delta, reason, onSaved ->
                    onAdjustBuns(student.userId, delta, reason) {
                        haptics.play(if (delta > 0) HapticCue.Reward else HapticCue.Success)
                        onSaved()
                    }
                }
            )
        }
    }
}

@Composable
private fun GroupTabs(
    editing: Boolean,
    groupReady: Boolean,
    onPageVisible: (Int) -> Unit,
    content: @Composable (Int, Dp, () -> Unit) -> Unit
) {
    var selectedPage by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(selectedPage, groupReady) {
        if (groupReady) onPageVisible(selectedPage)
    }
    val tabStates = rememberSaveableStateHolder()
    var navigationHeight by remember { mutableIntStateOf(0) }
    val bottomClearance = with(LocalDensity.current) { navigationHeight.toDp() }
    BackHandler(enabled = selectedPage != 0) { selectedPage = 0 }
    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
        val swipeModifier = if (editing) Modifier else Modifier.pointerInput(Unit) {
            val threshold = 48.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Mouse clicks must not become tab swipes when the pointer drifts.
                if (down.type != PointerType.Touch) return@awaitEachGesture
                var distance = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    distance = overSlop
                    change.consume()
                } ?: return@awaitEachGesture
                val completed = horizontalDrag(drag.id) { change ->
                    distance += change.positionChange().x
                    change.consume()
                }
                if (completed) {
                    if (distance <= -threshold) selectedPage = (selectedPage + 1).coerceAtMost(tabs.lastIndex)
                    if (distance >= threshold) selectedPage = (selectedPage - 1).coerceAtLeast(0)
                }
            }
        }
        if (navigationAnimationsEnabled) AnimatedContent(
            targetState = selectedPage,
            modifier = Modifier.matchParentSize().then(swipeModifier),
            transitionSpec = { (fadeIn(tween(180)) togetherWith fadeOut(tween(150))).using(null) },
            label = "Group tab"
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                    tabStates.SaveableStateProvider(page) { content(page, bottomClearance) { selectedPage = 0 } }
                }
            }
        }
        else Box(Modifier.matchParentSize().then(swipeModifier), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                tabStates.SaveableStateProvider(selectedPage) {
                    content(selectedPage, bottomClearance) { selectedPage = 0 }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).onSizeChanged { navigationHeight = it.height }
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .widthIn(max = 440.dp).fillMaxWidth().glassCard(32.dp, opacity = 0.82f)
                .padding(4.dp).selectableGroup()
        ) {
            tabs.forEachIndexed { index, (icon, label) ->
                val selected = index == selectedPage
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                        .background(if (selected) GlassAccent.copy(alpha = 0.12f) else Color.Transparent)
                        .selectable(selected, enabled = !editing, role = Role.Tab) {
                            selectedPage = index
                        }.padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val tint = if (selected) GlassAccent else GlassMuted
                    Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tint)
                    Spacer(Modifier.height(3.dp))
                    Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BunsBank(
    state: GroupDetailState,
    loadingGroup: Boolean,
    onRetry: () -> Unit,
    onParticipantClick: (String) -> Unit,
    bottomClearance: Dp,
    compact: Boolean,
    onBack: (() -> Unit)?,
    onRetryBalances: () -> Unit,
    onBalanceClick: ((GroupMember) -> Unit)?
) {
    val students = remember(state.members, state.bunPlaces) {
        state.members.filter { !it.isTeacher && it.userId in state.bunPlaces }
            .sortedBy { state.bunPlaces.getValue(it.userId) }
    }
    val scoreWidth = rememberRankingScoreWidth(state.bunBalances?.values.orEmpty())
    val modifier = if (compact) Modifier.fillMaxWidth().padding(16.dp) else Modifier.fillMaxSize().statusBarsPadding()
    Column(modifier, horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally) {
        GroupRankingHeader(
            title = "Банк",
            compact = compact,
            onBack = onBack,
            modifier = Modifier.padding(
                top = if (compact) 0.dp else 32.dp,
                bottom = groupRankingHeaderGap(compact)
            )
        )
        when {
            loadingGroup || state.loading -> CircularProgressIndicator(color = GlassInk)
            state.error != null && state.name.isEmpty() -> {
                TextButton(onClick = onRetry) { Text("Повторить загрузку группы", color = GlassInk) }
            }
            state.loadingBuns -> CircularProgressIndicator(color = GlassAccent)
            state.bunLoadFailed -> Column {
                Text("Не удалось загрузить балансы", color = GlassMuted)
                TextButton(onClick = onRetryBalances, enabled = !state.updatingBuns) {
                    Text("Повторить загрузку", color = GlassAccent)
                }
            }
            state.bunBalances == null -> CircularProgressIndicator(color = GlassInk)
            students.isEmpty() -> Text("В группе пока нет учеников", color = GlassMuted)
            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = !compact),
                contentPadding = if (compact) PaddingValues(0.dp) else
                    PaddingValues(start = 24.dp, end = 24.dp, bottom = 8.dp + bottomClearance),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)
            ) {
                itemsIndexed(students, key = { _, student -> student.userId }, contentType = { _, _ -> "balance" }) { _, student ->
                    val balance = state.bunBalances[student.userId]
                    GroupRankingCard(
                        name = student.fullName,
                        place = state.bunPlaces.getValue(student.userId),
                        score = balance?.toString() ?: "—",
                        scoreSymbol = state.emoji,
                        scoreWidth = scoreWidth,
                        onClick = if (onBalanceClick != null) {
                            if (balance != null && !state.loadingBuns && !state.updatingBuns) {
                                { onBalanceClick(student) }
                            } else null
                        } else {
                            { onParticipantClick(student.userId) }
                        }
                    )
                }
            }
        }
    }
}

internal fun groupRankingHeaderGap(compact: Boolean): Dp = if (compact) 10.dp else 32.dp

@Composable
internal fun GroupRankingHeader(
    title: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    fixedBackButton: Boolean = false
) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 40.dp),
        contentAlignment = if (compact) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            title,
            modifier = if (onBack != null) Modifier.padding(horizontal = 74.dp) else Modifier,
            color = GlassInk,
            fontSize = if (compact) 22.sp else 32.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (onBack != null) {
            if (fixedBackButton) {
                Spacer(Modifier.size(48.dp))
            } else {
                GlassBackButton(
                    "К группе", onBack,
                    Modifier.align(Alignment.CenterStart).padding(start = 18.dp)
                )
            }
        }
    }
}

@Composable
internal fun GroupRankingCard(
    name: String?,
    place: Int,
    score: String?,
    scoreSymbol: String,
    scoreWidth: Dp = 34.dp,
    onClick: (() -> Unit)? = null,
    highlightColor: Color = Color.Transparent,
    details: @Composable ColumnScope.() -> Unit = {}
) {
    Column(
        Modifier.fillMaxWidth().glassCard(22.dp, opacity = 0.65f)
            .background(highlightColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    name?.takeIf { it.isNotBlank() } ?: "Ученик",
                    color = GlassInk, fontWeight = FontWeight.SemiBold, fontSize = 18.sp
                )
                PodiumMedal(place)
            }
            if (score != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        Text(scoreSymbol, fontSize = 21.sp, maxLines = 1)
                    }
                    Box(Modifier.width(scoreWidth), contentAlignment = Alignment.Center) {
                        Text(
                            score,
                            modifier = Modifier.fillMaxWidth(),
                            style = RankingScoreStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        details()
    }
}

@Composable
internal fun rememberRankingScoreWidth(scores: Collection<Int>): Dp {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scoreStyle = RankingScoreStyle
    return remember(scores, textMeasurer, density, scoreStyle) {
        val maxWidth = scores.maxOfOrNull {
            textMeasurer.measure(it.toString(), style = scoreStyle, maxLines = 1).size.width
        } ?: 0
        with(density) { maxWidth.toDp() }.coerceAtLeast(34.dp)
    }
}

@Composable
private fun PodiumMedal(place: Int) {
    val medal = when (place) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> return
    }
    Text("$medal  $place место", color = Muted, fontSize = 12.sp)
}

@Composable
private fun BunAdjustmentDialog(
    student: GroupMember,
    balance: Int,
    emoji: String,
    currencyName: String,
    saving: Boolean,
    error: String?,
    pending: PendingBunAdjustment?,
    onLoadHistory: suspend (BunHistoryEntry?) -> List<BunHistoryEntry>,
    onDismiss: () -> Unit,
    onAdjust: (Int, String?, () -> Unit) -> Unit
) {
    var reason by rememberSaveable(student.userId) { mutableStateOf("") }
    var showHistory by rememberSaveable(student.userId) { mutableStateOf(false) }
    var savedValueRevision by rememberSaveable(student.userId) { mutableIntStateOf(0) }
    val adjustmentState = rememberSaveableStateHolder()
    if (showHistory) {
        BunHistoryDialog(student, emoji, onLoadHistory, onDismiss = { showHistory = false })
        return
    }
    val pendingDelta = pending?.delta
    adjustmentState.SaveableStateProvider(student.userId) {
        GroupNumberDialog(
            student = student,
            heading = "ИЗМЕНИТЬ БАЛАНС",
            label = "Баланс · $currencyName",
            symbol = emoji,
            currentValue = balance,
            saving = saving,
            onDismiss = onDismiss,
            onSave = { value ->
                val adjustmentReason = if (pending != null) pending.reason else reason
                onAdjust(pendingDelta ?: (value - balance), adjustmentReason) {
                    reason = ""
                    savedValueRevision++
                }
            },
            retryOnly = pendingDelta != null,
            savedValueRevision = savedValueRevision,
            error = if (pendingDelta != null) {
                "Предыдущее изменение ${if (pendingDelta > 0) "+" else ""}$pendingDelta не подтверждено. Нажмите «Повторить», чтобы проверить результат."
            } else error
        ) {
            BunReasonField(
                value = if (pending != null) pending.reason.orEmpty() else reason,
                onValueChange = { if (it.length <= BunReasonLimit) reason = it },
                enabled = !saving && pending == null
            )
            val colors = LocalAppColors.current
            RoundedButton(
                onClick = { showHistory = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !saving,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.subtleFill,
                    contentColor = colors.primaryText,
                    disabledContainerColor = colors.subtleFill,
                    disabledContentColor = colors.secondaryText
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("История операций", Modifier.weight(1f).padding(horizontal = 10.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun BunReasonField(value: String, onValueChange: (String) -> Unit, enabled: Boolean) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = if (enabled) colors.primaryText else colors.secondaryText
        ),
        cursorBrush = SolidColor(colors.accentBlue),
        maxLines = 3,
        decorationBox = { input ->
            Column(
                Modifier.fillMaxWidth().background(colors.subtleFill, shape)
                    .border(1.dp, colors.cardBorder, shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Причина (необязательно)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled && focused) colors.accentBlue else colors.secondaryText
                )
                Box(Modifier.fillMaxWidth()) { input() }
                if (enabled && focused && value.isNotEmpty()) {
                    Text(
                        "${value.length}/$BunReasonLimit",
                        modifier = Modifier.align(Alignment.End),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
    )
}
