package club.radicalapparel.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.json.JSONObject

// ------------------------------------------------------------------ ranking
private val RTABS = listOf("season" to "Temporada", "challenge" to "Reto", "strength" to "Fuerza", "streak" to "Rachas", "prs" to "PRs")
private val LIFTS = listOf("total" to "Total", "squat" to "Sentadilla", "bench" to "Banca", "deadlift" to "Peso muerto")

@Composable
fun RankingScreen(nav: NavController) {
    var tab by remember { mutableStateOf("season") }
    var gender by remember { mutableStateOf("all") }
    var wcat by remember { mutableStateOf("all") }
    var lift by remember { mutableStateOf("total") }
    val l = rememberLoader(tab, gender, wcat, lift) {
        val q = buildString {
            append("rankings/$tab?gender=$gender&wcat=${Uri.encode(wcat)}")
            if (tab == "strength") append("&lift=$lift")
        }
        Net.obj(q)
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ranking")
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RTABS) { (k, n) -> Pill(n, selected = tab == k) { tab = k } }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("all" to "Todos", "M" to "Hombres", "F" to "Mujeres")) { (k, n) -> Pill(n, selected = gender == k) { gender = k } }
            val cats = l.data?.a("categories")?.strs().orEmpty()
            items(listOf("all") + cats) { c -> Pill(if (c == "all") "Todas las categorías" else c, selected = wcat == c) { wcat = c } }
        }
        if (tab == "strength") {
            Spacer(Modifier.height(10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LIFTS) { (k, n) -> Pill(n, selected = lift == k) { lift = k } }
            }
        }
        Spacer(Modifier.height(6.dp))
        Load(l) { d ->
            val rows = d.a("rows").objs()
            val unit = d.s("unit")
            LazyColumn(contentPadding = NavPad) {
                d.o("season")?.let { s -> item { Muted("${s.s("name")} · hasta ${dayLabel(s.s("end_at"))}", Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) } }
                d.o("challenge")?.let { c -> item { Muted("Reto: ${c.s("title")}", Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) } }
                if (rows.size >= 3) item { Podium(rows.take(3), unit, nav) }
                items(if (rows.size >= 3) rows.drop(3) else rows) { r -> RankRow(r, unit, nav) }
                if (rows.isEmpty()) item { Empty("Todavía no hay resultados en esta categoría.") }
            }
        }
    }
}

@Composable
private fun Podium(top: List<JSONObject>, unit: String, nav: NavController) {
    val order = listOf(top[1], top[0], top[2])
    val heights = listOf(96.dp, 124.dp, 80.dp)
    val medals = listOf("🥈", "🥇", "🥉")
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        order.forEachIndexed { i, r ->
            Column(Modifier.weight(1f).clickable { nav.navigate("user/${r.i("id")}") }, horizontalAlignment = Alignment.CenterHorizontally) {
                Av(r.s("avatar"), r.s("name"), if (i == 1) 72.dp else 58.dp, ring = i == 1)
                Text(r.s("name").substringBefore(' '), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                Box(
                    Modifier.padding(top = 6.dp).fillMaxWidth().height(heights[i]).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(Brush.verticalGradient(if (i == 1) listOf(C.Orange, C.OrangeD) else listOf(C.Card2, C.Card))),
                    Alignment.TopCenter,
                ) {
                    Column(Modifier.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(medals[i], fontSize = 24.sp)
                        Text(num(r.d("result")), fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color.White)
                        Text(unit, fontSize = 11.sp, color = Color.White.copy(.75f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RankRow(r: JSONObject, unit: String, nav: NavController) {
    val me = r.i("id") == Session.id
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(RoundedCornerShape(18.dp))
            .background(if (me) C.OrangeA else C.Card).clickable { nav.navigate("user/${r.i("id")}") }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${r.i("position")}", fontWeight = FontWeight.Black, fontSize = 16.sp, color = if (me) C.Orange else C.Mut, modifier = Modifier.width(32.dp))
        Av(r.s("avatar"), r.s("name"), 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
            Muted(r.s("wcat").ifBlank { "@" + r.s("username") }, size = 12)
        }
        Text("${num(r.d("result"))} $unit", fontWeight = FontWeight.Black, fontSize = 16.sp)
    }
}

// ------------------------------------------------------------------ retos
@Composable
fun ChallengesScreen(nav: NavController) {
    val l = rememberLoader { Net.obj("challenges") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Retos")
        Load(l) { d ->
            LazyColumn(contentPadding = NavPad) {
                val active = d.a("active").objs(); val up = d.a("upcoming").objs(); val past = d.a("past").objs()
                if (active.isNotEmpty()) item { Section("Activos") }
                items(active) { ChallengeRow(it, nav) }
                if (up.isNotEmpty()) item { Section("Próximos") }
                items(up) { ChallengeRow(it, nav) }
                if (past.isNotEmpty()) item { Section("Anteriores") }
                items(past) { ChallengeRow(it, nav, dim = true) }
                if (active.isEmpty() && up.isEmpty() && past.isEmpty()) item { Empty("Aún no hay retos.") }
                item { Spacer(Modifier.height(4.dp)) }
                item { Ghost("Ver temporadas", Modifier.padding(horizontal = 16.dp)) { nav.navigate("ranking") } }
            }
        }
    }
}

@Composable
private fun ChallengeRow(c: JSONObject, nav: NavController, dim: Boolean = false) {
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), pad = 0.dp, onClick = { nav.navigate("reto/${c.i("id")}") }) {
        Column {
            Box {
                Img(c.s("image"), Modifier.fillMaxWidth().height(130.dp))
                Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(if (dim) .85f else .7f)))))
                Text(c.s("title"), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
            }
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (c.s("status") == "active") endsIn(c.s("end_at")) else dayLabel(c.s("start_at")), color = C.Orange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Muted("${c.s("exercise")}${if (c.d("weight") > 0) " · ${num(c.d("weight"))} kg" else ""}", size = 12)
                }
                Tag("${c.i("points")} pts")
            }
        }
    }
}

