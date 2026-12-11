package club.radicalapparel.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

val MUSCLE_ES = mapOf(
    "chest" to "Pecho", "shoulders" to "Hombros", "biceps" to "Bíceps", "triceps" to "Tríceps", "forearms" to "Antebrazos",
    "abdominals" to "Abdomen", "quadriceps" to "Cuádriceps", "hamstrings" to "Isquiotibiales", "glutes" to "Glúteos", "calves" to "Pantorrillas",
    "lats" to "Dorsales", "middle back" to "Espalda media", "lower back" to "Espalda baja", "traps" to "Trapecios", "adductors" to "Aductores",
    "abductors" to "Abductores", "neck" to "Cuello",
)
val GROUP_ES = mapOf(
    "pecho" to "Pecho", "espalda" to "Espalda", "hombros" to "Hombros", "biceps" to "Bíceps", "triceps" to "Tríceps", "antebrazos" to "Antebrazos",
    "abdomen" to "Abdomen", "gluteos" to "Glúteos", "cuadriceps" to "Cuádriceps", "isquios" to "Isquiotibiales", "pantorrillas" to "Pantorrillas",
    "cardio" to "Cardio", "cuerpo" to "Cuerpo completo", "estiramiento" to "Estiramiento",
)

/** Biblioteca de ejercicios en memoria (se baja una vez por sesión). */
object ExLib {
    var items: List<JSONObject>? = null
    suspend fun get(force: Boolean = false): List<JSONObject> {
        if (!force) items?.let { return it }
        val l = Net.obj("exercises").a("items").objs()
        items = l; return l
    }
    fun byId(id: Int) = items?.firstOrNull { it.i("id") == id }
    fun byName(n: String): JSONObject? {
        val k = norm(n)
        return items?.firstOrNull { norm(it.s("name")) == k }
    }
    fun norm(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()
}

fun animUrl(ex: JSONObject) = "/ejercicios/a/${ex.i("img")}.webp"
fun thumbUrl(ex: JSONObject) = "/ejercicios/t/${ex.i("img")}.webp"

// ------------------------------------------------------------------ biblioteca
@Composable
fun ExercisesScreen(nav: NavController) {
    val l = rememberLoader { ExLib.get() }
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    var eq by remember { mutableStateOf("") }
    var lv by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ejercicios", onBack = { nav.popBackStack() })
        Load(l) { all ->
            val k = ExLib.norm(q)
            fun ok(it: JSONObject, g: Boolean = true) =
                (!g || group.isEmpty() || it.s("muscle") == group) && (eq.isEmpty() || it.s("equipment") == eq) && (lv.isEmpty() || it.s("level") == lv) && (!mine || it.b("custom")) &&
                    (k.isEmpty() || ExLib.norm(it.s("name") + " " + it.s("equipment") + " " + GROUP_ES[it.s("muscle")]).contains(k))
            val shown = all.filter { ok(it) }
            val eqs = all.map { it.s("equipment") }.filter { it.isNotBlank() }.distinct().sortedBy { ExLib.norm(it) }
            val hasF = group.isNotEmpty() || eq.isNotEmpty() || lv.isNotEmpty() || mine || q.isNotEmpty()
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Fixed(2), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${all.size} ejercicios con animación: mira cómo se hace y qué músculo trabaja.", color = C.Mut, fontSize = 15.sp, lineHeight = 22.sp)
                        Field("", q, { q = it }, Modifier.fillMaxWidth(), placeholder = "Buscar por nombre, músculo o equipo…")
                        val gc = GROUP_ES.keys.associateWith { g -> all.count { ok(it, false) && it.s("muscle") == g } }
                        val chips = buildList { add("" to "Todos ${gc.values.sum()}"); GROUP_ES.forEach { (g, n) -> if ((gc[g] ?: 0) > 0) add(g to "$n ${gc[g]}") } }
                        ChipRow(chips, group, pad = 0.dp) { group = it }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectBox(eq, listOf("" to "Todo el equipo") + eqs.map { it to it }, Modifier.weight(1f)) { eq = it }
                        }
                        Seg(listOf("" to "Todos", "principiante" to "Principiante", "intermedio" to "Intermedio", "avanzado" to "Avanzado"), lv) { lv = it }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (all.any { it.b("custom") }) Pill("Solo del gimnasio", selected = mine) { mine = !mine }
                            if (hasF) Text("Limpiar filtros", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline, modifier = Modifier.clickable { q = ""; group = ""; eq = ""; lv = ""; mine = false })
                            Text("${shown.size} ejercicio${if (shown.size == 1) "" else "s"}", color = C.Mut, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f))
                        }
                    }
                }
                items(shown, key = { it.i("id") }) { ex ->
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp))
                            .clickable { nav.navigate("ejercicio/${ex.i("id")}") }.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Color.White)) {
                            if (ex.i("images") > 0) Img(thumbUrl(ex), Modifier.fillMaxSize(), ContentScale.Fit, Color.White)
                            else Box(Modifier.fillMaxSize().background(C.Card2), Alignment.Center) { Text(GROUP_ES[ex.s("muscle")].orEmpty(), color = C.Mut, fontWeight = FontWeight.Bold) }
                        }
                        Text(ex.s("name"), fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.5.sp, maxLines = 2, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                        Text(listOf(GROUP_ES[ex.s("muscle")], ex.s("equipment")).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "), color = C.Mut, fontSize = 13.sp, maxLines = 2, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                    }
                }
                if (shown.isEmpty()) item(span = { GridItemSpan(2) }) { WebEmpty("dumbbell", "Sin resultados", "Prueba con otro nombre o limpia los filtros") }
            }
        }
    }
}

