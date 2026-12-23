package kz.sozup.app.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.sozup.app.domain.model.DayActivity
import kz.sozup.app.utils.countRu
import java.time.format.TextStyle
import java.util.Locale

private const val ANIMATION_MS = 700

/** Доля от 0 до 1, которая при первом показе плавно вырастает от нуля. */
@Composable
private fun animatedFraction(target: Float): Float {
    var isStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { isStarted = true }
    val value by animateFloatAsState(
        targetValue = if (isStarted) target.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(ANIMATION_MS),
        label = "fraction",
    )
    return value
}

@Composable
fun ProgressRing(
    progress: Float,
    size: Dp,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fraction = animatedFraction(progress)
    Box(modifier.width(size).height(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.width(size).height(size)) {
            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arc = Size(this.size.width - stroke.width, this.size.height - stroke.width)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arc, style = stroke)
            if (fraction > 0f) {
                drawArc(color, -90f, 360f * fraction, false, Offset(inset, inset), arc, style = stroke)
            }
        }
        content()
    }
}

/** Столбцы ответов за семь дней, сегодняшний выделен цветом. */
@Composable
fun ActivityChart(days: List<DayActivity>, modifier: Modifier = Modifier) {
    val max = days.maxOfOrNull { it.reviews }?.coerceAtLeast(1) ?: 1
    val locale = Locale.forLanguageTag("ru")
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEachIndexed { index, day ->
            val isToday = index == days.lastIndex
            val weekday = day.date.dayOfWeek
            val fraction = animatedFraction(day.reviews.toFloat() / max)
            Column(
                modifier = Modifier.weight(1f).clearAndSetSemantics {
                    contentDescription = weekday.getDisplayName(TextStyle.FULL, locale) + ": " +
                        countRu(day.reviews, "ответ", "ответа", "ответов")
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    if (day.reviews > 0) day.reviews.toString() else "",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
                Box(Modifier.height(120.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 40.dp)
                            .heightIn(min = 6.dp)
                            .height(120.dp * fraction)
                            .background(
                                when {
                                    day.reviews == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                },
                                RoundedCornerShape(8.dp),
                            ),
                    )
                }
                Text(
                    weekday.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Горизонтальная полоса распределения с подписью и числом. */
@Composable
fun DistributionBar(label: String, count: Int, total: Int, color: Color, modifier: Modifier = Modifier) {
    val fraction = animatedFraction(if (total == 0) 0f else count.toFloat() / total)
    Column(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "$label: ${countRu(count, "слово", "слова", "слов")}"
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(count.toString(), style = MaterialTheme.typography.titleSmall)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
        ) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color, RoundedCornerShape(4.dp)))
        }
    }
}
