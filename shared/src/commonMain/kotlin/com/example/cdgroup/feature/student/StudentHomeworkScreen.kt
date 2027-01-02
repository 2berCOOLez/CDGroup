package com.example.cdgroup.feature.student

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.group.GroupBadgeColor
import com.example.cdgroup.feature.group.HomeworkArchiveRetentionNotice
import com.example.cdgroup.feature.group.HomeworkAssignmentKey
import com.example.cdgroup.feature.group.HomeworkStatusBadge
import com.example.cdgroup.feature.group.HomeworkWorkError
import com.example.cdgroup.feature.group.formatHomeworkDeadline
import com.example.cdgroup.feature.group.resolveGroupBadgeColor
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_archive
import com.example.cdgroup.resources.ic_open_external
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.GlassRefreshButton
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource

private val discordIndigo = Color(0xFF5865F2)
private val archiveBadgeBlue = Color(0xFFE1ECFF)
private val archiveDateFormat = LocalDate.Format {
    day()
    char('.')
    monthNumber()
    char('.')
    year()
}
private const val homeworkUrl = """https?://(?:[^\s()<>"\\]|\([^\s()<>"\\]*\))+"""
private val homeworkLinkPattern = Regex(
    """\[([^\]\r\n]+)\]\(($homeworkUrl)\)|<($homeworkUrl)>|\b($homeworkUrl)""",
    RegexOption.IGNORE_CASE
)

