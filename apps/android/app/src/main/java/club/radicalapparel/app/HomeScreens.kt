package club.radicalapparel.app

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var replyTo by remember { mutableStateOf<JSONObject?>(null) }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Publicación", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f)) {
            item { Load(post, Modifier.fillMaxWidth().height(200.dp)) { PostCard(it, nav, detail = true, onDeleted = { nav.popBackStack() }) } }
            comments.data?.let { cs ->
                item { Section("Comentarios (${cs.size})") }
                items(cs.size) { i ->
                    val c = cs[i]
                    val reply = c.i("parent_id") > 0
                    val cid = c.i("id")
                    var liked by remember(cid, c.b("liked")) { mutableStateOf(c.b("liked")) }
                    var likes by remember(cid, c.i("likes")) { mutableStateOf(c.i("likes")) }
                    val mine = c.i("user_id") == Session.id
                    val owner = post.data?.o("author")?.i("id") == Session.id
                    Row(Modifier.padding(start = if (reply) 58.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
                        Av(c.s("avatar"), c.s("name"), if (reply) 28.dp else 36.dp, modifier = Modifier.clickable { nav.navigate("user/${c.i("user_id")}") })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            if (c.i("pinned") > 0) Text("📌 Fijado", color = C.Mut, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row { Text(c.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp); Muted("  ${ago(c.s("created_at"))}", size = 12) }
                            Text(hashText(c.s("text")), fontSize = 14.sp, lineHeight = 20.sp)
                            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (likes > 0) Text("$likes me gusta", color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                if (!reply) Text("Responder", color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { replyTo = c })
                                if (owner && !reply) Text(if (c.i("pinned") > 0) "Soltar" else "Fijar", color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                                    scope.launch { runCatching { Net.post("comments/$cid/pin") }; comments.load() }
                                })
                                if (mine || Session.isStaff) Text("Eliminar", color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                                    scope.launch { runCatching { Net.delete("comments/$cid") }; comments.load() }
                                })
                            }
                        }
                        Ico("heart", 18.dp, if (liked) C.Red else C.Mut, fill = if (liked) C.Red else null, modifier = Modifier.padding(start = 8.dp, top = 6.dp).clickable {
                            val prev = liked; liked = !liked; likes += if (liked) 1 else -1
                            scope.launch { try { val r = Net.post("comments/$cid/like"); liked = r.b("liked"); likes = r.i("likes") } catch (_: Exception) { liked = prev; likes += if (prev) 1 else -1 } }
                        })
                    }
                }
                if (cs.isEmpty()) item { Empty("Sé el primero en comentar.") }
            }
        }
        if (post.data?.b("no_comments") == true) { Text("Los comentarios están desactivados en esta publicación", color = C.Mut, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding()); return@Column }
        replyTo?.let { r -> Row(Modifier.fillMaxWidth().background(C.Card2).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("Respondiendo a ${r.s("name")}", color = C.Mut, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text("Cancelar", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { replyTo = null }) } }
        Row(Modifier.padding(12.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Field("", text, { text = it }, Modifier.weight(1f), placeholder = "Escribe un comentario…", ime = ImeAction.Send, onDone = {})
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(if (text.isBlank()) C.Card2 else C.Orange).clickable(enabled = text.isNotBlank() && !busy) {
                    busy = true
                    scope.launch {
                        try { Net.post("posts/$id/comments", if (replyTo != null) jsonOf("text" to text.trim(), "parent_id" to (replyTo!!.i("parent_id").takeIf { it > 0 } ?: replyTo!!.i("id"))) else jsonOf("text" to text.trim())); text = ""; replyTo = null; comments.load() } catch (e: ApiError) { toast(e.message ?: "", true) }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Noticias", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            Btn("Encuestas", size = "sm", kind = "ghost", icon = "chart") { nav.navigate("encuestas") }
        }
        Text("Avisos, promociones y novedades oficiales del gimnasio.", color = C.Mut, fontSize = 15.sp, modifier = Modifier.padding(start = PadX, end = PadX, bottom = 14.dp))
        val items = l.data
        if (items == null) Spin()
        else if (items.isEmpty()) WebEmpty("megaphone", "Sin noticias por ahora", "Aquí verás los avisos y novedades del gimnasio")
        else {
            items.forEach { FeedItem(it, nav) }
            Text("Estás al día 💪", color = C.Mut, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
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

internal fun hashText(t: String) = buildAnnotatedString {
    val re = Regex("(#\\w+|@\\w+)")
    var last = 0
    re.findAll(t).forEach { m ->
        append(t.substring(last, m.range.first))
        withStyle(SpanStyle(color = C.Orange2, fontWeight = FontWeight.SemiBold)) { append(m.value) }
        last = m.range.last + 1
    }
    append(t.substring(last))
}
