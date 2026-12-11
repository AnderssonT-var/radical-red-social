package club.radicalapparel.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONObject

private val DAYS = listOf("L", "M", "X", "J", "V", "S", "D")
private val KIND = mapOf(
    "pr" to ("trophy" to "Nuevo PR"), "streak" to ("flame" to "Racha"), "challenge" to ("bolt" to "Reto"), "result" to ("trophy" to "Resultados"),
    "progress" to ("trend" to "Progreso"), "workout" to ("dumbbell" to "Entrenamiento"), "gym" to ("megaphone" to "RADICAL"),
)
private val RingBrush = Brush.sweepGradient(listOf(Color(0xFFFF7A2E), Color(0xFFFF3D00), Color(0xFFFFB347), Color(0xFFFF7A2E)))

// ======================================================================= Historias (.stories)
@Composable
fun StoriesBar(groups: List<JSONObject>, onOpen: (Int) -> Unit, onAdd: () -> Unit) {
    val me = Session.user
    val mineIdx = groups.indexOfFirst { it.b("mine") }
    LazyRow(
        contentPadding = PaddingValues(start = PadX, end = PadX, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item {
            val seen = mineIdx >= 0 && groups[mineIdx].b("seen")
            StoryItem(
                "Tu historia", me?.s("avatar"), me?.s("name").orEmpty(), gym = false,
                state = if (mineIdx < 0) "add" else if (seen) "seen" else "new", plus = true, pr = false,
            ) { if (mineIdx >= 0) onOpen(mineIdx) else onAdd() }
        }
        items(groups.size) { i ->
            val g = groups[i]
            if (g.b("mine")) return@items
            val u = g.o("user")
            val gym = u?.isGym() == true
            val label = if (gym) "RADICAL" else u?.s("name").orEmpty().substringBefore(' ')
            val pr = g.a("stories").objs().any { it.s("kind") == "pr" }
            StoryItem(label, u?.s("avatar"), u?.s("name").orEmpty(), gym, if (g.b("seen")) "seen" else "new", plus = false, pr = pr) { onOpen(i) }
        }
    }
}

@Composable
private fun StoryItem(label: String, avatar: String?, name: String, gym: Boolean, state: String, plus: Boolean, pr: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        Modifier.width(70.dp).clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.requiredSize(74.dp), Alignment.Center) {
            Box(
                Modifier.size(74.dp).drawBehind {
                    when (state) {
                        "new" -> rotate(110f) { drawCircle(RingBrush) }
                        "seen" -> drawCircle(Color(0xFF3A3A42))
                    }
                },
                Alignment.Center,
            ) {
                Box(Modifier.size(68.dp).clip(CircleShape).background(C.Bg), Alignment.Center) { Av(avatar, name, 62.dp, gym = gym) }
            }
            if (plus) Box(
                Modifier.align(Alignment.BottomEnd).offset2(2.dp, 1.dp).size(22.dp).clip(CircleShape).background(C.Orange).border(2.5.dp, C.Bg, CircleShape),
                Alignment.Center,
            ) { Ico("plus", 14.dp, Color.White, stroke = 2.6f) }
            if (pr) Box(
                Modifier.align(Alignment.TopEnd).offset2(3.dp, -2.dp).size(22.dp).clip(CircleShape).background(Color.Black).border(2.dp, C.Orange, CircleShape),
                Alignment.Center,
            ) { Ico("trophy", 11.dp, C.Orange) }
        }
        Text(label, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = C.Text, modifier = Modifier.widthIn(max = 70.dp))
    }
}

private fun Modifier.offset2(x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp) = this.then(Modifier.padding(end = x, bottom = 0.dp)).graphicsLayer { translationX = x.toPx(); translationY = -y.toPx() * -1f }

