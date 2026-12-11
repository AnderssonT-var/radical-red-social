package club.radicalapparel.app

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
    var mine by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ejercicios")
        Load(l) { all ->
            val k = ExLib.norm(q)
            val shown = all.filter {
                (group.isEmpty() || it.s("muscle") == group) && (!mine || it.b("custom")) &&
                    (k.isEmpty() || ExLib.norm(it.s("name") + " " + it.s("equipment") + " " + GROUP_ES[it.s("muscle")]).contains(k))
            }
            Muted("${all.size} ejercicios con animación: mira cómo se hace y qué músculo trabaja.", Modifier.padding(horizontal = 20.dp), 13)
            Spacer(Modifier.height(10.dp))
            Field("", q, { q = it }, Modifier.padding(horizontal = 16.dp), placeholder = "Buscar por nombre, músculo o equipo…")
            Spacer(Modifier.height(10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Pill("Todos ${all.size}", selected = group.isEmpty() && !mine) { group = ""; mine = false } }
                if (all.any { it.b("custom") }) item { Pill("Del gimnasio", selected = mine) { mine = !mine } }
                items(GROUP_ES.entries.toList()) { (g, n) ->
                    val c = all.count { it.s("muscle") == g }
                    if (c > 0) Pill("$n $c", selected = group == g) { group = if (group == g) "" else g }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                GridCells.Fixed(2), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 118.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shown, key = { it.i("id") }) { ex ->
                    Column(
                        Modifier.clip(RoundedCornerShape(20.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(20.dp))
                            .clickable { nav.navigate("ejercicio/${ex.i("id")}") }.padding(8.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Color.White)) {
                            if (ex.i("images") > 0) Img(thumbUrl(ex), Modifier.fillMaxSize(), ContentScale.Fit, Color.White)
                            else Box(Modifier.fillMaxSize().background(C.Card2), Alignment.Center) { Text(GROUP_ES[ex.s("muscle")].orEmpty(), color = C.Mut, fontWeight = FontWeight.Bold) }
                        }
                        Text(ex.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                        Muted(listOf(GROUP_ES[ex.s("muscle")], ex.s("equipment")).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "), Modifier.padding(start = 4.dp, bottom = 2.dp), 11, 1)
                    }
                }
                if (shown.isEmpty()) item(span = { GridItemSpan(2) }) { Empty("Sin resultados. Prueba con otra palabra.") }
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
@Composable
fun RoutinesScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var goal by remember { mutableStateOf("") }
    val l = rememberLoader { Net.obj("routines") }
    val mine = rememberLoader { Net.obj("routines/mine") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Rutinas", onBack = { nav.popBackStack() })
        Load(l) { d ->
            val items = d.a("items").objs()
            val goals = items.map { it.s("goal") }.filter { it.isNotBlank() }.distinct()
            LazyColumn(contentPadding = PaddingValues(bottom = 118.dp)) {
                d.o("following")?.let { f -> item { Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), onClick = { nav.navigate("rutina/${f.i("id")}") }) { Column { Tag("SIGUES"); Text(f.s("title"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp)) } } } }
                val own = mine.data?.a("items")?.objs().orEmpty()
                if (own.isNotEmpty()) { item { Section("Mis rutinas") }; items(own) { RoutineRow(it, nav) } }
                if (goals.isNotEmpty()) item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Todas", selected = goal.isEmpty()) { goal = "" } }
                        items(goals) { g -> Pill(g.replaceFirstChar { it.uppercase() }, selected = goal == g) { goal = g } }
                    }
                }
                item { Section("Rutinas del gimnasio") }
                items(items.filter { goal.isEmpty() || it.s("goal") == goal }) { RoutineRow(it, nav) }
                if (items.isEmpty()) item { Empty("Todavía no hay rutinas publicadas.") }
            }
        }
    }
}

@Composable
private fun RoutineRow(r: JSONObject, nav: NavController) {
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), onClick = { nav.navigate("rutina/${r.i("id")}") }) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (r.s("goal").isNotBlank()) Tag(r.s("goal").uppercase())
                Tag(r.s("level").uppercase(), C.Mut)
            }
            Text(r.s("title"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
            Muted(r.s("description"), Modifier.padding(top = 4.dp), 13, 2)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Muted("${r.i("days_per_week")} días/sem", size = 12)
                Muted("${r.i("duration_min")} min", size = 12)
                Muted("${r.i("exercises")} ejercicios", size = 12)
                Spacer(Modifier.weight(1f))
                r.o("author")?.let { Av(it.s("avatar"), it.s("name"), 26.dp) }
            }
        }
    }
}

@Composable
fun RoutineScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { ExLib.get(); Net.obj("routines/$id") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Rutina", onBack = { nav.popBackStack() })
        Load(l) { r ->
            val following = r.b("following")
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { if (r.s("goal").isNotBlank()) Tag(r.s("goal").uppercase()); Tag(r.s("level").uppercase(), C.Mut) }
                    Text(r.s("title"), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
                    Muted(r.s("description"), Modifier.padding(top = 6.dp), 14)
                    Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InfoBox("Días/sem", "${r.i("days_per_week")}", Modifier.weight(1f))
                        InfoBox("Minutos", "${r.i("duration_min")}", Modifier.weight(1f))
                        InfoBox("Ejercicios", "${r.i("exercises")}", Modifier.weight(1f))
                    }
                    if (r.s("equipment").isNotBlank()) Muted("Equipo: ${r.s("equipment")}", size = 13)
                    Spacer(Modifier.height(14.dp))
                    MorphButton(if (following) "Dejar de seguir esta rutina" else "Seguir esta rutina", loading = busy, dark = following) {
                        busy = true
                        scope.launch {
                            try {
                                if (following) Net.delete("routines/$id/follow") else Net.post("routines/$id/follow")
                                toast(if (following) "Dejaste la rutina" else "¡Rutina activada! Verás qué te toca en Inicio."); l.load()
                            } catch (e: ApiError) { toast(e.message ?: "", true) }
                            busy = false
                        }
                    }
                }
                r.a("days").objs().forEachIndexed { di, d ->
                    Section("Día ${di + 1} · ${d.s("name")}")
                    if (d.s("focus").isNotBlank()) Muted(d.s("focus"), Modifier.padding(horizontal = 20.dp), 13)
                    d.a("exercises").objs().forEach { ex ->
                        val lib = (if (ex.i("exercise_id") > 0) ExLib.byId(ex.i("exercise_id")) else null) ?: ExLib.byName(ex.s("name"))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(C.Card)
                                .clickable(enabled = lib != null) { nav.navigate("ejercicio/${lib!!.i("id")}") }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)) {
                                if (lib != null && lib.i("images") > 0) Img(thumbUrl(lib), Modifier.fillMaxSize(), ContentScale.Fit, Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ex.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 18.sp)
                                Muted("${ex.i("sets")} × ${ex.s("reps")}${ex.s("rest").takeIf { it.isNotBlank() }?.let { " · descanso $it" } ?: ""}", size = 12)
                                if (ex.s("notes").isNotBlank()) Muted(ex.s("notes"), size = 12)
                            }
                        }
                    }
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
