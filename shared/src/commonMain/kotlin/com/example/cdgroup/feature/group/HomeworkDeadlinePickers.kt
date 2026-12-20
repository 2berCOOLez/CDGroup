package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val calendarMonths = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)
private val calendarWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
internal fun DeadlineRoundButton(
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = LocalAppColors.current.primaryText,
    content: @Composable () -> Unit
) {
    val colors = LocalAppColors.current
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides size) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = colors.subtleFill,
            contentColor = if (enabled) tint else tint.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, colors.cardBorder)
        ) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
internal fun DeadlineCalendar(
    firstDay: LocalDate,
    displayedDate: LocalDate,
    selectedDate: LocalDate?,
    onMonthChange: (LocalDate) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val month = LocalDate(displayedDate.year, displayedDate.month, 1)
    val nextMonth = month.plus(DatePeriod(months = 1))
    val leadingDays = month.dayOfWeek.ordinal
    val previousMonth = month.plus(DatePeriod(months = -1))
    val lastYear = maxOf(2100, month.year, firstDay.year)
    var choosingYear by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${calendarMonths[month.month.ordinal]} ${month.year}",
                Modifier.weight(1f)
                    .clickable(role = Role.Button, onClickLabel = "Выбрать год") { choosingYear = !choosingYear }
                    .padding(vertical = 8.dp),
                color = colors.primaryText, fontWeight = FontWeight.SemiBold
            )
            DeadlineRoundButton(
                34.dp, !choosingYear && month > LocalDate(firstDay.year, firstDay.month, 1),
                { onMonthChange(previousMonth) }
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Предыдущий месяц", Modifier.size(20.dp))
            }
            DeadlineRoundButton(34.dp, !choosingYear && nextMonth.year <= lastYear, { onMonthChange(nextMonth) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Следующий месяц", Modifier.size(20.dp))
            }
        }
        if (choosingYear) {
            val firstYear = firstDay.year
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 272.dp),
                state = rememberLazyListState((month.year - firstYear).coerceAtLeast(0))
            ) {
                items(lastYear - firstYear + 1) { index ->
                    val year = firstYear + index
                    Text(
                        year.toString(),
                        Modifier.fillMaxWidth().selectable(year == month.year, role = Role.RadioButton) {
                            val target = LocalDate(year, month.month, 1)
                            onMonthChange(maxOf(target, LocalDate(firstDay.year, firstDay.month, 1)))
                            choosingYear = false
                        }.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = if (year == month.year) colors.accentBlue else colors.primaryText
                    )
                }
            }
            return@Column
        }
        Row(Modifier.fillMaxWidth()) {
            calendarWeekdays.forEach { weekday ->
                Box(Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) {
                    Text(weekday, color = colors.secondaryText, fontSize = 12.sp)
                }
            }
        }
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val index = week * 7 + weekday - leadingDays
                    val day = month.plus(DatePeriod(days = index))
                    Box(Modifier.weight(1f).height(40.dp), contentAlignment = Alignment.Center) {
                        if (index >= 0 && day < nextMonth) {
                            val selected = day == selectedDate
                            val enabled = day >= firstDay
                            val shape = RoundedCornerShape(12.dp)
                            val decoration = when {
                                selected -> Modifier.background(colors.accentBlue, shape)
                                day == firstDay -> Modifier.border(1.dp, colors.accentBlue, shape)
                                else -> Modifier
                            }
                            Box(
                                Modifier.size(36.dp).then(decoration)
                                    .selectable(selected, enabled, Role.RadioButton) { onDateChange(day) }
                                    .semantics { contentDescription = day.formatHomeworkDate() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    (index + 1).toString(),
                                    color = when {
                                        !enabled -> colors.secondaryText.copy(alpha = 0.45f)
                                        selected -> Color.White
                                        day == firstDay -> colors.accentBlue
                                        else -> colors.primaryText
                                    },
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeadlineTimeModeIcon(showDial: Boolean) {
    val tint = LocalContentColor.current
    Canvas(
        Modifier.size(20.dp).semantics {
            contentDescription = if (showDial) "Ввести время с клавиатуры" else "Открыть циферблат"
        }
    ) {
        val stroke = 1.6.dp.toPx()
        if (showDial) {
            drawRoundRect(
                tint, Offset(0f, size.height * 0.18f), Size(size.width, size.height * 0.64f),
                CornerRadius(2.dp.toPx()), style = Stroke(stroke)
            )
            repeat(4) { column ->
                val x = size.width * (0.21f + column * 0.19f)
                drawCircle(tint, stroke / 2, Offset(x, size.height * 0.41f))
            }
            drawLine(tint, Offset(size.width * 0.28f, size.height * 0.61f),
                Offset(size.width * 0.72f, size.height * 0.61f), stroke)
        } else {
            drawCircle(tint, size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            drawLine(tint, center, Offset(center.x, size.height * 0.23f), stroke)
            drawLine(tint, center, Offset(size.width * 0.69f, size.height * 0.61f), stroke)
        }
    }
}

@Composable
internal fun DeadlineClockDial(
    hour: Int?,
    minute: Int?,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    var choosingMinute by rememberSaveable { mutableStateOf(false) }
    var afternoon by rememberSaveable { mutableStateOf((hour ?: 0) >= 12) }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DeadlineDialTab("Часы · ${hour?.clockDigits() ?: "–"}", !choosingMinute) { choosingMinute = false }
            DeadlineDialTab("Минуты · ${minute?.clockDigits() ?: "–"}", choosingMinute) { choosingMinute = true }
        }
        Box(
            Modifier.size(185.dp).background(colors.subtleFill, CircleShape)
                .border(1.dp, colors.cardBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            repeat(12) { index ->
                val angle = index * PI / 6
                val value = if (choosingMinute) index * 5 else index + if (afternoon) 12 else 0
                val selected = value == if (choosingMinute) minute else hour
                Box(
                    Modifier.offset((sin(angle) * 73).dp, (-cos(angle) * 73).dp)
                        .size(36.dp)
                        .background(if (selected) colors.accentBlue else Color.Transparent, CircleShape)
                        .selectable(selected, role = Role.RadioButton) {
                            if (choosingMinute) onMinuteChange(value) else {
                                onHourChange(value)
                                choosingMinute = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        value.clockDigits(),
                        color = if (selected) Color.White else colors.primaryText,
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (!choosingMinute) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeadlineDialTab("00–11", !afternoon) { afternoon = false }
                DeadlineDialTab("12–23", afternoon) { afternoon = true }
            }
        }
    }
}

@Composable
private fun DeadlineDialTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)
    Text(
        label,
        Modifier.background(colors.subtleFill, shape)
            .border(1.dp, if (selected) colors.accentBlue else colors.cardBorder, shape)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = if (selected) colors.accentBlue else colors.primaryText,
        fontSize = 13.sp
    )
}
