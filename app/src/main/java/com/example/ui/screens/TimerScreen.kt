package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.NoorButton
import com.example.ui.components.NoorCard
import com.example.ui.components.NoorCardTitle
import com.example.ui.components.NoorClickableInput
import com.example.ui.components.NoorTextField
import com.example.ui.theme.NoorStudyThemeTokens
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class CountdownParts(
    val days: String = "00",
    val hours: String = "00",
    val mins: String = "00",
    val secs: String = "00"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    eventName: String,
    countdown: CountdownParts,
    onSaveCountdown: (name: String, dateIsoLocal: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var inputEventName by rememberSaveable { mutableStateOf("") }
    var selectedDateIso by rememberSaveable { mutableStateOf("") }
    var selectedDateDisplay by rememberSaveable { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedYear by remember { mutableIntStateOf(2027) }
    var pickedMonth by remember { mutableIntStateOf(1) } // 0-indexed (Feb = 1)
    var pickedDay by remember { mutableIntStateOf(8) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Countdown Display Card
        NoorCard {
            NoorCardTitle(
                text = eventName,
                modifier = Modifier.testTag("event_title")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeBox(
                    value = countdown.days,
                    label = stringResource(R.string.label_days),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_days")
                )
                TimeBox(
                    value = countdown.hours,
                    label = stringResource(R.string.label_hours),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_hours")
                )
                TimeBox(
                    value = countdown.mins,
                    label = stringResource(R.string.label_mins),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_mins")
                )
                TimeBox(
                    value = countdown.secs,
                    label = stringResource(R.string.label_secs),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_secs")
                )
            }
        }

        // Customize Countdown Card
        NoorCard {
            NoorCardTitle(text = stringResource(R.string.customize_countdown_title))
            Spacer(modifier = Modifier.height(12.dp))
            NoorTextField(
                value = inputEventName,
                onValueChange = { inputEventName = it },
                placeholder = stringResource(R.string.placeholder_event_name),
                modifier = Modifier.testTag("input_event_name")
            )
            Spacer(modifier = Modifier.height(10.dp))
            NoorClickableInput(
                text = selectedDateDisplay,
                placeholder = stringResource(R.string.placeholder_event_date),
                onClick = { showDatePicker = true },
                modifier = Modifier.testTag("input_event_date"),
                trailingContent = {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = stringResource(R.string.placeholder_event_date),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            NoorButton(
                onClick = { onSaveCountdown(inputEventName, selectedDateIso) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_countdown_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_countdown),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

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
                    },
                    modifier = Modifier.testTag("date_picker_confirm")
                ) {
                    Text(stringResource(R.string.action_next))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = 0,
            initialMinute = 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = colors.bgCard,
            titleContentColor = colors.textPrimary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_pick_time_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val monthNum = pickedMonth + 1
                        val hour = timePickerState.hour
                        val minute = timePickerState.minute
                        selectedDateIso = String.format(
                            Locale.US,
                            "%04d-%02d-%02dT%02d:%02d:00",
                            pickedYear,
                            monthNum,
                            pickedDay,
                            hour,
                            minute
                        )
                        val amPm = if (hour >= 12) "PM" else "AM"
                        val hour12 = when {
                            hour == 0 -> 12
                            hour > 12 -> hour - 12
                            else -> hour
                        }
                        selectedDateDisplay = String.format(
                            Locale.US,
                            "%04d-%02d-%02d  %02d:%02d %s",
                            pickedYear,
                            monthNum,
                            pickedDay,
                            hour12,
                            minute,
                            amPm
                        )
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("time_picker_confirm")
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TimeBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgInput)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.accent,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label.uppercase(Locale.US),
            fontSize = 11.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
