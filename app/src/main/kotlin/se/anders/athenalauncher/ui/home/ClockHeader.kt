package se.anders.athenalauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZonedDateTime
import java.util.Locale

private const val MIN_DATE_SP = 12f

/** [scalePercent] is the clock size setting (FR-015); it scales the time and date together. */
@Composable
fun ClockHeader(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    scalePercent: Int = 100,
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(ZonedDateTime.now()) }

    // NFR-006: update from system broadcasts, not polling.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = ZonedDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        now = ZonedDateTime.now()
        onDispose { context.unregisterReceiver(receiver) }
    }

    val locale: Locale = LocalConfiguration.current.locales[0]
    val is24h = DateFormat.is24HourFormat(context)
    val text = formatClock(
        now = now,
        locale = locale,
        timePattern = DateFormat.getBestDateTimePattern(locale, if (is24h) "Hm" else "hm"),
        datePattern = DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"),
    )

    // Scale the font sizes themselves: a Density override would go through Android's non-linear font scaling,
    // which barely enlarges big text such as the time.
    val factor = scalePercent / 100f
    fun TextStyle.scaled() = copy(fontSize = fontSize * factor, lineHeight = lineHeight * factor)

    Column(modifier = modifier, horizontalAlignment = horizontalAlignment) {
        Text(
            text = text.time,
            style = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.onBackground).copy(fontWeight = FontWeight.Light).scaled(),
            softWrap = false,
        )
        Text(
            text = text.date,
            // The date never drops below a readable size, however small the clock is set (FR-015).
            style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onBackground).scaled()
                .let { it.copy(fontSize = it.fontSize.value.coerceAtLeast(MIN_DATE_SP).sp) },
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
