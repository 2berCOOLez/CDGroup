package com.example.cdgroup.feature.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CalendarLocale
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import kotlinx.datetime.atStartOfDayIn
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

private fun calendarDate(utcMillis: Long): LocalDate =
    Instant.fromEpochMilliseconds(utcMillis).toLocalDateTime(TimeZone.UTC).date

@OptIn(ExperimentalMaterial3Api::class)
private object HomeworkCalendarFormatter : DatePickerFormatter {
    private val months = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    // Material passes UTC calendar dates, which must not shift with the browser's time zone.
    override fun formatMonthYear(monthMillis: Long?, locale: CalendarLocale): String? =
        monthMillis?.let(::calendarDate)?.let { "${months[it.month.ordinal]} ${it.year}" }

    override fun formatDate(dateMillis: Long?, locale: CalendarLocale, forContentDescription: Boolean): String? =
        dateMillis?.let(::calendarDate)?.formatHomeworkDate()
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val accentText = if (colors.isDark) colors.backgroundBase else Color.White
    val openedAt = remember { Clock.System.now() }
    var offsetMinutes by rememberSaveable { mutableStateOf(MoscowOffsetMinutes) }
    val timeZone = remember(offsetMinutes) { FixedOffsetTimeZone(UtcOffset(minutes = offsetMinutes)) }
    val firstDay = remember(openedAt, timeZone) {
        openedAt.toLocalDateTime(timeZone).date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    }
    val existing = deadline?.takeIf { it > openedAt }?.toLocalDateTime(HomeworkTimeZone)
    val startingTime = existing ?: (openedAt + 1.hours).toLocalDateTime(HomeworkTimeZone)
    val selectableDays = remember(firstDay) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= firstDay
        }
    }
    val date = rememberDatePickerState(
        initialSelectedDateMillis = existing?.date?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds(),
        initialDisplayedMonthMillis = existing?.date?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds() ?: firstDay,
        selectableDates = selectableDays
    )
    var hourInput by rememberSaveable { mutableStateOf(startingTime.hour.clockDigits()) }
    var minuteInput by rememberSaveable { mutableStateOf(startingTime.minute.clockDigits()) }
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    var choosingZone by rememberSaveable { mutableStateOf(false) }
    var validationTime by remember { mutableStateOf(openedAt) }
    val hour = hourInput.toIntOrNull()?.takeIf { it in 0..23 }
    val minute = minuteInput.toIntOrNull()?.takeIf { it in 0..59 }
    // The calendar encodes the selected day at UTC midnight, independent of the selected time zone.
    val chosenDate = date.selectedDateMillis?.let(::calendarDate)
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
                Column(
                    Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        if (choosingTime) "Выбери время" else "Выбери дату",
                        color = colors.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (choosingTime && chosenDate != null) chosenDate.formatHomeworkDate() else "Срок сдачи",
                        color = colors.secondaryText, fontSize = 13.sp
                    )
                }
                if (!choosingTime) {
                    DeadlineTimeZoneSelector(
                        offsetMinutes = offsetMinutes, enabled = !busy, onOpen = { choosingZone = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                }
                if (choosingTime) {
                    if (!busy) {
                        HomeworkDeadlineTimeInput(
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
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val dayTarget = if (maxWidth < 360.dp) 40.dp else 48.dp
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides dayTarget,
                            LocalContentColor provides colors.primaryText
                        ) {
                            DatePicker(
                                state = date, modifier = Modifier.fillMaxWidth(),
                                dateFormatter = HomeworkCalendarFormatter,
                                title = null, headline = null, showModeToggle = false,
                                colors = DatePickerDefaults.colors(
                                    containerColor = Color.Transparent,
                                    weekdayContentColor = colors.secondaryText,
                                    navigationContentColor = colors.primaryText,
                                    yearContentColor = colors.primaryText,
                                    currentYearContentColor = colors.accentBlue,
                                    selectedYearContentColor = accentText,
                                    selectedYearContainerColor = colors.accentBlue,
                                    dayContentColor = colors.primaryText,
                                    disabledDayContentColor = colors.secondaryText.copy(alpha = 0.45f),
                                    selectedDayContentColor = accentText,
                                    selectedDayContainerColor = colors.accentBlue,
                                    todayContentColor = colors.accentBlue,
                                    todayDateBorderColor = colors.accentBlue,
                                    dividerColor = colors.cardBorder
                                )
                            )
                        }
                    }
                }

                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(
                            enabled = !busy,
                            onClick = { if (choosingTime) choosingTime = false else requestDismiss() },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryText)
                        ) {
                            Text(if (choosingTime) "Назад" else "Отмена")
                        }
                        Button(
                            enabled = !busy && if (choosingTime) chosenDeadline != null && !expired
                                else (date.selectedDateMillis ?: Long.MIN_VALUE) >= firstDay,
                            onClick = {
                                validationTime = Clock.System.now()
                                if (!choosingTime) choosingTime = true
                                else if (chosenDeadline != null && chosenDeadline > validationTime) onConfirm(chosenDeadline)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentBlue, contentColor = accentText,
                                disabledContainerColor = colors.subtleFill, disabledContentColor = colors.secondaryText
                            )
                        ) {
                            Text(
                                when {
                                    busy -> "Сохраняем…"
                                    choosingTime -> "Готово"
                                    else -> "Выбрать время"
                                }
                            )
                        }
                    }
                    if (canClear && !choosingTime && !busy) {
                        TextButton(
                            onClick = { onConfirm(null) },
                            modifier = Modifier.align(Alignment.End),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("Убрать срок") }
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