// ======================================================================= Reto de la semana (.feat-ch)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatChallenge(ch: JSONObject, nav: NavController) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(shape).border(1.dp, C.Line, shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A1208), Color(0xFF0D0D10))))
            .clickable { nav.navigate("reto/${ch.i("id")}") },
    ) {
        if (ch.s("image").isNotBlank()) Img(ch.s("image"), Modifier.matchParentSize2())
        Box(Modifier.matchParentSize2().background(Brush.horizontalGradient(0.3f to Color(0xFF0B0B0D), 1f to Color(0xE60B0B0D))))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) {
            Tag("Reto de la semana", icon = "bolt")
            Text(ch.s("title"), fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            val sub = buildString {
                append(ch.s("exercise"))
                if (ch.d("weight") > 0) append(" · ${num(ch.d("weight"))} kg")
                append(" · ").append(TYPE_NAME[ch.s("type")].orEmpty())
            }
            Text(sub, color = Color(0xFFCCCCCC), fontSize = 14.sp, lineHeight = 20.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MetaItem("clock", countdown(ch.s("end_at")))
                MetaItem("users", "${ch.i("participants")}")
                MetaItem("star", "${ch.i("points")} pts")
            }
            val top = ch.a("top").objs()
            if (top.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                top.forEach { t ->
                    Row(
                        Modifier.clip(CircleShape).background(Color(0xAA000000)).border(1.dp, Color(0x14FFFFFF), CircleShape).padding(start = 5.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text("#${t.i("position")}", fontSize = 12.sp)
                        Av(t.s("avatar"), t.s("name"), 20.dp)
                        Text(t.s("name").substringBefore(' '), fontSize = 12.sp)
                        Text(fmtResult(t.d("result"), ch.s("unit")), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Orange2)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Btn(if (ch.b("joined")) "Registrar resultado" else "Participar", size = "sm", iconEnd = "chevR") { nav.navigate("reto/${ch.i("id")}") }
        }
    }
}

private fun Modifier.matchParentSize2(): Modifier = this.then(Modifier.fillMaxSize())

@Composable
private fun MetaItem(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Ico(icon, 14.dp, C.Mut); Text(text, color = C.Mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ======================================================================= Rutina de hoy (.today-card)
@Composable
fun TodayCard(r: JSONObject?, nav: NavController) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(C.OrangeA, C.Card))).border(1.dp, Color(0x66FF5A1F), shape)
            .clickable { nav.navigate(if (r != null) "rutina/${r.i("id")}" else "rutinas") }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (r != null) {
            Text("TU RUTINA DE HOY · DÍA ${r.i("n")} DE ${r.i("total")}", color = C.Orange2, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.08.em)
            Text(r.s("day"), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            val ex = r.a("exercises").objs()
            Column {
                ex.take(3).forEach { Text("•  ${it.s("name")} · ${it.i("sets")} × ${it.s("reps")}", color = C.Mut, fontSize = 14.sp, lineHeight = 21.sp) }
                if (ex.size > 3) Text("•  y ${ex.size - 3} más…", color = C.Mut, fontSize = 14.sp, lineHeight = 21.sp)
            }
        } else {
            Text("ENTRENAMIENTOS SUGERIDOS", color = C.Orange2, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.08.em)
            Text("¿No sabes qué entrenar hoy?", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            Text("Elige una rutina con ejercicios, series y repeticiones.", color = C.Mut, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

// ======================================================================= Tu semana (.streak-card)
@Composable
fun StreakWeb(ex: JSONObject, onChange: () -> Unit) {
    val st = ex.o("streak") ?: return
    val scope = rememberCoroutineScope()
    val week = st.o("thisWeek")
    val days = week?.a("days")?.objs().orEmpty()
    val trained = week?.i("trained") ?: 0
    val goal = st.i("goal")
    val todayDone = days.firstOrNull { it.b("today") }?.b("trained") == true
    var busy by remember { mutableStateOf(false) }
    Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("TU SEMANA", color = C.Mut, fontSize = 12.5.sp)
                    Text("$trained de $goal entrenamientos${if (trained >= goal) " 🔥" else ""}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em, modifier = Modifier.padding(top = 2.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ico("flame", 20.dp, C.Orange)
                    Text("${st.i("current")}", fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp, modifier = Modifier.padding(top = 2.dp))
                    Text(if (st.i("current") == 1) "semana" else "semanas", color = C.Mut, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEachIndexed { i, d ->
                    val on = d.b("trained"); val today = d.b("today")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(DAYS.getOrElse(i) { "" }, color = if (today) C.Orange else C.Mut, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Box(
                            Modifier.widthIn(max = 38.dp).fillMaxWidth().aspectRatio(1f)
                                .then(if (on) Modifier.shadow(6.dp, CircleShape, ambientColor = Color(0x55FF5A1F), spotColor = Color(0x55FF5A1F)) else Modifier)
                                .clip(CircleShape)
                                .then(if (on) Modifier.background(C.Grad) else Modifier)
                                .then(if (on) Modifier else Modifier.border(2.dp, if (today) C.Orange else C.Line2, CircleShape))
                                .then(if (on && today) Modifier.border(2.dp, C.Orange, CircleShape) else Modifier),
                            Alignment.Center,
                        ) { if (on) Ico("check", 14.dp, Color.White, stroke = 2.6f) else Text("·", color = C.Mut2) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append("Mejor racha: "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append("${st.i("best")}") }
                        append(" sem · "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append(num(ex.o("me")?.d("points") ?: 0.0)) }; append(" pts")
                    },
                    color = C.Mut, fontSize = 13.sp, modifier = Modifier.weight(1f),
                )
                if (todayDone) Chip("Asististe hoy", icon = "check", color = C.Green)
                else Btn("+ Asistencia de hoy", size = "sm", loading = busy) {
                    busy = true
                    scope.launch {
                        try {
                            val j = Net.post("checkin", jsonOf())
                            toast(if (j.i("points") > 0) "¡Asistencia registrada! +${j.i("points")} puntos" else "Ya registraste tu asistencia hoy")
                            onChange()
                        } catch (e: ApiError) { toast(e.message ?: "", true) }
                        busy = false
                    }
                }
            }
        }
    }
}

// ======================================================================= Logros y actividad
@Composable
fun RecentBlock(list: List<JSONObject>, nav: NavController) {
    if (list.isEmpty()) return
    Column {
        BlockHead("Logros recientes", Modifier.padding(horizontal = PadX))
        LazyRow(contentPadding = PaddingValues(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list.size) { i ->
                val a = list[i]; val au = a.o("author")
                Row(
                    Modifier.width(250.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .clickable { nav.navigate("post/${a.i("id")}") }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Av(au?.s("avatar"), au?.s("name").orEmpty(), 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text(au?.s("name").orEmpty().substringBefore(' '), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Ico(KIND[a.s("kind")]?.first ?: "trophy", 13.dp, C.Mut, modifier = Modifier.padding(top = 2.dp))
                            Text(a.s("text").replace("\n", " ").take(54), color = C.Mut, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityBlock(list: List<JSONObject>, nav: NavController) {
    if (list.isEmpty()) return
    Column(Modifier.padding(horizontal = PadX)) {
        BlockHead("Actividad de tus amigos")
        ListCard {
            val l = list.take(5)
            l.forEachIndexed { i, a ->
                val u = a.o("user")
                ActRow(last = i == l.lastIndex, onClick = { nav.navigate("user/${u?.i("id")}") }) {
                    Av(u?.s("avatar"), u?.s("name").orEmpty(), 32.dp)
                    Text(
                        buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(u?.s("name").orEmpty()) }; append(" " + a.s("text")) },
                        fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    Text(ago(a.s("created_at")), color = C.Mut, fontSize = 12.5.sp)
                }
            }
        }
    }
}

// ======================================================================= Inicio
@Composable
fun HomeScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val extras = rememberLoader { Net.obj("home/extras") }
    val stories = rememberLoader { Net.arr("stories").objs() }
    val polls = rememberLoader { runCatching { Net.obj("polls") }.getOrDefault(JSONObject()) }
    val posts = remember { mutableStateListOf<JSONObject>() }
    var next by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Pair<List<JSONObject>, Int>?>(null) }

    fun more(reset: Boolean = false) {
        if (loading || (done && !reset)) return
        loading = true
        scope.launch {
            try {
                val q = if (!reset && next != null) "feed?before=" + android.net.Uri.encode(next) else "feed"
                val j = Net.obj(q)
                if (reset) posts.clear()
                posts.addAll(j.a("items").objs())
                next = if (j.isNull("next")) null else j.s("next")
                done = next == null
            } catch (_: Exception) { done = true }
            loading = false
        }
    }
    LaunchedEffect(Unit) { more(true) }

    val list = rememberLazyListState()
    val atEnd by remember { derivedStateOf { val li = list.layoutInfo; li.visibleItemsInfo.lastOrNull()?.index == li.totalItemsCount - 1 } }
    LaunchedEffect(atEnd) { if (atEnd && posts.isNotEmpty()) more() }

    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = NavPad) {
        item { stories.data?.let { st -> StoriesBar(st, { viewer = st to it }, { nav.navigate("crear") }) } }
        item { PayBanner(nav) }
        polls.data?.i("pending")?.takeIf { it > 0 }?.let { n ->
            item {
                Row(
                    Modifier.padding(horizontal = PadX).padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.OrangeA)
                        .border(1.dp, C.Orange, RoundedCornerShape(16.dp)).clickable { nav.navigate("encuestas") }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Ico("chart", 20.dp, C.Orange2)
                    Column(Modifier.weight(1f)) {
                        Text(if (n == 1) "Tienes 1 encuesta por votar" else "Tienes $n encuestas por votar", color = C.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                        Text("Toca para dar tu opinión", color = C.Mut, fontSize = 12.5.sp)
                    }
                    Ico("chevR", 18.dp, C.Orange2)
                }
            }
        }
        extras.data?.let { ex ->
            item {
                Column(Modifier.padding(horizontal = PadX, vertical = 6.dp)) {
                    ex.o("challenge")?.let { FeatChallenge(it, nav) }
                    TodayCard(ex.o("routine"), nav)
                    StreakWeb(ex) { extras.load() }
                }
            }
        }
        val feed = posts.toList()
        items(feed.take(2), key = { it.s("type") + it.i("id") }) { p -> FeedItem(p, nav) { posts.remove(p) } }
        extras.data?.let { ex ->
            item { Column { RecentBlock(ex.a("recent").objs(), nav); ActivityBlock(ex.a("activity").objs(), nav) } }
        }
        items(feed.drop(2), key = { it.s("type") + it.i("id") }) { p -> FeedItem(p, nav) { posts.remove(p) } }
        item {
            when {
                loading -> Spin()
                posts.isEmpty() && done -> WebEmpty("dumbbell", "Aún no hay publicaciones", "Sé el primero en publicar")
                done -> Text("Estás al día 💪", color = C.Mut, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp))
            }
        }
    }
    viewer?.let { (g, i) -> StoryViewer(g, i, nav) { viewer = null; stories.load() } }
}

@Composable
fun FeedItem(p: JSONObject, nav: NavController, onDeleted: () -> Unit = {}) {
    if (p.s("type") == "announcement") AnnCard(p) else PostCard(p, nav, onDeleted = onDeleted)
}

// ======================================================================= Anuncio (.post.ann)
@Composable
fun AnnCard(a: JSONObject) {
    val (label, icon) = ANN[a.s("kind")] ?: ANN.getValue("notice")
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to Color(0x0DFF5A1F), 0.4f to Color.Transparent)).bottomLine().padding(bottom = 8.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(C.Grad), Alignment.Center) { Ico(icon, 18.dp, Color.White) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Box(Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(C.Orange).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("RADICAL", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.04.em)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (a.b("pinned")) { Ico("star", 11.dp, C.Mut); Text("Fijado ·", color = C.Mut, fontSize = 12.sp) }
                    Text(ago(a.s("created_at")), color = C.Mut, fontSize = 12.sp)
                }
            }
        }
        if (a.s("image").isNotBlank()) WebMedia(a.s("image"), "image")
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
            Text(a.s("title"), fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            if (a.s("body").isNotBlank()) Text(a.s("body"), color = Color(0xFFDDDDDD), fontSize = 14.5.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
            if (a.s("event_at").isNotBlank()) Row(
                Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(C.OrangeA).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Ico("calendar", 15.dp, C.Orange2)
                Text("${dateLong(a.s("event_at"))} · ${hhmm(a.s("event_at"))}", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun WebMedia(url: String, type: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val m = media(url) ?: return
    if (type == "video") {
        Box(
            modifier.fillMaxWidth().aspectRatio(1f).background(Color.Black)
                .clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(m)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
            Alignment.Center,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(.22f)), Alignment.Center) { Ico("play", 30.dp, Color.White, fill = Color.White) }
        }
    } else {
        AsyncImage(
            model = coil.request.ImageRequest.Builder(ctx).data(m).crossfade(true).build(), contentDescription = null, contentScale = ContentScale.FillWidth,
            modifier = modifier.fillMaxWidth().heightIn(max = 640.dp).background(Color.Black),
        )
    }
}

// ======================================================================= Tarjetas destacadas (.feat)
@Composable
private fun FeatCard(p: JSONObject, nav: NavController): Boolean {
    val m = p.o("meta") ?: JSONObject()
    val kind = p.s("kind")
    val ok = kind in setOf("pr", "streak", "result", "workout") || (kind == "progress" && m.hasVal("weight"))
    if (!ok) return false
    Box(
        Modifier.fillMaxWidth().aspectRatio(1.15f).background(Color(0xFF0D0D10)).drawBehind {
            val d = size
            drawRect(Brush.radialGradient(0f to Color(0x99FF5A1F), 0.6f to Color(0x66180904), 1f to Color.Transparent, center = Offset(d.width * .25f, d.height * .15f), radius = kotlin.math.hypot(d.width * .75f, d.height * .85f)))
            val step = 26.dp.toPx(); val ang = Math.toRadians(35.0 - 90.0); val nx = Math.cos(ang).toFloat(); val ny = Math.sin(ang).toFloat()
            val diag = kotlin.math.hypot(d.width, d.height); var o = -diag
            while (o < diag) { val cx = d.width / 2 + nx * o; val cy = d.height / 2 + ny * o; drawLine(Color(0x06FFFFFF), Offset(cx + ny * diag, cy - nx * diag), Offset(cx - ny * diag, cy + nx * diag), 3.dp.toPx()); o += step }
        },
        Alignment.Center,
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            when (kind) {
                "pr" -> {
                    Ico("trophy", 40.dp, C.Orange); FeatLabel("NUEVO PR")
                    Text(m.s("exercise"), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, letterSpacing = (-0.02).em)
                    BigNum(m.s("value"), m.s("unit").ifEmpty { "kg" })
                    if (m.i("reps") > 1) FeatLabel("× ${m.i("reps")} reps", spaced = false, color = C.Text)
                }
                "streak" -> {
                    Ico("flame", 44.dp, C.Orange); FeatLabel("RACHA SEMANAL")
                    BigNum(m.s("weeks"), if (m.i("weeks") == 1) "semana" else "semanas"); FeatLabel("sin fallar", false, C.Text)
                }
                "progress" -> { Ico("trend", 40.dp, C.Orange); FeatLabel("PROGRESO"); BigNum(m.s("weight"), "kg") }
                "result" -> {
                    Ico("trophy", 38.dp, C.Orange); FeatLabel("RESULTADOS FINALES")
                    m.a("winners").objs().forEach { w ->
                        Row(
                            Modifier.widthIn(max = 340.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x88000000)).border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                                .clickable { nav.navigate("user/${w.i("id")}") }.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Av(w.s("avatar"), w.s("name"), 34.dp)
                            Column(Modifier.weight(1f)) { Text(w.s("name"), fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(w.s("label"), color = C.Mut, fontSize = 12.5.sp) }
                            Text(fmtResult(w.d("result"), m.s("unit")), color = C.Orange, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (m.i("challenge_id") > 0) Btn("Ver clasificación", kind = "ghost", size = "sm") { nav.navigate("reto/${m.i("challenge_id")}") }
                }
                "workout" -> {
                    Ico("dumbbell", 30.dp, C.Orange); FeatLabel(m.s("title").ifEmpty { "Entrenamiento" }.uppercase())
                    val sets = m.a("sets").objs()
                    Column(Modifier.fillMaxWidth()) {
                        sets.take(5).forEach { s ->
                            Row(Modifier.fillMaxWidth().bottomLine(Color(0x12FFFFFF)).padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.s("exercise"), fontSize = 14.5.sp, modifier = Modifier.weight(1f)); Spacer(Modifier.width(12.dp))
                                Text("${s.i("sets")}×${s.s("reps")}" + (if (s.d("weight") > 0) " · ${num(s.d("weight"))} kg" else ""), color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            }
                        }
                    }
                    if (sets.size > 5) FeatLabel("+${sets.size - 5} más", false, C.Text)
                    if (m.d("volume") > 0) Text(buildAnnotatedString { append("Volumen total "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append("${num(Math.round(m.d("volume")).toDouble())} kg") } }, color = C.Mut, fontSize = 13.sp)
                }
            }
        }
    }
    return true
}

@Composable
private fun FeatLabel(t: String, spaced: Boolean = true, color: Color = C.Orange2) {
    Text(t, color = color, fontSize = 11.5.sp, fontWeight = if (spaced) FontWeight.ExtraBold else FontWeight.Medium, letterSpacing = if (spaced) 0.24.em else 0.sp, textAlign = TextAlign.Center)
}

@Composable
private fun BigNum(v: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(v, fontSize = 64.sp, lineHeight = 64.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.04).em)
        Text(unit, fontSize = 22.sp, color = C.Orange, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
    }
}

// ======================================================================= Publicación (.post)
private fun hashText2(t: String) = buildAnnotatedString {
    val re = Regex("(#\\w+|@[a-z0-9_.]{3,20})")
    var last = 0
    re.findAll(t).forEach { m ->
        append(t.substring(last, m.range.first))
        withStyle(SpanStyle(color = C.Orange2, fontWeight = FontWeight.SemiBold)) { append(m.value) }
        last = m.range.last + 1
    }
    append(t.substring(last))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostCard(p: JSONObject, nav: NavController, detail: Boolean = false, onDeleted: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val a = p.o("author")
    val id = p.i("id")
    val gym = a == null || a.isGym()
    val kind = p.s("kind")
    var my by remember(id) { mutableStateOf(p.s("my_reaction")) }
    var counts by remember(id) { mutableStateOf<Map<String, Int>>(p.o("reactions")?.let { o -> o.keys().asSequence().associateWith { k -> o.optInt(k) } } ?: emptyMap()) }
    var saved by remember(id) { mutableStateOf(p.b("saved")) }
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var caption by remember(id) { mutableStateOf(p.s("text")) }
    var edited by remember(id) { mutableStateOf(p.b("edited")) }
    var noCom by remember(id) { mutableStateOf(p.b("no_comments")) }
    val pop = remember { Animatable(0f) }

    fun react(key: String) {
        val prev = my; val nxt = if (prev == key) "" else key
        my = nxt
        scope.launch {
            try {
                val r = Net.post("posts/$id/like", jsonOf("reaction" to key))
                my = r.s("reaction")
                r.o("reactions")?.let { o -> counts = o.keys().asSequence().associateWith { k -> o.optInt(k) } }
            } catch (_: Exception) { my = prev }
        }
    }

    Column(Modifier.fillMaxWidth().bottomLine().padding(bottom = 8.dp)) {
        // cabecera
        Row(Modifier.padding(start = 14.dp, top = 8.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Av(a?.s("avatar"), a?.s("name") ?: "RADICAL", 38.dp, gym = gym, modifier = Modifier.clickable(enabled = !gym) { nav.navigate("user/${a?.i("id")}") })
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a?.s("name") ?: "RADICAL", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).clickable(enabled = !gym) { nav.navigate("user/${a?.i("id")}") })
                    RoleTags(a?.s("role"), a?.b("creator") == true)
                    KIND[kind]?.let { (ic, lb) ->
                        if (kind != "gym") Row(
                            Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(C.OrangeA).padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) { Ico(ic, 12.dp, C.Orange2); Text(lb.uppercase(), color = C.Orange2, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.04.em, maxLines = 1) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (p.s("location").isNotBlank()) { Ico("pin", 11.dp, C.Mut); Text("${p.s("location")} · ", color = C.Mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)) }
                    Text(ago(p.s("created_at")), color = C.Mut, fontSize = 12.sp)
                    if (p.s("visibility") == "followers") { Text("·", color = C.Mut, fontSize = 12.sp); Ico("lock", 11.dp, C.Mut) }
                }
            }
            Box {
                IconBtn("more", iconSize = 22.dp) { menu = true }
                DropdownMenu(menu, { menu = false }, containerColor = C.Card2) {
                    DropdownMenuItem(text = { Text("Ver publicación") }, leadingIcon = { Ico("eye", 18.dp) }, onClick = { menu = false; if (!detail) nav.navigate("post/$id") })
                    DropdownMenuItem(text = { Text("Compartir") }, leadingIcon = { Ico("send", 18.dp) }, onClick = {
                        menu = false
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://radicalapparel.club/#/post/$id"), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    })
                    DropdownMenuItem(text = { Text("Copiar enlace") }, leadingIcon = { Ico("link", 18.dp) }, onClick = {
                        menu = false
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("enlace", "https://radicalapparel.club/#/post/$id"))
                        toast("Enlace copiado")
                    })
                    if (!gym && a?.i("id") == Session.id) {
                        DropdownMenuItem(text = { Text("Editar descripción") }, leadingIcon = { Ico("edit", 18.dp) }, onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text(if (noCom) "Activar comentarios" else "Desactivar comentarios") }, leadingIcon = { Ico("comment", 18.dp) }, onClick = {
                            menu = false
                            scope.launch { try { Net.put("posts/$id", jsonOf("no_comments" to !noCom)); noCom = !noCom; toast(if (noCom) "Comentarios desactivados" else "Comentarios activados") } catch (e: ApiError) { toast(e.message ?: "", true) } }
                        })
                    }
                    if (!gym && (a?.i("id") == Session.id || Session.isStaff)) DropdownMenuItem(text = { Text("Eliminar publicación", color = C.Red) }, leadingIcon = { Ico("trash", 18.dp, C.Red) }, onClick = {
                        menu = false
                        scope.launch { try { Net.delete("posts/$id"); toast("Publicación eliminada"); onDeleted() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                    })
                }
            }
        }
        // medios
        val hasMedia = p.s("media").isNotBlank()
        Box(
            Modifier.fillMaxWidth().pointerInput(id) {
                detectTapGestures(onDoubleTap = {
                    if (my.isEmpty()) react("fire")
                    scope.launch { pop.snapTo(0f); pop.animateTo(1f, tween(800)) }
                })
            },
        ) {
            if (hasMedia) WebMedia(p.s("media"), p.s("media_type")) else FeatCard(p, nav)
            val v = pop.value
            if (v > 0f && v < 1f) Box(Modifier.matchParentSize3(), Alignment.Center) {
                Text(if (hasMedia) "🔥" else "🧡", fontSize = 90.sp, modifier = Modifier.alpha(if (v < .2f) v / .2f else if (v < .8f) 1f else (1f - v) / .2f).scale(if (v < .2f) .3f + v / .2f * .85f else if (v < .4f) 1.15f - (v - .2f) / .2f * .2f else .95f + (v - .4f) * .3f))
            }
        }
        // acciones
        Row(Modifier.padding(start = 6.dp, end = 6.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onLongClick = { picker = true }) { react(my.ifEmpty { "fire" }) },
                    Alignment.Center,
                ) { if (my.isNotEmpty()) Text(RX[my] ?: "🔥", fontSize = 24.sp) else Ico("heart", 26.dp, C.Text) }
                if (picker) Popup(alignment = Alignment.TopStart, offset = androidx.compose.ui.unit.IntOffset(0, -150), onDismissRequest = { picker = false }) {
                    Row(Modifier.shadow(12.dp, CircleShape).clip(CircleShape).background(C.Card2).border(1.dp, C.Line2, CircleShape).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        RX.forEach { (k, e) -> Box(Modifier.size(42.dp).clip(CircleShape).clickable { picker = false; react(k) }, Alignment.Center) { Text(e, fontSize = 26.sp) } }
                    }
                }
            }
            IconBtn("comment", 44.dp, iconSize = 25.dp) { if (!detail) nav.navigate("post/$id") }
            IconBtn("send", 44.dp, iconSize = 24.dp) {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://radicalapparel.club/#/post/$id"), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                saved = !saved; scope.launch { runCatching { Net.post("posts/$id/save") } }; toast(if (saved) "Guardado" else "Quitado de guardados")
            }, Alignment.Center) { Ico("bookmark", 25.dp, C.Text, fill = if (saved) C.Text else null) }
        }
        // reacciones
        val total = counts.values.sum()
        Box(Modifier.padding(horizontal = 14.dp).padding(top = 2.dp)) {
            if (total == 0) Text("Sé el primero en reaccionar 🔥", color = C.Mut, fontSize = 14.sp)
            else Text(
                buildAnnotatedString {
                    append(counts.entries.sortedByDescending { it.value }.take(3).joinToString("") { RX[it.key] ?: "🔥" } + " ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$total") }
                    append(if (total == 1) " reacción" else " reacciones")
                },
                fontSize = 14.sp,
            )
        }
        if (caption.isNotBlank() && kind != "result") {
            Text(
                buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(a?.s("username") ?: "radical") }; append(" "); append(hashText2(caption)); if (edited) withStyle(SpanStyle(color = C.Mut, fontSize = 12.sp)) { append("  · editado") } },
                fontSize = 14.5.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 3.dp),
            )
        }
        val tags = p.a("tags").objs()
        if (tags.isNotEmpty()) Text(tags.joinToString(" ") { "@" + it.s("username") }, color = C.Orange2, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 3.dp))
        if (noCom) Text("Los comentarios están desactivados", color = C.Mut, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 4.dp))
        else if (!detail) Text(
            if (p.i("comments") > 0) "Ver los ${p.i("comments")} comentarios" else "Añade un comentario…",
            color = C.Mut, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 4.dp).clickable { nav.navigate("post/$id") },
        )
        Text(ago(p.s("created_at")).uppercase(), color = C.Mut2, fontSize = 11.sp, letterSpacing = 0.04.em, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 4.dp))
    }
    if (editing) {
        var t by remember { mutableStateOf(caption) }
        WebSheet("Editar descripción", { editing = false }) {
            Field("", t, { t = it }, singleLine = false, minLines = 3)
            Btn("Guardar", Modifier.fillMaxWidth(), size = "lg") {
                scope.launch { try { Net.put("posts/$id", jsonOf("text" to t.trim())); caption = t.trim(); edited = true; editing = false; toast("Descripción actualizada") } catch (e: ApiError) { toast(e.message ?: "", true) } }
            }
        }
    }
}
private fun Modifier.matchParentSize3(): Modifier = this.then(Modifier.fillMaxSize())
