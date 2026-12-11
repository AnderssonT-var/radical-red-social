package club.radicalapparel.app

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * Íconos de la web (estilo Feather, trazo de 2 en una cuadrícula de 24) copiados tal cual
 * desde public/js/core.js, para que la app se vea igual que la versión web.
 */
object WebIcons {
    private var raw: JSONObject? = null
    private val cache = HashMap<String, List<Path>>()

    fun init(ctx: Context) {
        if (raw != null) return
        raw = runCatching { JSONObject(ctx.assets.open("icons.json").bufferedReader().use { it.readText() }) }.getOrNull()
    }

    private val attr = Regex("""([a-zA-Z0-9-]+)="([^"]*)"""")
    private val el = Regex("""<(path|line|circle|polygon|polyline|rect)\s+([^>]*?)/?>""")

    fun paths(name: String): List<Path> = cache.getOrPut(name) {
        val svg = raw?.optString(name).orEmpty()
        el.findAll(svg).mapNotNull { m ->
            val a = attr.findAll(m.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] }
            fun f(k: String) = a[k]?.toFloatOrNull() ?: 0f
            when (m.groupValues[1]) {
                "path" -> a["d"]?.let { PathParser().parsePathString(it).toPath() }
                "line" -> Path().apply { moveTo(f("x1"), f("y1")); lineTo(f("x2"), f("y2")) }
                "circle" -> Path().apply { addOval(androidx.compose.ui.geometry.Rect(f("cx") - f("r"), f("cy") - f("r"), f("cx") + f("r"), f("cy") + f("r"))) }
                "rect" -> Path().apply {
                    val rx = a["rx"]?.toFloatOrNull() ?: 0f
                    addRoundRect(RoundRect(f("x"), f("y"), f("x") + f("width"), f("y") + f("height"), CornerRadius(rx, rx)))
                }
                else -> { // polygon / polyline
                    val nums = (a["points"] ?: "").trim().split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
                    Path().apply {
                        nums.chunked(2).filter { it.size == 2 }.forEachIndexed { i, p -> if (i == 0) moveTo(p[0], p[1]) else lineTo(p[0], p[1]) }
                        if (m.groupValues[1] == "polygon") close()
                    }
                }
            }
        }.toList()
    }
}

/** Ícono de la web. [fill] pinta además el relleno (corazón, marcador, etc.). */
@Composable
fun Ico(name: String, size: Dp = 22.dp, tint: Color = C.Text, modifier: Modifier = Modifier, stroke: Float = 2f, fill: Color? = null) {
    val ps = remember(name) { WebIcons.paths(name) }
    Canvas(modifier.size(size)) {
        val k = this.size.width / 24f
        scale(k, k, pivot = Offset.Zero) {
            ps.forEach { p ->
                if (fill != null) drawPath(p, fill, style = Fill)
                drawPath(p, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
