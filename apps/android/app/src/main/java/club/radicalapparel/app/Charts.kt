package club.radicalapparel.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Una serie de barras apiladas: nombre, color y un valor por día. */
class BarSeries(val name: String, val color: Color, val values: List<Int>)

/** Barras apiladas que crecen al aparecer. */
@Composable
fun StackedBars(labels: List<String>, series: List<BarSeries>, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(labels, series.map { it.values }) { grow.snapTo(0f); grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val totals = labels.indices.map { i -> series.sumOf { it.values.getOrElse(i) { 0 } } }
    val top = (totals.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = labels.size.coerceAtLeast(1)
            val slot = size.width / n; val bw = slot * 0.52f
            // líneas guía
            for (g in 0..3) { val y = size.height * g / 3f; drawLine(C.Line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f) }
            labels.indices.forEach { i ->
                var y = size.height
                series.forEach { s ->
                    val v = s.values.getOrElse(i) { 0 }
                    val h = size.height * (v.toFloat() / top) * grow.value
                    if (h > 0.5f) {
                        drawRoundRect(
                            Brush.verticalGradient(listOf(s.color, s.color.copy(alpha = .72f)), startY = y - h, endY = y),
                            Offset(slot * i + (slot - bw) / 2f, y - h), Size(bw, h), CornerRadius(bw / 3f),
                        )
                        y -= h + 2f
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            labels.forEach { Text(it, Modifier.weight(1f), color = C.Mut, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            series.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(s.color, CircleShape)); Text(s.name, Modifier.padding(start = 6.dp), color = C.Mut, fontSize = 11.sp)
                }
            }
        }
    }
}

/** Anillo de progreso animado con un valor al centro. */
@Composable
fun Donut(fraction: Float, centerText: String, label: String, modifier: Modifier = Modifier, size: Dp = 112.dp, color: Color = C.Orange) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(fraction) { a.animateTo(fraction.coerceIn(0f, 1f), tween(1000, easing = FastOutSlowInEasing)) }
    Box(modifier.size(size), Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = size.toPx() * 0.12f
            val inset = sw / 2f
            drawArc(C.Card2, 0f, 360f, false, topLeft = Offset(inset, inset), size = Size(this.size.width - sw, this.size.height - sw), style = Stroke(sw))
            drawArc(
                Brush.sweepGradient(listOf(C.Orange2, color, C.Orange2)), -90f, 360f * a.value, false,
                topLeft = Offset(inset, inset), size = Size(this.size.width - sw, this.size.height - sw), style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerText, fontWeight = FontWeight.Black, fontSize = 20.sp)
            Text(label, color = C.Mut, fontSize = 10.sp)
        }
    }
}

/** Número que cuenta hasta su valor. */
@Composable
fun CountUp(target: Int, modifier: Modifier = Modifier, fontSize: Int = 17, color: Color = C.Text) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target.toFloat(), tween(800, easing = FastOutSlowInEasing)) }
    Text("${a.value.toInt()}", modifier, fontWeight = FontWeight.Black, fontSize = fontSize.sp, color = color)
}

/** Barra de progreso horizontal que se llena. */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = C.Orange) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(fraction) { a.animateTo(fraction.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        drawRoundRect(C.Card2, size = size, cornerRadius = CornerRadius(size.height / 2))
        drawRoundRect(Brush.horizontalGradient(listOf(C.Orange2, color)), size = Size(size.width * a.value, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}
