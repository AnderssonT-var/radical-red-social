package club.radicalapparel.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val MEDAL = listOf("🥇", "🥈", "🥉")

// ======================================================================= filas de ranking (rankRows)
@Composable
fun RankRows(rows: List<JSONObject>, unit: String, nav: NavController, extra: ((JSONObject) -> String)? = null, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) { WebEmpty("trophy", "Todavía no hay resultados", "Sé el primero en aparecer aquí"); return }
    Column(modifier) {
        if (rows.size >= 3) {
            val top = rows.take(3)
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
                listOf(1, 0, 2).forEach { i ->
                    val r = top[i]
                    Column(Modifier.weight(1f).widthIn(max = 120.dp).clickable { nav.navigate("user/${r.i("id")}") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(MEDAL[i], fontSize = 22.sp)
                        val sz = if (i == 0) 74.dp else 58.dp
                        Box(if (i == 0) Modifier.shadow(14.dp, CircleShape, ambientColor = Color(0x66FF5A1F), spotColor = Color(0x66FF5A1F)).border(3.dp, C.Orange, CircleShape) else Modifier) { Av(r.s("avatar"), r.s("name"), sz) }
                        Text(r.s("name").substringBefore(' '), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fmtResult(r.d("result"), unit), color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        Box(
                            Modifier.padding(top = 4.dp).fillMaxWidth().height(listOf(92.dp, 68.dp, 52.dp)[i]).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                                .background(when (i) {
                                    0 -> C.Grad
                                    1 -> Brush.verticalGradient(listOf(Color(0xFF5A5A66), Color(0xFF26262C)))
                                    else -> Brush.verticalGradient(listOf(Color(0xFF8A4A2A), Color(0xFF2B1A10)))
                                }),
                        )
                    }
                }
            }
        }
        val rest = if (rows.size >= 3) rows.drop(3) else rows
        if (rest.isNotEmpty()) ListCard {
            rest.forEachIndexed { idx, r ->
                val me = r.i("id") == Session.id
                val pos = r.i("position")
                Row(
                    Modifier.fillMaxWidth().then(if (me) Modifier.background(C.OrangeA) else Modifier).then(if (idx == rest.lastIndex) Modifier else Modifier.bottomLine())
                        .clickable { nav.navigate("user/${r.i("id")}") }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(if (pos in 1..3) MEDAL[pos - 1] else "$pos", color = C.Mut, fontWeight = FontWeight.ExtraBold, fontSize = if (pos in 1..3) 22.sp else 16.sp, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                    Av(r.s("avatar"), r.s("name"), 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(r.s("name"), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("@${r.s("username")}" + (if (r.s("wcat").isNotBlank()) " · ${r.s("wcat")}" else "") + (extra?.invoke(r)?.let { " · $it" } ?: ""), color = C.Mut, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(fmtResult(r.d("result"), unit), color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (r.d("pending") > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Ico("clock", 10.dp, C.Amber); Text("${fmtResult(r.d("pending"), unit)} pendiente", color = C.Amber, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// ======================================================================= Ranking
private val RTABS = listOf("challenge" to "Reto semanal", "season" to "Temporada", "streak" to "Racha", "strength" to "Fuerza", "prs" to "PRs")
private val LIFTS = listOf("total" to "Total", "squat" to "Sentadilla", "bench" to "Banca", "deadlift" to "Peso muerto")
private var rkTab = "challenge"; private var rkGender = "all"; private var rkCat = "all"; private var rkLift = "total"

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RankingScreen(nav: NavController) {
    var tab by remember { mutableStateOf(rkTab) }
    var gender by remember { mutableStateOf(rkGender) }
    var wcat by remember { mutableStateOf(rkCat) }
    var lift by remember { mutableStateOf(rkLift) }
    rkTab = tab; rkGender = gender; rkCat = wcat; rkLift = lift
    val l = rememberLoader(tab, gender, wcat, lift) { Net.obj("rankings/$tab?gender=$gender&wcat=${Uri.encode(wcat)}&lift=$lift") }
    LaunchedEffect(tab, gender, wcat, lift) { while (true) { delay(20_000); l.loadQuiet() } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
            ScreenHeader("Ranking")
            WebTabs(RTABS, tab) { tab = it }
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = PadX).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Seg(listOf("all" to "General", "M" to "Hombres", "F" to "Mujeres"), gender) { gender = it }
                val cats = l.data?.a("categories")?.strs().orEmpty()
                if (cats.isNotEmpty()) SelectBox(wcat, listOf("all" to "Todas las categorías") + cats.map { it to it }) { wcat = it }
            }
            if (tab == "strength") ChipRow(LIFTS, lift, Modifier.padding(top = 10.dp)) { lift = it }
            Box(Modifier.padding(horizontal = PadX).padding(top = 6.dp)) {
                val d = l.data
                if (d == null) Spin() else RankingBody(d, tab, lift, nav)
            }
        }
        val mine = l.data?.a("rows")?.objs()?.firstOrNull { it.i("id") == Session.id }
        if (mine != null) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 92.dp).fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x55FF5A1F), spotColor = Color(0x55FF5A1F)).clip(RoundedCornerShape(16.dp)).background(C.Grad).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Tu posición", fontWeight = FontWeight.Bold)
            Text("#${mine.i("position")}", fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(fmtResult(mine.d("result"), l.data?.s("unit")), fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RankingBody(d: JSONObject, tab: String, lift: String, nav: NavController) {
    val unit = d.s("unit")
    Column {
        if (tab == "challenge") d.o("challenge")?.let { c ->
            val st = c.s("status")
            RkHead(if (st == "active") "RETO EN CURSO" else if (st == "ended") "RETO FINALIZADO" else "PRÓXIMO RETO", c.s("title"),
                c.s("exercise") + (if (c.d("weight") > 0) " · ${num(c.d("weight"))} kg" else "") + " · " + (if (st == "active") "termina en ${countdown(c.s("end_at"))}" else TYPE_NAME[c.s("type")].orEmpty()), c.s("image")) { nav.navigate("reto/${c.i("id")}") }
            if (st == "active") LiveLine("Clasificación en tiempo real · solo resultados validados")
        }
        if (tab == "season") {
            val s = d.o("season")
            if (s != null) RkHead("TEMPORADA ACTUAL", s.s("name"), "${dayLabel(s.s("start_at"))} → ${dayLabel(s.s("end_at"))} · puntos RADICAL", null) { nav.navigate("temporadas") }
            else WebEmpty("trophy", "No hay temporada activa")
        }
        if (tab == "streak") Text("Semanas consecutivas cumpliendo tu meta de entrenamientos.", color = C.Mut, fontSize = 13.5.sp, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        if (tab == "prs") Text("Cantidad de récords personales validados.", color = C.Mut, fontSize = 13.5.sp, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        val extra: ((JSONObject) -> String)? = when {
            tab == "streak" -> { r -> "mejor ${r.i("best")} sem" }
            tab == "strength" && lift == "total" -> { r -> "S ${num(r.d("squat"))} · B ${num(r.d("bench"))} · P ${num(r.d("deadlift"))}" }
            else -> null
        }
        RankRows(d.a("rows").objs(), unit, nav, extra)
    }
}

@Composable
fun LiveLine(text: String) {
    Row(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        val a = androidx.compose.animation.core.rememberInfiniteTransition(label = "live").animateFloat(1f, .25f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
        Box(Modifier.size(8.dp).clip(CircleShape).background(C.Green.copy(alpha = a.value)))
        Text(text, color = C.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RkHead(kicker: String, title: String, sub: String, image: String?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.padding(top = 6.dp, bottom = 10.dp).fillMaxWidth().clip(shape).border(1.dp, C.Line, shape).background(Brush.linearGradient(listOf(Color(0xFF3A1608), Color(0xFF0D0D10)))).clickable(onClick = onClick)) {
        if (!image.isNullOrBlank()) Img(image, Modifier.matchSize())
        Box(Modifier.matchSize().background(Brush.horizontalGradient(0.25f to Color(0xF50B0B0D), 1f to Color(0x880B0B0D))))
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(kicker, color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.12.em)
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em, modifier = Modifier.padding(vertical = 2.dp))
                Text(sub, color = Color(0xFFCCCCCC), fontSize = 13.sp, lineHeight = 18.sp)
            }
            Ico("chevR", 22.dp, C.Text)
        }
    }
}
private fun Modifier.matchSize(): Modifier = this.then(Modifier.fillMaxSize())

// ======================================================================= Retos
@Composable
private fun ChCard(c: JSONObject, nav: NavController) {
    val st = c.s("status")
    Card(Modifier.padding(bottom = 14.dp).fillMaxWidth(), pad = 0.dp, onClick = { nav.navigate("reto/${c.i("id")}") }) {
        Column {
            Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.linearGradient(listOf(Color(0xFF3A1608), Color(0xFF17171B))))) {
                if (c.s("image").isNotBlank()) Img(c.s("image"), Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to C.Card)))
                if (c.b("featured")) Tag("Destacado", modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
                Tag(if (st == "active") "Activo" else if (st == "upcoming") "Próximo" else "Finalizado", if (st == "active") C.Green else if (st == "upcoming") C.Amber else C.Mut,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
                Text(c.s("title"), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
                Text(c.s("exercise") + (if (c.d("weight") > 0) " · ${num(c.d("weight"))} kg" else "") + " · " + TYPE_NAME[c.s("type")].orEmpty(), color = C.Mut, fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MetaI("clock", if (st == "upcoming") "Empieza ${dayLabel(c.s("start_at"))}" else if (st == "active") countdown(c.s("end_at")) else dayLabel(c.s("end_at")))
                    MetaI("users", "${c.i("participants")}"); MetaI("star", "${c.i("points")} pts")
                    if (c.b("joined")) MetaI("check", "Inscrito", C.Orange)
                }
            }
        }
    }
}
@Composable
private fun MetaI(icon: String, text: String, color: Color = C.Mut) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Ico(icon, 14.dp, color); Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun ChallengesScreen(nav: NavController) {
    val l = rememberLoader { Net.obj("challenges") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Retos", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            if (Session.isStaff) Btn("Crear reto", size = "sm", icon = "plus") { nav.navigate("admin") }
        }
        Column(Modifier.padding(horizontal = PadX)) {
            val d = l.data
            if (d == null) Spin() else {
                val active = d.a("active").objs(); val up = d.a("upcoming").objs(); val past = d.a("past").objs()
                BlockHead("En curso")
                if (active.isEmpty()) WebEmpty("bolt", "No hay retos activos", "Pronto habrá uno nuevo") else active.forEach { ChCard(it, nav) }
                if (up.isNotEmpty()) { BlockHead("Próximos"); up.forEach { ChCard(it, nav) } }
                if (past.isNotEmpty()) { BlockHead("Anteriores"); past.forEach { ChCard(it, nav) } }
            }
        }
    }
}

// ======================================================================= Detalle del reto
@Composable
private fun StatusChip(s: String, note: String = "") = when (s) {
    "pending" -> Chip("Pendiente de validación", icon = "clock", color = C.Amber)
    "approved" -> Chip("Aprobado", icon = "check", color = C.Green)
    else -> Chip("Rechazado" + (if (note.isNotBlank()) ": $note" else ""), icon = "x", color = C.Red)
}

@Composable
fun ChallengeScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { Net.obj("challenges/$id") }
    var filter by remember { mutableStateOf("all") }
    var sheet by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var video by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { video = it }
    LaunchedEffect(id) { while (true) { delay(12_000); l.loadQuiet() } }

    val c = l.data
    if (c == null) { Box(Modifier.fillMaxSize(), Alignment.Center) { Spin() }; return }
    val unit = c.s("unit"); val st = c.s("status"); val live = st == "active"
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
            // héroe
            Box(Modifier.fillMaxWidth().height(270.dp).background(Brush.linearGradient(listOf(Color(0xFF4A1C08), Color(0xFF0B0B0D))))) {
                if (c.s("image").isNotBlank()) Img(c.s("image"), Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x330B0B0D), 0.38f to Color(0xCC0B0B0D), 0.66f to Color(0xFF0B0B0D))))
                Box(Modifier.align(Alignment.TopStart).padding(10.dp).size(42.dp).clip(CircleShape).background(Color(0xAA000000)).clickable { nav.popBackStack() }, Alignment.Center) { Ico("back", 24.dp, Color.White) }
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tag(if (live) "En curso · ${countdown(c.s("end_at"))}" else if (st == "upcoming") "Próximo" else "Finalizado", if (live) C.Green else if (st == "upcoming") C.Amber else C.Mut)
                    Text(c.s("title"), fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
                }
            }
            Column(Modifier.padding(horizontal = PadX)) {
                val kv = buildList {
                    if (c.s("exercise").isNotBlank()) add(Triple("dumbbell", "Ejercicio", c.s("exercise")))
                    if (c.d("weight") > 0) add(Triple("bolt", "Peso obligatorio", "${num(c.d("weight"))} kg"))
                    add(Triple("trend", "Tipo", TYPE_NAME[c.s("type")].orEmpty())); add(Triple("check", "Intentos", "${c.i("attempts")}"))
                    add(Triple("star", "Puntos", "${c.i("points")}")); add(Triple("users", "Participantes", "${c.i("participants")}"))
                    add(Triple("calendar", "Inicio", dayLabel(c.s("start_at")) + " " + hhmm(c.s("start_at")))); add(Triple("calendar", "Fin", dayLabel(c.s("end_at")) + " " + hhmm(c.s("end_at"))))
                }
                Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    kv.chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.forEach { (i, a, b) -> Kv(i, a, b, Modifier.weight(1f)) }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
                }
                if (c.s("prize").isNotBlank()) Row(
                    Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(C.OrangeA, Color.Transparent))).border(1.dp, Color(0x44FF5A1F), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Ico("trophy", 22.dp, C.Orange)
                    Column { Text("PREMIO", color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.14.em); Text(c.s("prize"), fontWeight = FontWeight.Bold) }
                }
                if (c.s("description").isNotBlank()) Text(c.s("description"), color = Color(0xFFDDDDDD), fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(bottom = 14.dp))
                if (c.s("video").isNotBlank()) Box(Modifier.padding(bottom = 14.dp).clip(RoundedCornerShape(16.dp))) { WebMedia(c.s("video"), "video") }
                if (c.s("rules").isNotBlank()) Column(Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Reglas", fontWeight = FontWeight.ExtraBold)
                    Text(c.s("rules"), color = Color(0xFFCCCCCC), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Box(Modifier.padding(vertical = 14.dp)) {
                    when {
                        st == "ended" -> NoteBox("Este reto ya finalizó.")
                        st == "upcoming" -> NoteBox("Empieza el ${dateLong(c.s("start_at"))}.")
                        !c.b("joined") -> Btn("Participar en el reto", Modifier.fillMaxWidth(), size = "lg") {
                            scope.launch { try { val r = Net.post("challenges/$id/join", jsonOf()); toast(if (r.i("points") > 0) "¡Estás dentro! +${r.i("points")} puntos" else "¡Estás dentro!"); l.load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                        }
                        c.i("attemptsLeft") > 0 -> Btn("Registrar resultado (${c.i("attemptsLeft")} ${if (c.i("attemptsLeft") == 1) "intento" else "intentos"})", Modifier.fillMaxWidth(), size = "lg", icon = "plus") { sheet = true }
                        else -> NoteBox("Usaste todos tus intentos.")
                    }
                }
                val mine = c.a("myEntries").objs()
                if (mine.isNotEmpty()) {
                    BlockHead("Tus resultados")
                    ListCard {
                        mine.forEachIndexed { i, e ->
                            Row(Modifier.fillMaxWidth().then(if (i == mine.lastIndex) Modifier else Modifier.bottomLine()).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtResult(e.d("result"), unit), fontWeight = FontWeight.Bold)
                                    Text(ago(e.s("created_at")) + (if (e.s("video").isNotBlank()) " · con video" else "") + (if (e.s("note").isNotBlank()) " · " + e.s("note") else ""), color = C.Mut, fontSize = 12.5.sp)
                                }
                                StatusChip(e.s("status"), e.s("review_note"))
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Clasificación", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    if (live) LiveLine("en vivo")
                }
                if (c.s("type") == "team" && c.a("teams").length() > 0) ListCard {
                    val ts = c.a("teams").objs()
                    ts.forEachIndexed { i, t -> ActRow(last = i == ts.lastIndex) {
                        Text("${t.i("position")}", color = C.Mut, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(20.dp), textAlign = TextAlign.Center)
                        Text("Equipo ${t.s("team")}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${num(t.d("result"))} $unit", color = C.Orange, fontWeight = FontWeight.Bold)
                    } }
                }
                if (c.s("classification") != "general") {
                    val opts = if (c.s("classification") == "weight") c.a("categories").strs().map { it to it } else listOf("M" to "Hombres", "F" to "Mujeres")
                    ChipRow(listOf("all" to "General") + opts, filter, Modifier.padding(vertical = 10.dp), pad = 0.dp) { filter = it }
                }
                var rows = c.a("ranking").objs()
                if (filter == "M" || filter == "F") rows = rows.filter { it.s("gender") == filter } else if (filter != "all") rows = rows.filter { it.s("wcat") == filter }
                val ranked = rows.mapIndexed { i, r -> JSONObject(r.toString()).put("position", i + 1) }
                RankRows(ranked, unit, nav)
            }
        }
    }
    if (sheet) WebSheet("Registrar resultado", { sheet = false }) {
        Text("${c.s("title")} · ${c.i("attemptsLeft")} ${if (c.i("attemptsLeft") == 1) "intento disponible" else "intentos disponibles"}", color = C.Mut)
        Field("Resultado (${if (unit == "s") "segundos" else unit})", result, { result = it }, keyboard = KeyboardType.Decimal, placeholder = "Ej. 24")
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, C.Line2, RoundedCornerShape(14.dp)).clickable { picker.launch("video/*") }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) { Ico("video", 20.dp, C.Mut); Text(if (video == null) "Subir video como evidencia" else "✓ Video adjunto — cambiar", color = C.Mut, fontWeight = FontWeight.SemiBold) }
        Field("Nota (opcional)", note, { note = it }, placeholder = "Ej. segundo intento")
        Text(buildAnnotatedString { append("Tu resultado quedará "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append("pendiente de validación") }; append(" hasta que un administrador revise el video.") }, color = C.Mut, fontSize = 12.5.sp)
        Btn("Enviar resultado", Modifier.fillMaxWidth(), size = "lg", loading = busy, enabled = result.replace(',', '.').toDoubleOrNull() != null) {
            busy = true
            scope.launch {
                try {
                    Net.multipart("POST", "challenges/$id/entries", mapOf("result" to result.replace(',', '.'), "note" to note), "video", video)
                    toast("Resultado enviado: pendiente de validación"); result = ""; note = ""; video = null; sheet = false; l.load()
                } catch (e: ApiError) { toast(e.message ?: "", true) }
                busy = false
            }
        }
    }
}

@Composable
fun NoteBox(text: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(text, color = C.Mut, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Caja de dato centrada (se usa en el panel de administración). */
@Composable
fun InfoBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
        Text(label, color = C.Mut, fontSize = 11.sp)
    }
}
