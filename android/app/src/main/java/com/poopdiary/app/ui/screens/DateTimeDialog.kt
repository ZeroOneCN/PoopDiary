package com.poopdiary.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.poopdiary.app.data.dateOf
import com.poopdiary.app.data.hhmm
import com.poopdiary.app.data.today
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 自定义记录时间：先选日期再拨时间。
 *「便便时间是过去发生的」——所以默认落在当前时刻，允许往前补记。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var millis by remember { mutableLongStateOf(initialMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    val initDate = remember(initialMillis) { dateOf(initialMillis) }
    val clock = remember(initialMillis) {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = initialMillis }
        Pair(cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
    }
    val timeState = rememberTimePickerState(
        initialHour = clock.first,
        initialMinute = clock.second,
        is24Hour = true
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp)
                .background(CardBg, RoundedCornerShape(28.dp))
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Text("记录时间", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text(
                "如果刚才忘了点，可以往前补记",
                fontSize = 11.sp,
                color = Ink3
            )
            Spacer(Modifier.height(14.dp))

            // 日期行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dateLabel(dateOf(millis)) + "  " + hhmm(millis),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                TextButton(onClick = { showDatePicker = true }) {
                    Text("改日期", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Ink3)
                }
            }

            Spacer(Modifier.height(6.dp))
            TimePicker(state = timeState)

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("取消", fontSize = 13.sp, color = Ink3)
                }
                TextButton(
                    onClick = {
                        onConfirm(combine(dateOf(millis), timeState.hour, timeState.minute))
                    }
                ) {
                    Text("确定", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = dateOf(millis)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { utc ->
                        millis = utc.toLocalDateUtc()
                            .atStartOfDay(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("确定", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消", fontSize = 13.sp)
                }
            }
        ) {
            DatePicker(
                state = dateState,
                title = null,
                headline = null,
                showModeToggle = false
            )
        }
    }
}

private fun dateLabel(d: LocalDate): String {
    val t = today()
    return when (d) {
        t -> "今天"
        t.minusDays(1) -> "昨天"
        t.minusDays(2) -> "前天"
        else -> "${d.monthValue}月${d.dayOfMonth}日"
    }
}

/** DatePicker 给的是 UTC 零点的毫秒，抽成日期后按本地时区重新合成 */
private fun combine(d: LocalDate, hour: Int, minute: Int): Long =
    d.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Suppress("unused")
private fun Long.toLocalDateUtc(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
