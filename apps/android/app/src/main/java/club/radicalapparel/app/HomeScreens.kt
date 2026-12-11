package club.radicalapparel.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

// ------------------------------------------------------------------ inicio
@Composable
fun HomeScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val extras = rememberLoader { Net.obj("home/extras") }
    val stories = rememberLoader { Net.arr("stories").objs() }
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
                val q = if (!reset && next != null) "feed?before=" + Uri.encode(next) else "feed"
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
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp).statusPad(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("RADICAL", fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = 4.sp)
                    Text("Hola, ${Session.user?.s("name")?.substringBefore(' ').orEmpty()} 👋", color = C.Mut, fontSize = 13.sp)
                }
                RoundBtn(Icons.Rounded.Search, "Buscar") { nav.navigate("buscar") }
                Spacer(Modifier.width(6.dp))
                RoundBtn(Icons.Rounded.Send, "Mensajes", Session.messages) { nav.navigate("inbox") }
                Spacer(Modifier.width(6.dp))
                RoundBtn(Icons.Rounded.Notifications, "Avisos", Session.notifications) { nav.navigate("notifs") }
                Spacer(Modifier.width(6.dp))
                RoundBtn(Icons.Rounded.GridView, "Más") { nav.navigate("mas") }
            }
        }
        item {
            stories.data?.let { st ->
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { MyStoryAdd(nav) }
                    items(st.size) { i ->
                        val g = st[i]
                        val u = g.o("user")
                        Column(Modifier.clickable { viewer = st to i }, horizontalAlignment = Alignment.CenterHorizontally) {
                            if (g.b("seen")) Av(u?.s("avatar"), u?.s("name").orEmpty(), 66.dp, modifier = Modifier.border(2.dp, C.Line2, CircleShape))
                            else Av(u?.s("avatar"), u?.s("name").orEmpty(), 66.dp, ring = true)
                            Text(if (g.b("mine")) "Tu historia" else u?.s("name")?.substringBefore(' ').orEmpty(), fontSize = 11.sp, color = C.Mut, maxLines = 1, modifier = Modifier.width(66.dp).padding(top = 4.dp), overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        extras.data?.let { ex ->
            item { StreakCard(ex.o("streak"), ex.o("me"), nav) { extras.load() } }
            ex.o("challenge")?.let { ch -> item { ChallengeCard(ch, nav) } }
            ex.o("routine")?.let { r -> item { TodayRoutine(r, nav) } }
        }
        items(posts.size) { i ->
            PostCard(posts[i], nav, onDeleted = { posts.remove(posts[i]) })
        }
        item {
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { androidx.compose.material3.CircularProgressIndicator(color = C.Orange, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp) }
                posts.isEmpty() && done -> Empty("Aún no hay publicaciones.\nSé el primero en compartir tu entrenamiento.")
            }
        }
    }
    viewer?.let { (g, i) -> StoryViewer(g, i, nav) { viewer = null; stories.load() } }
}

@Composable
private fun MyStoryAdd(nav: NavController) {
    Column(Modifier.clickable { nav.navigate("crear") }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(66.dp).clip(CircleShape).background(C.Card2).border(1.dp, C.Line2, CircleShape), Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = C.Orange, modifier = Modifier.size(30.dp))
        }
        Text("Publicar", fontSize = 11.sp, color = C.Mut, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun StreakCard(st: JSONObject?, me: JSONObject?, nav: NavController, onChange: () -> Unit) {
    if (st == null) return
    val scope = rememberCoroutineScope()
    val days = st.o("thisWeek")?.a("days")?.objs().orEmpty()
    val todayDone = days.firstOrNull { it.b("today") }?.b("trained") == true
    var busy by remember { mutableStateOf(false) }
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), onClick = { nav.navigate("perfil") }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🔥 Racha de ${st.i("current")} ${if (st.i("current") == 1) "semana" else "semanas"}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Muted("Meta: ${st.i("goal")} días por semana · Mejor: ${st.i("best")}")
                }
                me?.let {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("#${it.i("position")}", fontWeight = FontWeight.ExtraBold, color = C.Orange, fontSize = 20.sp)
                        Muted("${it.i("points")} pts", size = 12)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val names = listOf("L", "M", "X", "J", "V", "S", "D")
                days.forEachIndexed { i, d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape)
                                .background(if (d.b("trained")) C.Orange else C.Card2)
                                .then(if (d.b("today")) Modifier.border(2.dp, C.Orange, CircleShape) else Modifier),
                            Alignment.Center,
                        ) { if (d.b("trained")) Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold) }
                        Text(names.getOrElse(i) { "" }, color = C.Mut, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (!todayDone) {
                Spacer(Modifier.height(14.dp))
                MorphButton("Hoy sí entrené", loading = busy) {
                    busy = true
                    scope.launch {
                        try {
                            val j = Net.post("checkin")
                            toast(if (j.i("points") > 0) "¡Asistencia registrada! +${j.i("points")} pts" else "¡Asistencia registrada!")
                            onChange()
                        } catch (e: ApiError) { toast(e.message ?: "", true) }
                        busy = false
                    }
                }
            }
        }
    }
}