@Composable
fun ExerciseScreen(id: Int, nav: NavController) {
    val l = rememberLoader(id) { ExLib.get(); ExLib.byId(id) ?: throw ApiError("Ejercicio no encontrado") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ejercicio", onBack = { nav.popBackStack() })
        Load(l) { ex ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Text(ex.s("name"), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(12.dp))
                if (ex.i("images") > 0) {
                    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp)).background(Color.White)) {
                        Img(animUrl(ex), Modifier.fillMaxSize(), ContentScale.Fit, Color.White)
                    }
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(GROUP_ES[ex.s("muscle")] ?: ex.s("muscle"))
                    if (ex.s("equipment").isNotBlank()) Tag(ex.s("equipment"), C.Mut)
                    Tag(ex.s("level").replaceFirstChar { it.uppercase() }, C.Mut)
                    if (ex.s("type").isNotBlank()) Tag(ex.s("type"), C.Mut)
                }
                val prim = ex.a("primary").strs(); val sec = ex.a("secondary").strs()
                if (prim.isNotEmpty() || sec.isNotEmpty()) {
                    Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (prim.isNotEmpty()) {
                                Text("Músculo principal", color = C.Mut, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { prim.forEach { Tag(MUSCLE_ES[it] ?: it) } }
                            }
                            if (sec.isNotEmpty()) {
                                Text("Apoyo", color = C.Mut, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { sec.forEach { Tag(MUSCLE_ES[it] ?: it, C.Amber) } }
                            }
                        }
                    }
                }
                if (ex.s("hint").isNotBlank()) Card(Modifier.padding(16.dp).fillMaxWidth()) {
                    Column { Text("Recomendación", color = C.Mut, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(ex.s("hint"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp)) }
                }
                val steps = ex.a("steps").strs()
                if (steps.isNotEmpty()) {
                    Section("Cómo hacerlo")
                    steps.forEachIndexed { i, s ->
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(C.OrangeA), Alignment.Center) { Text("${i + 1}", color = C.Orange, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                            Spacer(Modifier.width(12.dp))
                            Text(s, lineHeight = 21.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (ex.s("tip").isNotBlank()) Card(Modifier.padding(16.dp).fillMaxWidth()) { Column { Text("💡 Consejo", fontWeight = FontWeight.ExtraBold); Muted(ex.s("tip"), Modifier.padding(top = 4.dp), 14) } }
            }
        }
    }
}

// ------------------------------------------------------------------ rutinas
private val GOALS = listOf("" to "Todas", "fuerza" to "Fuerza", "hipertrofia" to "Hipertrofia", "grasa" to "Pérdida de grasa", "resistencia" to "Resistencia", "general" to "General")
private val LEVELS = listOf("" to "Todos los niveles", "principiante" to "Principiante", "intermedio" to "Intermedio", "avanzado" to "Avanzado")
private val DAYS = listOf("" to "Cualquier frecuencia", "2" to "2 días", "3" to "3 días", "4" to "4 días", "5" to "5 días", "6" to "6 días")

@Composable
fun RoutinesScreen(nav: NavController) {
    var goal by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    val canEdit = Session.isStaff || Session.user?.s("role") == "coach"
    val l = rememberLoader("$goal|$level|$days") {
        val q = listOf("goal" to goal, "level" to level, "days" to days).filter { it.second.isNotEmpty() }.map { "${it.first}=${it.second}" } + (if (canEdit) listOf("all=1") else emptyList())
        Net.obj("routines" + if (q.isEmpty()) "" else "?" + q.joinToString("&"))
    }
    val extras = rememberLoader { Net.obj("home/extras") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Rutinas", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            Btn("Ejercicios", size = "sm", kind = "ghost", icon = "dumbbell") { nav.navigate("ejercicios") }
        }
        Text("¿No sabes qué entrenar? Elige una rutina, síguela y cada día te diremos qué toca: ejercicios, series y repeticiones.", color = C.Mut, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(start = PadX, end = PadX, bottom = 12.dp))
        val t = extras.data?.o("routine")
        if (t != null) Column(Modifier.padding(horizontal = PadX)) {
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(shape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(C.OrangeA, C.Card))).border(1.dp, Color(0x66FF5A1F), shape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("HOY TE TOCA · ${t.s("title").uppercase()}", color = C.Orange2, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.08.em)
                Text(t.s("day"), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                val ex = t.a("exercises").objs()
                Column {
                    ex.take(4).forEach { Text("•  ${it.s("name")} · ${it.i("sets")} × ${it.s("reps")}", color = C.Mut, fontSize = 14.sp, lineHeight = 21.sp) }
                    if (ex.size > 4) Text("•  y ${ex.size - 4} más…", color = C.Mut, fontSize = 14.sp, lineHeight = 21.sp)
                }
                Btn("Ver el día completo", size = "sm") { nav.navigate("rutina/${t.i("id")}") }
            }
        }
        ChipRow(GOALS, goal) { goal = it }
        Spacer(Modifier.height(10.dp))
        ChipRow(LEVELS, level) { level = it }
        Spacer(Modifier.height(10.dp))
        ChipRow(DAYS, days) { days = it }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val items = l.data?.a("items")?.objs()
            if (items == null) Spin()
            else if (items.isEmpty()) WebEmpty("dumbbell", "No hay rutinas con esos filtros", "Prueba con otro objetivo o nivel")
            else items.forEach { RoutineRow(it, nav) }
        }
    }
}

