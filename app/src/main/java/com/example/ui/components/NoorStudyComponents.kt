package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.NoorStudyThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Composable
fun HeroEmeraldCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.heroTop, colors.heroBottom)
                )
            )
            .border(1.dp, colors.heroBorder, shape)
            .padding(contentPadding)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun EmeraldCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            horizontalAlignment = horizontalAlignment,
            content = content
        )
    }
}

@Composable
fun EmeraldTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    cornerRadius: Dp = 12.dp,
    minHeight: Dp = 48.dp,
    backgroundColor: Color = NoorStudyThemeTokens.colors.deepInset,
    borderColor: Color = NoorStudyThemeTokens.colors.insetBorder,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = NoorStudyThemeTokens.colors
    var isFocused by remember { mutableStateOf(false) }
    val activeBorder = if (isFocused) colors.gold else borderColor
    val shape = RoundedCornerShape(cornerRadius)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, activeBorder, shape)
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (leadingContent != null) {
            leadingContent()
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(colors.gold),
            textStyle = TextStyle(
                fontFamily = AppFontFamily,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                lineHeight = 20.sp
            ),
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { isFocused = it.isFocused },
            decorationBox = { innerTextField ->
                Box(
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = colors.textMuted,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                    innerTextField()
                }
            }
        )
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    minHeight: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.gold,
            contentColor = colors.textOnGold
        ),
        contentPadding = contentPadding,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        modifier = modifier.defaultMinSize(minHeight = minHeight),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountdownEventDialog(
    title: String,
    initialName: String,
    initialDateIso: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, dateIsoLocal: String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var nameInput by remember { mutableStateOf(initialName) }
    var selectedIso by remember { mutableStateOf(initialDateIso) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val parsedInitialCal = remember(initialDateIso) { parseIsoToCalendar(initialDateIso) }
    var pickedYear by remember { mutableIntStateOf(parsedInitialCal.get(Calendar.YEAR)) }
    var pickedMonth by remember { mutableIntStateOf(parsedInitialCal.get(Calendar.MONTH)) }
    var pickedDay by remember { mutableIntStateOf(parsedInitialCal.get(Calendar.DAY_OF_MONTH)) }
    var pickedHour by remember { mutableIntStateOf(parsedInitialCal.get(Calendar.HOUR_OF_DAY)) }
    var pickedMinute by remember { mutableIntStateOf(parsedInitialCal.get(Calendar.MINUTE)) }

    val formattedDisplay = remember(selectedIso) {
        if (selectedIso.isBlank()) "" else formatTargetDateDisplay(selectedIso)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmeraldTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = stringResource(R.string.placeholder_event_name),
                    modifier = Modifier.testTag("dialog_event_name_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("dialog_event_date_input"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedDisplay.ifEmpty { stringResource(R.string.placeholder_event_date) },
                        color = if (formattedDisplay.isEmpty()) colors.textMuted else colors.textPrimary,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = stringResource(R.string.placeholder_event_date),
                        tint = colors.gold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nameInput, selectedIso) },
                modifier = Modifier.testTag("dialog_event_save_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save),
                    color = colors.gold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.textSecondary
                )
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            pickedYear = utcCal.get(Calendar.YEAR)
                            pickedMonth = utcCal.get(Calendar.MONTH)
                            pickedDay = utcCal.get(Calendar.DAY_OF_MONTH)
                            showDatePicker = false
                            showTimePicker = true
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_next), color = colors.gold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = pickedHour,
            initialMinute = pickedMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_pick_time_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickedHour = timePickerState.hour
                        pickedMinute = timePickerState.minute
                        selectedIso = String.format(
                            Locale.US,
                            "%04d-%02d-%02dT%02d:%02d:00",
                            pickedYear,
                            pickedMonth + 1,
                            pickedDay,
                            pickedHour,
                            pickedMinute
                        )
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok), color = colors.gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

fun formatTargetDateDisplay(isoLocal: String): String {
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
    for (pattern in patterns) {
        val date = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getDefault()
            }.parse(isoLocal)
        }.getOrNull()
        if (date != null) {
            val out = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(date)
            return out.replace("AM", "am").replace("PM", "pm")
        }
    }
    return isoLocal
}

private fun parseIsoToCalendar(isoLocal: String): Calendar {
    val cal = Calendar.getInstance()
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
    for (pattern in patterns) {
        val date = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getDefault()
            }.parse(isoLocal)
        }.getOrNull()
        if (date != null) {
            cal.time = date
            return cal
        }
    }
    return cal
}
