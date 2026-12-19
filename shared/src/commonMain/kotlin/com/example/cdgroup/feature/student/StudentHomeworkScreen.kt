package com.example.cdgroup.feature.student

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.Composable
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
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton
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
    onSetDone: (StudentHomeworkGroup, Boolean) -> Unit,
    onOpenArchive: (StudentHomeworkGroup) -> Unit
) {
    BackHandler(onBack = onBack)
    val canUpdate = !state.homeworkLoading && state.savingHomeworkGroupId == null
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
                    enabled = state.savingHomeworkGroupId == null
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeworkGroupHeader(
                            group,
                            avatar = state.groups.firstOrNull { it.id == group.id }?.avatar,
                            badge = resolveGroupBadgeColor(state.groups.firstOrNull { it.id == group.id }?.badgeColor, group.id),
                            onOpenArchive = { onOpenArchive(group) }
                        )
                        HomeworkCard(group.current, postedAt = group.postedAt) {
                            HomeworkCompletionToggle(
                                completed = group.completed,
                                enabled = canUpdate && !state.homeworkError,
                                onChange = { onSetDone(group, it) }
                            )
                        }
                        if (state.homeworkStatusErrorGroupId == group.id) {
                            Text(
                                "Не удалось сохранить статус. Попробуй ещё раз.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudentHomeworkArchiveScreen(
    archive: StudentHomeworkArchive?,
    onBack: () -> Unit,
    onLoadMore: () -> Unit
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.homeworkPage()) {
            HomeworkHeader("Архив", "К домашним заданиям", onBack, subtitle = archive?.groupName)
            if (archive != null && archive.assignments.isEmpty() && !archive.loading && !archive.error && !archive.hasMore) {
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
                items(archive?.assignments.orEmpty(), key = { it.assignment.messageId }) { item ->
                    HomeworkCard(
                        item.assignment,
                        postedAt = item.postedAt,
                        compactDiscord = true,
                        completion = item.completed?.let { completed -> { ArchiveCompletionBadge(completed) } }
                    )
                }
                item(key = "archive-status") {
                    when {
                        archive == null -> Text("Архив недоступен", color = GlassMuted)
                        archive.loading -> Text("Загружаем задания…", color = GlassMuted)
                        archive.error -> TextButton(onClick = onLoadMore) {
                            Text("Не удалось загрузить архив. Повторить", color = GlassAccent)
                        }
                        archive.hasMore -> TextButton(onClick = onLoadMore) {
                            Text("Показать ещё", color = GlassAccent)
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
private fun HomeworkGroupHeader(group: StudentHomeworkGroup, avatar: Photo?, badge: GroupBadgeColor, onOpenArchive: () -> Unit) {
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
            modifier = Modifier.glassCard(20.dp, opacity = 0.72f),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("Архив · ${group.archiveCount}", color = GlassAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun HomeworkCard(
    assignment: StudentHomework,
    postedAt: Instant? = null,
    compactDiscord: Boolean = false,
    title: String? = null,
    completion: (@Composable () -> Unit)? = null
) {
    Column(
        Modifier.fillMaxWidth().glassCard(22.dp, opacity = 0.75f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeworkContent(assignment, postedAt, compactDiscord, title, completion = completion)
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
    accent: Color = com.example.cdgroup.ui.theme.LightAppColors.accentBlue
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
    title: String? = null,
    current: Boolean = false,
    presentation: HomeworkPresentation? = null,
    showDeadline: Boolean = true,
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
        if (title != null) {
            Text(title, color = GlassInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
        }
        display.date?.let { date ->
            Text(if (current) "$date • Актуальное" else date, color = GlassMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        if (showDeadline) assignment.dueAt?.let {
            Text("Срок: ${com.example.cdgroup.feature.group.formatHomeworkDeadline(it)} МСК", color = GlassMuted, fontSize = 13.sp)
        }
        if (display.content.isNotBlank()) {
            Text(display.content, color = GlassInk, fontSize = 16.sp, lineHeight = 23.sp)
        }
        if (display.attachments.isNotEmpty()) {
            Text(display.attachments, color = GlassMuted, fontSize = 13.sp)
        }
        if (completion != null || discordUrl != null) {
            HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
        }
        if (completion != null) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                completion()
                if (discordUrl != null) DiscordButton(compact = compactDiscord) { uriHandler.openUri(discordUrl) }
            }
        } else if (discordUrl != null) {
            DiscordButton(Modifier.align(Alignment.End), compact = compactDiscord) { uriHandler.openUri(discordUrl) }
        }
    }
}

@Composable
private fun DiscordButton(modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    RoundedButton(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors = if (compact) {
            ButtonDefaults.buttonColors(containerColor = archiveBadgeBlue, contentColor = GlassAccent)
        } else {
            ButtonDefaults.buttonColors(containerColor = discordIndigo, contentColor = Color.White)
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
private fun ArchiveCompletionBadge(completed: Boolean) {
    Text(
        if (completed) "Сделано" else "Не сделано",
        modifier = Modifier.background(if (completed) archiveBadgeBlue else Color(0xFFF0F4FA), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        color = if (completed) GlassAccent else GlassMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun HomeworkCompletionToggle(completed: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val background by animateColorAsState(
        if (completed) Color(0xFFDCFCE7) else Color(0xFFF0F4FA),
        label = "Homework status background"
    )
    val contentColor by animateColorAsState(
        if (completed) Color(0xFF166534) else GlassMuted,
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