@Composable
fun ChallengeCard(ch: JSONObject, nav: NavController) {
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), pad = 0.dp, onClick = { nav.navigate("reto/${ch.i("id")}") }) {
        Column {
            Box {
                Img(ch.s("image"), Modifier.fillMaxWidth().height(150.dp))
                Box(Modifier.fillMaxWidth().height(150.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.78f)))))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Tag("RETO ACTIVO · ${ch.i("points")} pts")
                    Spacer(Modifier.height(6.dp))
                    Text(ch.s("title"), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = Color.White)
                }
            }
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(endsIn(ch.s("end_at")), fontWeight = FontWeight.Bold, color = C.Orange, fontSize = 13.sp)
                    Muted("${ch.i("participants")} participantes · ${ch.s("prize")}", size = 12, maxLines = 1)
                }
                ch.a("top").objs().take(3).forEach { Av(it.s("avatar"), it.s("name"), 30.dp, modifier = Modifier.padding(start = 2.dp)) }
            }
        }
    }
}

@Composable
fun TodayRoutine(r: JSONObject, nav: NavController) {
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), onClick = { nav.navigate("rutina/${r.i("id")}") }) {
        Column {
            Tag("TU RUTINA DE HOY")
            Spacer(Modifier.height(8.dp))
            Text(r.s("title").ifEmpty { r.o("routine")?.s("title").orEmpty() }, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Muted(r.s("day_name").ifEmpty { "Abre la rutina para ver los ejercicios" })
        }
    }
}

// ------------------------------------------------------------------ publicación
private fun hashText(t: String) = buildAnnotatedString {
    val re = Regex("(#\\w+|@\\w+)")
    var last = 0
    re.findAll(t).forEach { m ->
        append(t.substring(last, m.range.first))
        withStyle(SpanStyle(color = C.Orange, fontWeight = FontWeight.SemiBold)) { append(m.value) }
        last = m.range.last + 1
    }
    append(t.substring(last))
}

@Composable
fun PostCard(p: JSONObject, nav: NavController, detail: Boolean = false, onDeleted: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val a = p.o("author")
    val id = p.i("id")
    var liked by remember(id) { mutableStateOf(p.b("liked")) }
    var likes by remember(id) { mutableStateOf(p.i("likes")) }
    var saved by remember(id) { mutableStateOf(p.b("saved")) }
    var menu by remember { mutableStateOf(false) }
    val kind = p.s("kind")
    val meta = p.o("meta")
    val isGym = a == null || a.i("id") == 0

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Av(a?.s("avatar"), a?.s("name") ?: "RADICAL", 42.dp, modifier = Modifier.clickable(enabled = !isGym) { nav.navigate("user/${a?.i("id")}") })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(a?.s("name") ?: "RADICAL", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Muted(listOfNotNull("@" + (a?.s("username") ?: "radical"), ago(p.s("created_at")), p.s("location").ifBlank { null }).joinToString(" · "), size = 12, maxLines = 1)
            }
            if (!isGym && (a?.i("id") == Session.id || Session.isStaff)) {
                Box {
                    Icon(Icons.Rounded.MoreHoriz, null, tint = C.Mut, modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(6.dp))
                    androidx.compose.material3.DropdownMenu(menu, { menu = false }, containerColor = C.Card2) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Eliminar", color = C.Red) }, onClick = {
                            menu = false
                            scope.launch { try { Net.delete("posts/$id"); toast("Publicación eliminada"); onDeleted() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                        })
                    }
                }
            }
        }
        if (kind != "post") KindBanner(kind, meta)
        val text = p.s("text")
        if (text.isNotBlank()) Text(hashText(text), Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clickable(enabled = !detail) { nav.navigate("post/$id") }, fontSize = 15.sp, lineHeight = 21.sp)
        val m = media(p.s("media"))
        if (m != null) {
            if (p.s("media_type") == "video") {
                Box(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(Color.Black)
                        .clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    Alignment.Center,
                ) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(.22f)), Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp)) }
                    Text("Ver video", color = Color.White.copy(.8f), modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp), fontSize = 12.sp)
                }
            } else {
                Img(p.s("media"), Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).clickable(enabled = !detail) { nav.navigate("post/$id") })
            }
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(CircleShape).clickable {
                    liked = !liked; likes += if (liked) 1 else -1
                    scope.launch { runCatching { Net.post("posts/$id/like", jsonOf("reaction" to "fire")) } }
                }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, tint = if (liked) C.Orange else C.Text, modifier = Modifier.size(24.dp))
                Text("  $likes", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Row(Modifier.clip(CircleShape).clickable { nav.navigate("post/$id") }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(23.dp))
                Text("  ${p.i("comments")}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            Icon(
                if (saved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder, null, tint = if (saved) C.Orange else C.Text,
                modifier = Modifier.clip(CircleShape).clickable {
                    saved = !saved
                    scope.launch { runCatching { Net.post("posts/$id/save") } }
                }.padding(8.dp).size(24.dp),
            )
        }
    }
}