@Composable
fun ChallengeScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { Net.obj("challenges/$id") }
    var result by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var video by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { video = it }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Reto", onBack = { nav.popBackStack() })
        Load(l) { c ->
            val unit = c.s("unit")
            val active = c.s("status") == "active"
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Box(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp))) {
                    Img(c.s("image"), Modifier.fillMaxWidth().height(190.dp))
                    Box(Modifier.fillMaxWidth().height(190.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.8f)))))
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Tag(if (active) "ACTIVO · ${c.i("points")} pts" else c.s("status").uppercase())
                        Spacer(Modifier.height(6.dp))
                        Text(c.s("title"), color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBox("Termina", if (active) endsIn(c.s("end_at")).removePrefix("Termina en ") else dayLabel(c.s("end_at")), Modifier.weight(1f))
                    InfoBox("Intentos", "${c.i("attempts")}", Modifier.weight(1f))
                    InfoBox("Participan", "${c.i("participants")}", Modifier.weight(1f))
                }
                Text(c.s("description"), Modifier.padding(horizontal = 20.dp), color = C.Text, lineHeight = 21.sp)
                if (c.s("prize").isNotBlank()) Card(Modifier.padding(16.dp).fillMaxWidth()) { Column { Text("🎁 Premio", fontWeight = FontWeight.ExtraBold); Muted(c.s("prize"), Modifier.padding(top = 4.dp), 14) } }
                if (c.s("rules").isNotBlank()) Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) { Column { Text("Reglas", fontWeight = FontWeight.ExtraBold); Muted(c.s("rules"), Modifier.padding(top = 6.dp), 14) } }

                val mine = c.a("myEntries").objs()
                if (mine.isNotEmpty()) {
                    Section("Tus intentos")
                    mine.forEach { e ->
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${num(e.d("result"))} $unit", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            val st = e.s("status")
                            Tag(when (st) { "approved" -> "Validado"; "rejected" -> "Rechazado"; else -> "En revisión" }, when (st) { "approved" -> C.Green; "rejected" -> C.Red; else -> C.Amber })
                        }
                    }
                }
                if (active && c.i("attemptsLeft") > 0) {
                    Section("Registrar resultado (${c.i("attemptsLeft")} intentos)")
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Field("Resultado en $unit", result, { result = it }, keyboard = KeyboardType.Decimal)
                        Field("Nota (opcional)", note, { note = it })
                        Ghost(if (video == null) "Adjuntar video de la serie" else "✓ Video adjunto — cambiar") { picker.launch("video/*") }
                        MorphButton("Enviar resultado", loading = busy, enabled = result.toDoubleOrNull() != null) {
                            busy = true
                            scope.launch {
                                try {
                                    Net.multipart("POST", "challenges/$id/entries", mapOf("result" to result.replace(',', '.'), "note" to note), "video", video)
                                    toast("Resultado enviado. Lo validará el equipo."); result = ""; note = ""; video = null; l.load()
                                } catch (e: ApiError) { toast(e.message ?: "", true) }
                                busy = false
                            }
                        }
                    }
                } else if (active && c.i("attemptsLeft") == 0) Muted("Ya usaste todos tus intentos.", Modifier.padding(20.dp))

                val rk = c.a("ranking").objs()
                if (rk.isNotEmpty()) {
                    Section("Clasificación")
                    rk.take(15).forEach { r ->
                        Row(Modifier.fillMaxWidth().clickable { nav.navigate("user/${r.i("id")}") }.padding(horizontal = 20.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${r.i("position")}", fontWeight = FontWeight.Black, color = C.Mut, modifier = Modifier.width(30.dp))
                            Av(r.s("avatar"), r.s("name"), 36.dp); Spacer(Modifier.width(10.dp))
                            Text(r.s("name"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${num(r.d("result"))} $unit", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
        Text(label, color = C.Mut, fontSize = 11.sp)
    }
}
