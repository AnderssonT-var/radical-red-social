package club.radicalapparel.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/** Márgenes laterales de .view en la web. */
val PadX = 14.dp

val TYPE_NAME = mapOf(
    "max_reps" to "Máx. repeticiones", "max_weight" to "Mayor peso", "max_pullups" to "Máx. dominadas", "max_plank" to "Plancha (tiempo)",
    "weekly_volume" to "Volumen semanal", "most_workouts" to "Más entrenamientos", "team" to "Por equipos",
)
val ANN = mapOf(
    "promo" to ("Promoción" to "megaphone"), "discount" to ("Descuento" to "tag"), "event" to ("Evento" to "calendar"),
    "notice" to ("Aviso" to "bell"), "schedule" to ("Horario especial" to "clock"), "closure" to ("Cierre" to "lock"), "competition" to ("Competencia" to "trophy"),
)
val ROLE = mapOf("owner" to "Dueño", "admin" to "Admin", "coach" to "Coach")
val RX = linkedMapOf("fire" to "🔥", "muscle" to "💪", "trophy" to "🏆", "bolt" to "⚡", "gorilla" to "🦍", "beast" to "😤")

fun countdown(end: String?): String {
    val d = parseSrv(end) ?: return ""
    val ms = d.time - System.currentTimeMillis()
    if (ms <= 0) return "Finalizado"
    val dd = ms / 86_400_000; val h = ms % 86_400_000 / 3_600_000; val m = ms % 3_600_000 / 60_000
    return if (dd > 0) "${dd}d ${h}h" else if (h > 0) "${h}h ${m}m" else "$m min"
}

fun fmtResult(v: Double, unit: String?): String {
    if (unit == "s") { val m = (v / 60).toInt(); val s = Math.round(v % 60).toInt(); return if (m > 0) "$m:${s.toString().padStart(2, '0')}" else "$s s" }
    return (num(v) + " " + (unit ?: "")).trim()
}

fun dateLong(s: String?): String {
    val d = parseSrv(s) ?: return s.orEmpty()
    return SimpleDateFormat("EEEE d 'de' MMMM", Locale("es")).format(d).replaceFirstChar { it.uppercase() }
}
fun hhmm(s: String?): String { val d = parseSrv(s) ?: return ""; return SimpleDateFormat("HH:mm", Locale("es")).format(d) }

/** Línea inferior de 1 px (border-bottom de las filas). */
fun Modifier.bottomLine(color: Color = C.Line): Modifier = this.drawBehind {
    drawLine(color, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
}

/** .blk-h: título de bloque con enlace a la derecha. */
@Composable
fun BlockHead(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        if (action != null) Text(action, color = C.Orange2, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onAction))
    }
}

/** .card.list-card: tarjeta cuyas filas se separan con una línea. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)), content = content)
}

/** .act: fila de lista con 11 px de relleno vertical. */
@Composable
fun ActRow(modifier: Modifier = Modifier, last: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (last) Modifier else Modifier.bottomLine()).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp), content = content,
    )
}

/** .empty con icono. */
@Composable
fun WebEmpty(icon: String, title: String, sub: String = "", modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ico(icon, 34.dp, C.Mut)
        Text(title, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (sub.isNotEmpty()) Text(sub, color = C.Mut, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Spin(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 18.dp), Alignment.Center) { CircularProgressIndicator(color = C.Orange, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp)) }
}

/** Etiquetas de rol (.rtag) y sello de creador. */
@Composable
fun RoleTags(role: String?, creator: Boolean = false) {
    if (creator) {
        Ico("check", 14.dp, Color.White, modifier = Modifier.padding(start = 5.dp).background(Color(0xFF1D9BF0), CircleShape).padding(2.dp), stroke = 3f)
        RTag("CREADOR", Color.White, Brush2)
    }
    val r = ROLE[role]
    if (r != null && !(creator && role == "owner")) when (role) {
        "owner" -> RTag(r.uppercase(), Color.White, null, C.Orange)
        "admin" -> RTag(r.uppercase(), C.Orange2, null, C.OrangeA)
        "coach" -> RTag(r.uppercase(), C.Green, null, Color(0x2234D27B))
        else -> RTag(r.uppercase(), C.Mut, null, C.Card2)
    }
}
private val Brush2 = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF5A1F), Color(0xFFFF8A3D)))

@Composable
private fun RTag(text: String, fg: Color, brush: androidx.compose.ui.graphics.Brush?, bg: Color = Color.Transparent) {
    val m = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp))
    Box((if (brush != null) m.background(brush) else m.background(bg)).padding(horizontal = 7.dp, vertical = 2.dp)) {
        Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
    }
}

/** Botón de icono de la web (.icon-btn). */
@Composable
fun IconBtn(icon: String, size: Dp = 42.dp, tint: Color = C.Text, iconSize: Dp = 22.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(size).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick), Alignment.Center) { Ico(icon, iconSize, tint) }
}

fun JSONObject.isGym() = b("gym") || (has("id") && i("id") == 0 && !has("username"))

// ---------------------------------------------------------------- pestañas, segmentos, hojas
/** .tabs de la web: pestañas con subrayado naranja en la activa. */
@Composable
fun WebTabs(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        Modifier.fillMaxWidth().background(Color(0xF00B0B0D)).bottomLine(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(items.size) { i ->
            val (k, n) = items[i]
            val on = k == selected
            Box(
                Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(k) }
                    .drawBehind { if (on) drawLine(C.Orange, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx()) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) { Text(n, color = if (on) C.Text else C.Mut, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1) }
        }
    }
}

/** .seg: segmentos dentro de una tarjeta; el activo va en naranja. */
@Composable
fun Seg(items: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    Row(modifier.clip(RoundedCornerShape(13.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(13.dp)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEach { (k, n) ->
            val on = k == selected
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) C.Orange else Color.Transparent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(k) }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) { Text(n, color = if (on) Color.White else C.Mut, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1) }
        }
    }
}

/** Fila horizontal de .chip-btn. */
@Composable
fun ChipRow(items: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, pad: Dp = PadX, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items.size) { i -> val (k, n) = items[i]; Pill(n, selected = k == selected) { onSelect(k) } }
    }
}

/** .select: lista desplegable con el estilo de los campos de la web. */
@Composable
fun SelectBox(value: String, options: List<Pair<String, String>>, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).background(C.Card2).border(1.dp, C.Line2, RoundedCornerShape(12.dp)).clickable { open = true }.padding(start = 14.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(options.firstOrNull { it.first == value }?.second ?: "", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
            Ico("chevD", 14.dp, C.Mut)
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.Card2) {
            options.forEach { (k, n) -> androidx.compose.material3.DropdownMenuItem(text = { Text(n) }, onClick = { open = false; onChange(k) }) }
        }
    }
}

/** .sheet: hoja inferior de la web. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun WebSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onClose, containerColor = Color(0xFF131316), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { Box(Modifier.padding(top = 8.dp).size(38.dp, 4.dp).clip(RoundedCornerShape(4.dp)).background(C.Line2)) },
        scrimColor = Color(0xA8000000),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconBtn("x", iconSize = 22.dp, onClick = onClose)
        }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 22.dp).navigationBarsPadding2(), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}
private fun Modifier.navigationBarsPadding2(): Modifier = this.then(Modifier.navigationBarsPadding())

/** .kv: dato con ícono (reto, producto). */
@Composable
fun Kv(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ico(icon, 18.dp, C.Orange)
        Column { Text(label, color = C.Mut, fontSize = 12.5.sp); Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp) }
    }
}