@Composable
private fun KindBanner(kind: String, meta: JSONObject?) {
    val (label, line) = when (kind) {
        "pr" -> "🏆 NUEVO PR" to "${meta?.s("exercise").orEmpty()} · ${num(meta?.d("value") ?: 0.0)} ${meta?.s("unit").orEmpty()}" + (meta?.i("reps")?.takeIf { it > 1 }?.let { " x$it" } ?: "")
        "streak" -> "🔥 RACHA" to "${meta?.i("weeks") ?: meta?.i("current") ?: 0} semanas seguidas"
        "progress" -> "📈 PROGRESO" to (meta?.d("weight")?.takeIf { it > 0 }?.let { "${num(it)} kg" } ?: "Nueva medición")
        "result" -> "🏁 RESULTADOS" to ""
        "badge" -> "🎖 INSIGNIA" to meta?.s("name").orEmpty()
        else -> kind.uppercase() to ""
    }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(C.OrangeA).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Orange, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        if (line.isNotBlank()) Text("  ·  $line", fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
    if (kind == "result" && meta != null) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            meta.a("winners").objs().forEach { w ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Av(w.s("avatar"), w.s("name"), 28.dp); Spacer(Modifier.width(8.dp))
                    Text("🥇 ${w.s("name")}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Muted("${w.s("label")} · ${num(w.d("result"))} ${meta.s("unit")}")
                }
            }
        }
    }
}