@Composable
internal fun StudentHomeworkScreen(
    state: StudentGroupsState,
    onBack: () -> Unit,
    onRefresh: (() -> Unit) -> Unit,
    onOpenArchive: (StudentHomeworkGroup) -> Unit,
    onOpenSubmission: (StudentHomeworkSubmissionTarget) -> Unit
) {
    BackHandler(onBack = onBack)
    val canUpdate = state.canChangeHomework
    val groupsById = remember(state.groups) { state.groups.associateBy { it.id } }
    val status = when {
        state.homeworkLoading -> null
        state.homeworkError -> "Не удалось загрузить задания"
        state.homework.isEmpty() -> "Пока нет заданий"
        else -> null
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.homeworkPage()) {
            HomeworkHeader("Домашние задания", "На главную", onBack) {
                GlassRefreshButton(
                    label = "Обновить задания",
                    loading = state.homeworkLoading,
                    onRefresh = onRefresh,
                    enabled = state.savingHomework == null
                )
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (status != null) {
                    item(key = "status") { Text(status, color = GlassMuted) }
                }
                items(state.homework, key = { it.id }) { group ->
                    val savedGroup = groupsById[group.id]
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeworkGroupHeader(
                            group,
                            avatar = savedGroup?.avatar,
                            badge = resolveGroupBadgeColor(savedGroup?.badgeColor, group.id),
                            onOpenArchive = { onOpenArchive(group) },
                            archiveEnabled = state.savingHomework == null
                        )
                        CurrentStudentHomeworkCard(group, canUpdate && !state.homeworkError, onOpenSubmission)
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudentHomeworkArchiveScreen(
    archive: StudentHomeworkArchive?,
    state: StudentGroupsState,
    viewModel: StudentGroupsViewModel,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenSubmission: (StudentHomeworkSubmissionTarget) -> Unit
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.homeworkPage()) {
            HomeworkHeader("Архив", "К домашним заданиям", onBack, subtitle = archive?.groupName)
            Text(
                HomeworkArchiveRetentionNotice, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                color = GlassMuted, fontSize = 13.sp
            )
            if (archive != null && archive.assignments.isEmpty() && !archive.loading && !archive.error) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HomeworkArchiveEmptyState()
                }
                return@Column
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (archive != null) items(archive.assignments, key = { it.assignment.messageId }) { item ->
                    val enabled = state.canChangeHomework
                    val key = HomeworkAssignmentKey(archive.groupId, item.assignment.messageId)
                    ArchivedStudentHomeworkCard(
                        item.assignment,
                        postedAt = item.postedAt,
                        headerAction = if (item.assignment.acceptsSubmissions) {
                            { HomeworkStatusBadge(item.attempt?.status) }
                        } else null,
                        feedback = item.attempt?.let { attempt -> { StudentHomeworkSubmissionFeedback(attempt) } }
                    ) {
                        if (item.assignment.acceptsSubmissions) {
                            StudentHomeworkSubmissionAction(
                                item.attempt, enabled,
                                onOpen = {
                                    onOpenSubmission(StudentHomeworkSubmissionTarget(archive.groupId, item.assignment, item.postedAt, item.attempt))
                                }
                            )
                        } else {
                            HomeworkCompletionToggle(item.completed == true, enabled) {
                                viewModel.setArchivedHomeworkDone(archive.groupId, item, it)
                            }
                        }
                    }
                    if (!item.assignment.acceptsSubmissions && state.homeworkStatusErrorKey == key) {
                        state.homeworkStatusError?.let { HomeworkWorkError(it) }
                    }
                }
                item(key = "archive-status") {
                    when {
                        archive == null -> Text("Архив недоступен", color = GlassMuted)
                        archive.loading -> Text("Загружаем задания…", color = GlassMuted)
                        archive.error -> TextButton(onClick = onRetry, enabled = state.savingHomework == null) {
                            Text("Не удалось загрузить архив. Повторить", color = GlassAccent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeworkArchiveEmptyState() {
    Column(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .glassCard(28.dp, opacity = 0.75f).padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(56.dp).background(archiveBadgeBlue, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(Res.drawable.ic_archive), null, Modifier.size(26.dp), tint = GlassAccent)
        }
        Text(
            "Архив пока пуст",
            color = GlassInk,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            "Когда в группе появится новое домашнее задание, предыдущее автоматически сохранится здесь",
            color = GlassMuted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun Modifier.homeworkPage() = widthIn(max = 720.dp).fillMaxSize()
    .statusBarsPadding().navigationBarsPadding()

@Composable
private fun HomeworkHeader(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    action: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassBackButton(backLabel, onBack)
        Column(Modifier.weight(1f)) {
            Text(title, color = GlassInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, color = GlassMuted, fontSize = 14.sp)
        }
        action()
    }
}

@Composable
private fun HomeworkGroupHeader(
    group: StudentHomeworkGroup,
    avatar: Photo?,
    badge: GroupBadgeColor,
    onOpenArchive: () -> Unit,
    archiveEnabled: Boolean
) {
    val bitmap = remember(avatar) { avatar?.decode() }
    Row(
        Modifier.fillMaxWidth().glassCard(18.dp, opacity = 0.60f).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(badge.deep),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap == null) {
                Text(group.name.firstOrNull()?.uppercase() ?: "Г", color = badge.ink, fontWeight = FontWeight.Bold)
            } else {
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Text(
            group.name, Modifier.weight(1f), color = GlassInk, fontSize = 15.sp,
            lineHeight = 19.sp, fontWeight = FontWeight.SemiBold
        )
        TextButton(
            onClick = onOpenArchive,
            enabled = archiveEnabled,
            modifier = Modifier.glassCard(20.dp, opacity = 0.72f),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("Архив · ${group.archiveCount}", color = GlassAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CurrentStudentHomeworkCard(
    group: StudentHomeworkGroup,
    enabled: Boolean,
    onOpenSubmission: (StudentHomeworkSubmissionTarget) -> Unit
) {
    val assignment = group.current
    val accent = GlassAccent
    val colors = LocalAppColors.current
    val timeZone = TimeZone.currentSystemDefault()
    val uriHandler = LocalUriHandler.current
    val display = remember(assignment, group.postedAt, timeZone, accent) {
        prepareHomeworkPresentation(assignment, group.postedAt, timeZone, accent)
    }
    val discordUrl = display.discordUrl
    val attempt = group.attempt
    Column(
        Modifier.fillMaxWidth().glassCard(22.dp, opacity = 0.75f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (display.date != null || attempt != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    display.date?.let { Text(it, color = colors.secondaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                }
                attempt?.let { CurrentHomeworkStatusBadge(it.status) }
            }
        }
        HomeworkAssignmentDetails(assignment, display, showDeadline = true)
        attempt?.let { CurrentHomeworkReviewQuote(it) }
        HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                StudentHomeworkSubmissionAction(
                    attempt,
                    enabled = enabled && assignment.acceptsSubmissions,
                    onOpen = {
                        onOpenSubmission(StudentHomeworkSubmissionTarget(group.id, assignment, group.postedAt, attempt))
                    },
                    currentCard = true
                )
            }
            if (discordUrl != null) DiscordButton(secondary = true) {
                uriHandler.openUri(discordUrl)
            }
        }
    }
}

@Composable
private fun ArchivedStudentHomeworkCard(
    assignment: StudentHomework,
    postedAt: Instant?,
    headerAction: (@Composable () -> Unit)?,
    feedback: (@Composable () -> Unit)?,
    completion: @Composable () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().glassCard(22.dp, opacity = 0.75f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeworkContent(
            assignment, postedAt, headerAction = headerAction, afterDetails = feedback, completion = completion
        )
    }
}

@Immutable
internal data class HomeworkPresentation(
    val date: String?,
    val content: AnnotatedString,
    val attachments: String,
    val discordUrl: String?
)

internal fun prepareHomeworkPresentation(
    assignment: StudentHomework,
    postedAt: Instant?,
    timeZone: TimeZone,
    accent: Color
) = HomeworkPresentation(
    date = postedAt?.toLocalDateTime(timeZone)?.date?.format(archiveDateFormat),
    content = homeworkWithLinks(assignment.content, accent),
    attachments = assignment.attachmentNames.joinToString("\n"),
    discordUrl = assignment.discordUrl
)

@Composable
internal fun HomeworkContent(
    assignment: StudentHomework,
    postedAt: Instant? = null,
    compactDiscord: Boolean = false,
    current: Boolean = false,
    presentation: HomeworkPresentation? = null,
    showDeadline: Boolean = true,
    headerAction: (@Composable () -> Unit)? = null,
    afterDetails: (@Composable () -> Unit)? = null,
    completion: (@Composable () -> Unit)? = null
) {
    val uriHandler = LocalUriHandler.current
    val timeZone = TimeZone.currentSystemDefault()
    val accent = GlassAccent
    val display = presentation ?: remember(assignment, postedAt, timeZone, accent) {
        prepareHomeworkPresentation(assignment, postedAt, timeZone, accent)
    }
    val discordUrl = display.discordUrl
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (display.date != null || headerAction != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    display.date?.let { date ->
                        Text(
                            if (current) "$date • Актуальное" else date,
                            color = GlassMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium
                        )
                    }
                }
                headerAction?.invoke()
            }
        }
        HomeworkAssignmentDetails(assignment, display, showDeadline)
        afterDetails?.invoke()
        if (completion != null || discordUrl != null) {
            HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
        }
        if (completion != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    completion()
                }
                if (discordUrl != null) DiscordButton(secondary = true) {
                    uriHandler.openUri(discordUrl)
                }
            }
        } else if (discordUrl != null) {
            DiscordButton(Modifier.align(Alignment.End), compact = compactDiscord) { uriHandler.openUri(discordUrl) }
        }
    }
}

@Composable
private fun HomeworkAssignmentDetails(assignment: StudentHomework, display: HomeworkPresentation, showDeadline: Boolean) {
    if (showDeadline) assignment.dueAt?.let {
        Text("Срок: ${formatHomeworkDeadline(it)} МСК", color = GlassMuted, fontSize = 13.sp)
    }
    if (display.content.isNotBlank()) {
        Text(display.content, color = GlassInk, fontSize = 16.sp, lineHeight = 23.sp)
    }
    if (display.attachments.isNotEmpty()) {
        Text(display.attachments, color = GlassMuted, fontSize = 13.sp)
    }
}

@Composable
private fun DiscordButton(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    secondary: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val discordTint = if (colors.isDark) Color(0xFF818CF8) else discordIndigo
    RoundedButton(
        onClick = onClick,
        modifier = if (secondary) modifier.heightIn(min = 44.dp) else modifier,
        shape = RoundedCornerShape(14.dp),
        border = if (secondary) BorderStroke(1.dp, colors.cardBorder) else null,
        colors = when {
            secondary -> ButtonDefaults.buttonColors(
                containerColor = colors.subtleFill,
                contentColor = discordTint
            )
            compact -> ButtonDefaults.buttonColors(containerColor = colors.teacherFill, contentColor = colors.teacherText)
            else -> ButtonDefaults.buttonColors(containerColor = discordIndigo, contentColor = Color.White)
        },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Icon(painterResource(Res.drawable.ic_open_external), null, Modifier.size(16.dp))
        Text(
            if (compact) "Discord" else "Открыть в Discord",
            Modifier.padding(start = 6.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HomeworkCompletionToggle(completed: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalAppColors.current
    val background by animateColorAsState(
        if (completed) colors.successFill else colors.subtleFill,
        label = "Homework status background"
    )
    val contentColor by animateColorAsState(
        if (completed) colors.successText else colors.secondaryText,
        label = "Homework status text"
    )
    Row(
        Modifier.heightIn(min = 48.dp).glassCard(24.dp, opacity = 0.78f)
            .background(background)
            .toggleable(value = completed, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 1.5.dp.toPx()
            if (completed) {
                val corner = Offset(size.width * 0.42f, size.height * 0.69f)
                drawLine(contentColor, Offset(size.width * 0.16f, size.height * 0.47f), corner, stroke, StrokeCap.Round)
                drawLine(contentColor, corner, Offset(size.width * 0.84f, size.height * 0.29f), stroke, StrokeCap.Round)
            } else {
                drawCircle(contentColor, radius = size.minDimension * 0.40f, style = Stroke(stroke))
            }
        }
        Text(if (completed) "Сделано" else "Не сделано", color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun homeworkWithLinks(content: String, accent: Color) = buildAnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
    var remainingStart = 0
    for (match in homeworkLinkPattern.findAll(content)) {
        append(content.substring(remainingStart, match.range.first))
        val (label, markdownUrl, bracketedUrl, plainUrl) = match.destructured
        val url = markdownUrl.ifEmpty { bracketedUrl.ifEmpty { plainUrl.trimEnd('.', ',', '!', '?', ';', ':') } }
        withLink(LinkAnnotation.Url(url, linkStyle)) { append(label.ifEmpty { url }) }
        append(plainUrl.drop(url.length))
        remainingStart = match.range.last + 1
    }
    append(content.substring(remainingStart))
}
