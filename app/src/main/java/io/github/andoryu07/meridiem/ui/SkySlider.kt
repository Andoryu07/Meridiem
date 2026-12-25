package io.github.andoryu07.meridiem.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import kotlin.math.roundToInt

private val stops = listOf(
    0 to TimeBand.NIGHT, 250 to TimeBand.NIGHT, 350 to TimeBand.DAWN, 490 to TimeBand.DAWN,
    600 to TimeBand.MIDDAY, 790 to TimeBand.MIDDAY, 890 to TimeBand.GOLDEN, 1030 to TimeBand.GOLDEN,
    1130 to TimeBand.DUSK, 1270 to TimeBand.DUSK, 1370 to TimeBand.NIGHT, 1440 to TimeBand.NIGHT,
).map { (minute, band) -> minute / 1440f to band.solid }.toTypedArray()

/** The whole day as one strip of sky. Drag along it to pick a time, in quarter hours. */
@Composable
fun SkySlider(minute: Int?, is24: Boolean, onTick: () -> Unit, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(minute)
    val change by rememberUpdatedState(onChange)
    val tones = LocalTones.current
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    fun set(x: Float) {
                        val quarter = (x / size.width * 96).roundToInt().coerceIn(0, 95)
                        if (quarter * 15 != current) {
                            onTick()
                            change(quarter * 15)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        set(down.position.x)
                        horizontalDrag(down.id) {
                            it.consume()
                            set(it.position.x)
                        }
                    }
                }
                .semantics {
                    contentDescription = "Time of day"
                    stateDescription = minute?.let { TimeText.clock(it, is24) } ?: "Not set"
                    progressBarRangeInfo = ProgressBarRangeInfo((minute ?: 720).toFloat(), 0f..1425f, 95)
                    setProgress { onChange((it / 15).roundToInt() * 15); true }
                },
        ) {
            drawRect(Brush.horizontalGradient(*stops))
            for (hour in 1 until 24) {
                val x = size.width * hour / 24f
                val tall = hour % 6 == 0
                drawLine(
                    Color.White.copy(alpha = if (tall) 0.8f else 0.35f),
                    Offset(x, size.height), Offset(x, size.height - (if (tall) 14.dp else 7.dp).toPx()), 1.5.dp.toPx(), StrokeCap.Round,
                )
            }
            minute?.let {
                val x = (size.width * it / 1440f).coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
                val w = 8.dp.toPx()
                drawRoundRect(Color(0x55000000), Offset(x - w / 2 - 2, 4.dp.toPx()), Size(w + 4, size.height - 8.dp.toPx()), CornerRadius(w))
                drawRoundRect(Color.White, Offset(x - w / 2, 5.dp.toPx()), Size(w, size.height - 10.dp.toPx()), CornerRadius(w))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            for (h in listOf(0, 6, 12, 18)) {
                Text(
                    if (is24) "$h:00" else listOf("12 AM", "6 AM", "12 PM", "6 PM")[h / 6],
                    Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = tones.muted,
                )
            }
        }
    }
}