// ------------------------------------------------------------------ historias
@Composable
fun StoryViewer(groups: List<JSONObject>, start: Int, nav: NavController, onClose: () -> Unit) {
    var gi by remember { mutableStateOf(start) }
    var si by remember { mutableStateOf(0) }
    val g = groups.getOrNull(gi) ?: run { onClose(); return }
    val items = g.a("stories").objs()
    val s = items.getOrNull(si) ?: run { onClose(); return }
    val user = g.o("user")
    var progress by remember(gi, si) { mutableStateOf(0f) }
    val scope = rememberCoroutineScope()

    fun advance() {
        if (si < items.size - 1) si++ else if (gi < groups.size - 1) { gi++; si = 0 } else onClose()
    }
    fun back() { if (si > 0) si-- else if (gi > 0) { gi--; si = 0 } }

    LaunchedEffect(gi, si) {
        if (!s.b("mine") && s.i("id") > 0) runCatching { Net.post("stories/${s.i("id")}/view") }
        val total = 5000L; val step = 50L; var t = 0L
        while (t < total) { delay(step); t += step; progress = t / total.toFloat() }
        advance()
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val card = s.o("card")
            if (s.s("media_type") == "card" && card != null) {
                Box(Modifier.fillMaxSize().background(C.Grad), Alignment.Center) {
                    Column(Modifier.padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.s("caption").uppercase(), color = Color.White.copy(.85f), fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp, fontSize = 13.sp)
                        Spacer(Modifier.height(14.dp))
                        Text(card.s("title"), color = Color.White, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 34.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text(card.s("body"), color = Color.White.copy(.9f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            } else Img(s.s("media"), Modifier.fillMaxSize(), ContentScale.Fit, Color.Black)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { back() })
                Box(Modifier.weight(2f).fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { advance() })
            }
            Column(Modifier.fillMaxWidth().padding(top = 36.dp, start = 12.dp, end = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.forEachIndexed { i, _ ->
                        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(.3f))) {
                            Box(Modifier.fillMaxWidth(if (i < si) 1f else if (i == si) progress else 0f).height(3.dp).background(Color.White))
                        }
                    }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Av(user?.s("avatar"), user?.s("name").orEmpty(), 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user?.s("name").orEmpty(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(ago(s.s("created_at")), color = Color.White.copy(.7f), fontSize = 11.sp)
                    }
                    Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
                }
            }
            if (s.s("caption").isNotBlank() && s.s("media_type") != "card") {
                Text(s.s("caption"), color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp).background(Color.Black.copy(.45f), RoundedCornerShape(14.dp)).padding(12.dp), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ------------------------------------------------------------------ detalle y comentarios
@Composable
fun PostScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val post = rememberLoader(id) { Net.obj("posts/$id") }
    val comments = rememberLoader(id) { Net.arr("posts/$id/comments").objs() }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Publicación", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f)) {
            item { Load(post, Modifier.fillMaxWidth().height(200.dp)) { PostCard(it, nav, detail = true, onDeleted = { nav.popBackStack() }) } }
            comments.data?.let { cs ->
                item { Section("Comentarios (${cs.size})") }
                items(cs.size) { i ->
                    val c = cs[i]
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Av(c.s("avatar"), c.s("name"), 36.dp, modifier = Modifier.clickable { nav.navigate("user/${c.i("user_id")}") })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row { Text(c.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp); Muted("  ${ago(c.s("created_at"))}", size = 12) }
                            Text(hashText(c.s("text")), fontSize = 14.sp, lineHeight = 20.sp)
                        }
                        if (c.i("user_id") == Session.id || Session.isStaff) {
                            Icon(Icons.Rounded.Close, null, tint = C.Mut2, modifier = Modifier.size(30.dp).clip(CircleShape).clickable {
                                scope.launch { runCatching { Net.delete("comments/${c.i("id")}") }; comments.load() }
                            }.padding(6.dp))
                        }
                    }
                }
                if (cs.isEmpty()) item { Empty("Sé el primero en comentar.") }
            }
        }
        Row(Modifier.padding(12.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Field("", text, { text = it }, Modifier.weight(1f), placeholder = "Escribe un comentario…", ime = ImeAction.Send, onDone = {})
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(if (text.isBlank()) C.Card2 else C.Orange).clickable(enabled = text.isNotBlank() && !busy) {
                    busy = true
                    scope.launch {
                        try { Net.post("posts/$id/comments", jsonOf("text" to text.trim())); text = ""; comments.load() } catch (e: ApiError) { toast(e.message ?: "", true) }
                        busy = false
                    }
                },
                Alignment.Center,
            ) { Icon(Icons.Rounded.Send, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
        }
    }
}

@Composable
fun NewsScreen(nav: NavController) {
    val l = rememberLoader { Net.obj("feed?scope=news").a("items").objs() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Noticias del gimnasio", onBack = { nav.popBackStack() })
        Load(l) { items ->
            LazyColumn(contentPadding = NavPad) {
                items(items.size) { i ->
                    val it = items[i]
                    if (it.s("type") == "announcement") {
                        Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), pad = 0.dp) {
                            Column {
                                if (it.s("image").isNotBlank()) Img(it.s("image"), Modifier.fillMaxWidth().height(160.dp))
                                Column(Modifier.padding(16.dp)) {
                                    Tag(it.s("kind").uppercase())
                                    Spacer(Modifier.height(8.dp))
                                    Text(it.s("title"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(it.s("body"), color = C.Mut, lineHeight = 20.sp)
                                    Muted(dayLabel(it.s("created_at")), Modifier.padding(top = 8.dp), size = 12)
                                }
                            }
                        }
                    } else PostCard(it, nav)
                }
                if (items.isEmpty()) item { Empty("Sin noticias por ahora.") }
            }
        }
    }
}

// ------------------------------------------------------------------ búsqueda y guardados
@Composable
fun SearchScreen(nav: NavController) {
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { res = emptyList(); return@LaunchedEffect }
        delay(300)
        res = runCatching { Net.arr("users?q=" + Uri.encode(q.trim())).objs() }.getOrDefault(emptyList())
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Buscar", onBack = { nav.popBackStack() })
        Field("", q, { q = it }, Modifier.padding(horizontal = 16.dp), placeholder = "Nombre o @usuario")
        LazyColumn(contentPadding = NavPad) {
            items(res.size) { i ->
                val u = res[i]
                UserRow(u) { nav.navigate("user/${u.i("id")}") }
            }
            if (q.length >= 2 && res.isEmpty()) item { Empty("No encontramos a nadie con ese nombre.") }
        }
    }
}

@Composable
fun UserRow(u: JSONObject, sub: String? = null, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Av(u.s("avatar"), u.s("name"), 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(u.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Muted(sub ?: ("@" + u.s("username") + (u.s("wcat").takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")), size = 12)
        }
        trailing()
    }
}

@Composable
fun SavedScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("saved").objs() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Guardados", onBack = { nav.popBackStack() })
        Load(l) { items ->
            LazyColumn(contentPadding = NavPad) {
                items(items.size) { PostCard(items[it], nav) }
                if (items.isEmpty()) item { Empty("Guarda publicaciones con el marcador y aparecerán aquí.") }
            }
        }
    }
}
