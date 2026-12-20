package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.KeyboardAwareDialog
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private val DeadlineOffsetNames = mapOf(
    120 to "Калининград", MoscowOffsetMinutes to "Москва", 240 to "Самара", 300 to "Екатеринбург",
    360 to "Омск", 420 to "Красноярск", 480 to "Иркутск", 540 to "Якутск",
    600 to "Владивосток", 660 to "Магадан", 720 to "Камчатка"
)
private val DeadlineOffsetChoices = (listOf(MoscowOffsetMinutes, 0) + DeadlineOffsetNames.keys + (
    (-12..14).map { it * 60 } + listOf(-570, -210, 210, 270, 330, 345, 390, 525, 570, 630, 765, 825)
).sorted()).distinct()

private fun formatDeadlineOffset(minutes: Int): String =
    if (minutes == 0) "UTC" else "UTC${UtcOffset(minutes = minutes)}"

@Composable
internal fun HomeworkDeadlineDialog(
    deadline: Instant?,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
    canClear: Boolean = false,
    onConfirm: (Instant?) -> Unit
) {
    val colors = LocalAppColors.current
    val openedAt = remember { Clock.System.now() }
    var offsetMinutes by rememberSaveable { mutableStateOf(MoscowOffsetMinutes) }
    val timeZone = remember(offsetMinutes) { FixedOffsetTimeZone(UtcOffset(minutes = offsetMinutes)) }
    val firstDay = remember(openedAt, timeZone) {
        openedAt.toLocalDateTime(timeZone).date
    }
    val existing = deadline?.takeIf { it > openedAt }?.toLocalDateTime(HomeworkTimeZone)
    val startingTime = existing ?: (openedAt + 1.hours).toLocalDateTime(HomeworkTimeZone)
    var selectedDate by rememberSaveable { mutableStateOf(existing?.date?.toString()) }
    var displayedMonth by rememberSaveable { mutableStateOf((existing?.date ?: firstDay).toString()) }
    var showDial by rememberSaveable { mutableStateOf(false) }
    var hourInput by rememberSaveable { mutableStateOf(startingTime.hour.clockDigits()) }
    var minuteInput by rememberSaveable { mutableStateOf(startingTime.minute.clockDigits()) }
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    var choosingZone by rememberSaveable { mutableStateOf(false) }
    var validationTime by remember { mutableStateOf(openedAt) }
    val hour = hourInput.toIntOrNull()?.takeIf { it in 0..23 }
    val minute = minuteInput.toIntOrNull()?.takeIf { it in 0..59 }
    val chosenDate = selectedDate?.let { LocalDate.parse(it) }
    val chosenDeadline = if (chosenDate != null && hour != null && minute != null) {
        LocalDateTime(chosenDate, LocalTime(hour, minute)).toInstant(timeZone)
    } else {
        null
    }
    val expired = choosingTime && chosenDeadline != null && chosenDeadline <= validationTime
    val requestDismiss = {
        if (!busy) {
            if (choosingZone) choosingZone = false else onDismiss()
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(choosingTime) { scroll.scrollTo(0) }

    KeyboardAwareDialog(onDismissRequest = requestDismiss) {
        GlassDialog(
            onDismissRequest = requestDismiss,
            dismissEnabled = !busy,
            maxWidth = if (choosingTime && !choosingZone) 336.dp else 408.dp,
            backgroundBaseColor = colors.dialogSurface,
            panelPadding = 8.dp
        ) {
            if (choosingZone) {
                DeadlineTimeZoneList(offsetMinutes, onBack = { choosingZone = false }) {
                    offsetMinutes = it
                    choosingZone = false
                }
                return@GlassDialog
            }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (choosingTime) "Выбери время" else "Выбери дату",
                            color = colors.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (choosingTime && chosenDate != null) chosenDate.formatHomeworkDate() else "Срок сдачи",
                            color = colors.secondaryText, fontSize = 13.sp
                        )
                    }
                    if (choosingTime) {
                        DeadlineRoundButton(
                            size = 38.dp, enabled = !busy, onClick = { showDial = !showDial }
                        ) {
                            DeadlineTimeModeIcon(showDial)
                        }
                    } else if (canClear && deadline != null) {
                        DeadlineRoundButton(
                            size = 38.dp, enabled = !busy, onClick = { onConfirm(null) },
                            tint = if (colors.isDark) Color(0xFFFFAEA8) else Color(0xFF9D3735)
                        ) {
                            Icon(Icons.Rounded.Delete, "Убрать срок", Modifier.size(20.dp))
                        }
                    }
                }
                if (!choosingTime) {
                    DeadlineTimeZoneSelector(
                        offsetMinutes = offsetMinutes, enabled = !busy, onOpen = { choosingZone = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                }
                if (choosingTime) {
                    if (!busy) {
                        if (showDial) {
                            DeadlineClockDial(
                                hour, minute,
                                onHourChange = { hourInput = it.clockDigits() },
                                onMinuteChange = { minuteInput = it.clockDigits() },
                                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp)
                            )
                        } else HomeworkDeadlineTimeInput(
                            hour = hourInput, minute = minuteInput,
                            onHourChange = { hourInput = it }, onMinuteChange = { minuteInput = it },
                            onHourBlur = { if (hourInput.length == 1) hourInput = "0$hourInput" },
                            onMinuteBlur = { if (minuteInput.length == 1) minuteInput = "0$minuteInput" },
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp)
                        )
                    }
                    DeadlineTimeZoneSelector(
                        offsetMinutes = offsetMinutes, enabled = !busy, onOpen = { choosingZone = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                } else if (!busy) {
                    DeadlineCalendar(
                        firstDay = firstDay,
                        displayedDate = LocalDate.parse(displayedMonth),
                        selectedDate = chosenDate,
                        onMonthChange = { displayedMonth = it.toString() },
                        onDateChange = { selectedDate = it.toString() },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val message = when {
                        choosingTime && hour == null && hourInput.isNotEmpty() -> "Часы должны быть от 00 до 23."
                        choosingTime && minute == null && minuteInput.isNotEmpty() -> "Минуты должны быть от 00 до 59."
                        expired -> "Выбери время в будущем."
                        else -> error
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            modifier = Modifier.weight(1f).height(48.dp),
                            enabled = !busy,
                            onClick = { if (choosingTime) choosingTime = false else requestDismiss() },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.subtleFill, contentColor = colors.primaryText
                            )
                        ) {
                            Text(if (choosingTime) "Назад" else "Отмена")
                        }
                        Button(
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            enabled = !busy && if (choosingTime) chosenDeadline != null && !expired
                                else chosenDate != null && chosenDate >= firstDay,
                            onClick = {
                                validationTime = Clock.System.now()
                                if (!choosingTime) choosingTime = true
                                else if (chosenDeadline != null && chosenDeadline > validationTime) onConfirm(chosenDeadline)
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentBlue, contentColor = Color.White,
                                disabledContainerColor = colors.subtleFill, disabledContentColor = colors.secondaryText
                            )
                        ) {
                            Text(
                                when {
                                    busy -> "Сохраняем…"
                                    choosingTime -> "Готово"
                                    else -> "Выбрать время"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeadlineTimeZoneSelector(offsetMinutes: Int, enabled: Boolean, onOpen: () -> Unit, modifier: Modifier) {
    val colors = LocalAppColors.current
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Часовой пояс", color = colors.secondaryText, fontSize = 13.sp)
        TextButton(
            onClick = onOpen, enabled = enabled,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.accentBlue),
            contentPadding = PaddingValues(start = 10.dp, end = 6.dp)
        ) {
            Text(if (offsetMinutes == MoscowOffsetMinutes) "Москва (МСК)" else formatDeadlineOffset(offsetMinutes))
            Icon(Icons.Default.ArrowDropDown, null)
        }
    }
}

@Composable
private fun DeadlineTimeZoneList(offsetMinutes: Int, onBack: () -> Unit, onSelect: (Int) -> Unit) {
    val colors = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            "Часовой пояс", Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            color = colors.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold
        )
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 320.dp).selectableGroup()) {
            items(DeadlineOffsetChoices, key = { it }) { minutes ->
                val selected = minutes == offsetMinutes
                val offset = formatDeadlineOffset(minutes)
                val label = DeadlineOffsetNames[minutes]?.let { "$offset · $it" } ?: offset
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected, role = Role.RadioButton, onClick = { onSelect(minutes) })
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected, onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.accentBlue, unselectedColor = colors.secondaryText)
                    )
                    Text(label, color = if (selected) colors.accentBlue else colors.primaryText)
                }
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.End).padding(end = 12.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryText)) { Text("Назад") }
    }
}