@Composable
private fun RoutineRow(r: JSONObject, nav: NavController) {
    Card(Modifier.fillMaxWidth(), onClick = { nav.navigate("rutina/${r.i("id")}") }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.s("title"), fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.17).sp, modifier = Modifier.weight(1f))
                if (r.b("following")) Tag("Siguiendo", C.Orange)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(GOALS.firstOrNull { it.first == r.s("goal") }?.second ?: r.s("goal"), C.Orange)
                Tag(LEVELS.firstOrNull { it.first == r.s("level") }?.second ?: r.s("level"), C.Mut)
            }
            Text(r.s("description"), color = C.Mut, fontSize = 14.sp, lineHeight = 19.6.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("calendar" to "${r.i("days_per_week")} días/semana", "clock" to "~${r.i("duration_min")} min", "dumbbell" to "${r.i("exercises")} ejercicios").forEach { (ic, tx) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Ico(ic, 14.dp, C.Mut); Text(tx, color = C.Mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
fun RoutineScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { ExLib.get(); Net.obj("routines/$id") }
    var busy by remember { mutableStateOf(false) }
    var dayIdx by remember { mutableStateOf(-1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        val r0 = l.data
        ScreenHeader(r0?.s("title") ?: "Rutina", onBack = { nav.popBackStack() })
        if (r0 == null) Spin() else {
            val r = r0
            val following = r.b("following"); val personal = r.b("personal")
            val days = r.a("days").objs()
            if (dayIdx < 0) dayIdx = if (following) r.i("next_day") else 0
            val d = days.getOrNull(dayIdx)
            Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (personal) Row { Tag(r.o("assigned_by")?.let { "Asignada por " + it.s("name") } ?: "Rutina personal", C.Orange) }
                if (r.s("note").isNotBlank()) Text("💬 ${r.s("note")}", fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.OrangeA).border(1.dp, Color(0x59FF5A1F), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(GOALS.firstOrNull { it.first == r.s("goal") }?.second ?: r.s("goal"), C.Orange)
                    Tag(LEVELS.firstOrNull { it.first == r.s("level") }?.second ?: r.s("level"), C.Mut)
                }
                Text(r.s("description"), color = C.Mut, fontSize = 15.sp, lineHeight = 22.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    buildList { add("calendar" to "${r.i("days_per_week")} días/semana"); add("clock" to "~${r.i("duration_min")} min"); if (r.s("equipment").isNotBlank()) add("dumbbell" to r.s("equipment")) }.forEach { (ic, tx) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Ico(ic, 14.dp, C.Mut); Text(tx, color = C.Mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)) {
                    Btn(if (following) (if (personal) "Quitar como mi rutina activa" else "Dejar de seguir esta rutina") else (if (personal) "Usar como mi rutina" else "Seguir esta rutina"), Modifier.fillMaxWidth(), kind = if (following) "ghost" else "primary", size = if (following) "md" else "lg", loading = busy) {
                        busy = true
                        scope.launch {
                            try {
                                if (following) Net.delete("routines/$id/follow") else Net.post("routines/$id/follow")
                                toast(if (following) "Dejaste de seguir la rutina" else "¡Rutina activada! Te mostraremos qué toca cada día"); dayIdx = -1; l.load()
                            } catch (e: ApiError) { toast(e.message ?: "", true) }
                            busy = false
                        }
                    }
                    if (!personal || !r.b("can_edit")) Btn("Copiar como mi rutina y editarla", Modifier.fillMaxWidth(), kind = "ghost") {
                        scope.launch { try { val c = Net.post("routines/$id/copy"); toast("Copia creada: ya puedes editarla"); nav.navigate("rutina/${c.i("id")}") } catch (e: ApiError) { toast(e.message ?: "", true) } }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    days.forEachIndexed { i, x ->
                        val on = i == dayIdx; val next = following && i == r.i("next_day")
                        Text(x.s("name").substringBefore("·").trim() + if (next) " · hoy" else "", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = if (on) Color.White else if (next) C.Orange2 else C.Mut,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) C.Orange else C.Card2).border(1.5.dp, if (on) C.Orange else if (next) C.Orange else C.Line2, RoundedCornerShape(12.dp)).clickable { dayIdx = i }.padding(horizontal = 14.dp, vertical = 9.dp))
                    }
                }
                if (d != null) {
                    Text(d.s("name"), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                    if (d.s("focus").isNotBlank()) Text(d.s("focus"), color = C.Mut, fontSize = 13.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)) {
                        d.a("exercises").objs().forEachIndexed { n, ex ->
                            val lib = (if (ex.i("exercise_id") > 0) ExLib.byId(ex.i("exercise_id")) else null) ?: ExLib.byName(ex.s("name"))
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp))
                                    .clickable(enabled = lib != null) { nav.navigate("ejercicio/${lib!!.i("id")}") }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (lib != null) Box(Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)) { if (lib.i("images") > 0) Img(thumbUrl(lib), Modifier.fillMaxSize(), ContentScale.Fit, Color.White) }
                                else Box(Modifier.size(28.dp).clip(CircleShape).background(C.OrangeA), Alignment.Center) { Text("${n + 1}", color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(ex.s("name"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    if (ex.s("rest").isNotBlank()) Text("Descanso ${ex.s("rest")}", color = C.Mut, fontSize = 13.sp)
                                    if (ex.i("drop_sets") > 0) Text("🔻 ${ex.i("drop_sets")} drop set${if (ex.i("drop_sets") > 1) "s" else ""}" + ex.s("drop_note").let { if (it.isBlank()) "" else " · $it" }, color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 3.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x29FF5A1F)).padding(horizontal = 8.dp, vertical = 2.dp))
                                    if (ex.s("notes").isNotBlank()) Text("💬 ${ex.s("notes")}", color = C.Mut, fontSize = 13.sp, lineHeight = 17.sp)
                                    if (ex.s("tip").isNotBlank()) Text("💡 ${ex.s("tip")}", color = C.Text.copy(.85f), fontSize = 13.sp, lineHeight = 17.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${ex.i("sets")} × ${ex.s("reps")}", fontWeight = FontWeight.Black, fontSize = 17.sp)
                                    Text("series × reps", color = C.Mut, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Btn("Registrar este entrenamiento", Modifier.fillMaxWidth(), size = "lg", icon = "check") { nav.navigate("entrenos") }
                    Text("Se abre tu registro con estos ejercicios; solo agrega el peso que usaste.", color = C.Mut, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// ------------------------------------------------------------------ entrenamientos
private class SetRow(name: String = "", sets: String = "3", reps: String = "10", weight: String = "") {
    var name by mutableStateOf(name); var sets by mutableStateOf(sets); var reps by mutableStateOf(reps); var weight by mutableStateOf(weight)
}

@Composable
fun WorkoutsScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { ExLib.get(); Net.arr("workouts").objs() }
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Mis entrenos", onBack = { nav.popBackStack() }) {
            Pill("Registrar", filled = true) { adding = true }
        }
        Load(l) { ws ->
            LazyColumn(contentPadding = PaddingValues(bottom = 118.dp)) {
                items(ws.size) { i ->
                    val w = ws[i]
                    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(w.s("title"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                                    Muted(dayLabel(w.s("date")), size = 12)
                                }
                                Icon(Icons.Rounded.Close, null, tint = C.Mut2, modifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                                    scope.launch { runCatching { Net.delete("workouts/${w.i("id")}") }; l.load() }
                                }.padding(6.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            w.a("sets").objs().forEach { s ->
                                Row(Modifier.padding(vertical = 2.dp)) {
                                    Text(s.s("exercise"), modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Muted("${s.i("sets")}×${s.i("reps")}${if (s.d("weight") > 0) " · ${num(s.d("weight"))} kg" else ""}", size = 13)
                                }
                            }
                            if (w.s("notes").isNotBlank()) Muted(w.s("notes"), Modifier.padding(top = 6.dp), 13)
                        }
                    }
                }
                if (ws.isEmpty()) item { Empty("Aún no registras entrenamientos.\nToca «Registrar» para el primero.") }
            }
        }
    }
    if (adding) WorkoutForm(onClose = { adding = false }) { adding = false; l.load() }
}

@Composable
private fun WorkoutForm(onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var publish by remember { mutableStateOf(false) }
    var dayOffset by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf(SetRow()) }
    val cal = Calendar.getInstance()
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fun dateFor(off: Int): String { val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -off); return fmt.format(c.time) }
    androidx.compose.ui.window.Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(C.Bg)) {
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
            ScreenHeader("Registrar entreno", onBack = onClose)
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Título", title, { title = it }, placeholder = "Pierna, Pecho y tríceps…")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((0..6).toList()) { o -> Pill(if (o == 0) "Hoy" else if (o == 1) "Ayer" else "Hace $o d", selected = dayOffset == o) { dayOffset = o } }
                }
                rows.forEachIndexed { i, r ->
                    val sug = if (r.name.length >= 2) ExLib.items.orEmpty().filter { ExLib.norm(it.s("name")).contains(ExLib.norm(r.name)) }.take(4) else emptyList()
                    Card(pad = 12.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Field("", r.name, { r.name = it }, Modifier.weight(1f), placeholder = "Ejercicio")
                                if (rows.size > 1) Icon(Icons.Rounded.Close, null, tint = C.Mut, modifier = Modifier.padding(start = 6.dp).size(34.dp).clip(CircleShape).clickable { rows.removeAt(i) }.padding(7.dp))
                            }
                            if (sug.isNotEmpty() && sug.none { it.s("name") == r.name }) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(sug) { s -> Pill(s.s("name"), selected = false) { r.name = s.s("name") } } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Field("Series", r.sets, { r.sets = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
                                Field("Reps", r.reps, { r.reps = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
                                Field("Peso kg", r.weight, { r.weight = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal)
                            }
                        }
                    }
                }
                Ghost("+ Agregar ejercicio") { rows.add(SetRow()) }
                Field("Notas", notes, { notes = it }, singleLine = false, minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Compartir en el feed", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Switch(publish, { publish = it }, colors = SwitchDefaults.colors(checkedTrackColor = C.Orange))
                }
                MorphButton("Guardar entreno", loading = busy, enabled = rows.any { it.name.isNotBlank() }) {
                    busy = true
                    scope.launch {
                        try {
                            val arr = JSONArray()
                            rows.filter { it.name.isNotBlank() }.forEach {
                                arr.put(jsonOf("exercise" to it.name.trim(), "sets" to (it.sets.toIntOrNull() ?: 1), "reps" to (it.reps.toIntOrNull() ?: 1), "weight" to (it.weight.replace(',', '.').toDoubleOrNull() ?: 0.0)))
                            }
                            val j = Net.post("workouts", jsonOf("title" to title.trim(), "notes" to notes.trim(), "date" to dateFor(dayOffset), "sets" to arr, "publish" to publish))
                            toast(if (j.i("points") > 0) "¡Entreno guardado! +${j.i("points")} pts" else "¡Entreno guardado!")
                            onSaved()
                        } catch (e: ApiError) { toast(e.message ?: "", true) }
                        busy = false
                    }
                }
            }
        }
        Toaster()
        }
    }
}
