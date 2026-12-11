package club.radicalapparel.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.defaultMinSize
import android.content.Intent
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// ------------------------------------------------------------------ notificaciones
private fun linkToRoute(link: String): String? {
    val l = link.removePrefix("#")
    return when {
        l.startsWith("/u/") || l.startsWith("/user/") -> "user/" + l.substringAfterLast('/')
        l.startsWith("/post/") -> "post/" + l.substringAfterLast('/')
        l.startsWith("/reto/") || l.startsWith("/challenge/") -> "reto/" + l.substringAfterLast('/')
        l.startsWith("/mensajes/") || l.startsWith("/chat/") -> "chat/" + l.substringAfterLast('/')
        l.contains("pagos") || l.contains("membres") -> "membresia"
        l.contains("pedidos") -> "pedidos"
        l.contains("encuesta") -> "encuestas"
        l.startsWith("/admin") -> "admin"
        else -> null
    }
}

private val NI = mapOf(
    "like" to ("heart" to "orange"), "comment" to ("comment" to "orange"), "follow" to ("user" to "orange"), "message" to ("send" to "orange"),
    "pr" to ("trophy" to "orange"), "pr_pending" to ("clock" to "amber"), "pr_rejected" to ("x" to "red"), "streak" to ("flame" to "orange"), "ranking" to ("trophy" to "orange"),
    "announcement" to ("megaphone" to "orange"), "routine" to ("dumbbell" to "orange"), "order" to ("bag" to "orange"), "order_status" to ("bag" to "green"), "badge" to ("star" to "orange"),
    "approved" to ("check" to "green"), "pending" to ("clock" to "amber"), "entry_pending" to ("clock" to "amber"), "report" to ("flag" to "red"), "tag" to ("at" to ""),
    "season" to ("flame" to "orange"), "poll" to ("chart" to "orange"), "points" to ("star" to "orange"),
)

@Composable
private fun NotifRow(n: JSONObject, last: Boolean, nav: NavController) {
    val (ic, c) = NI[n.s("type")] ?: ("bell" to "")
    val (bg, fg) = when (c) { "orange" -> C.OrangeA to C.Orange2; "green" -> Color(0x2234D27B) to C.Green; "red" -> Color(0x22FF4D4F) to C.Red; "amber" -> Color(0x22F5A524) to C.Amber; else -> C.Card2 to C.Mut }
    val r = linkToRoute(n.s("link"))
    val fresh = n.i("read") == 0
    Row(
        Modifier.fillMaxWidth().then(if (fresh) Modifier.background(C.OrangeA) else Modifier).then(if (last) Modifier else Modifier.bottomLine())
            .clickable(enabled = r != null) { nav.navigate(r!!) }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(bg), Alignment.Center) {
            if (n.s("actor_avatar").isNotBlank() || n.s("actor_name").isNotBlank()) Av(n.s("actor_avatar"), n.s("actor_name"), 44.dp) else Ico(ic, 20.dp, fg)
        }
        Column(Modifier.weight(1f)) {
            Text(n.s("text"), fontSize = 14.sp, lineHeight = 19.sp)
            Text(ago(n.s("created_at")), color = C.Mut, fontSize = 12.5.sp)
        }
        if (fresh) Box(Modifier.size(9.dp).clip(CircleShape).background(C.Orange))
    }
}

@Composable
fun NotificationsScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("notifications").objs() }
    LaunchedEffect(l.data) {
        if (l.data != null && l.data!!.any { it.i("read") == 0 }) { delay(1500); runCatching { Net.post("notifications/read") }; Session.notifications = 0 }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        val list = l.data
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Notificaciones", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            if (list?.any { it.i("read") == 0 } == true) Btn("Marcar todo como leído", size = "sm", kind = "ghost") {
                scope.launch { runCatching { Net.post("notifications/read") }; Session.notifications = 0; l.load() }
            }
        }
        Column(Modifier.padding(horizontal = PadX)) {
            if (list == null) Spin()
            else if (list.isEmpty()) WebEmpty("bell", "Todo tranquilo por aquí", "Aquí verás likes, comentarios, retos y resultados")
            else {
                val fresh = list.filter { it.i("read") == 0 }; val old = list.filter { it.i("read") != 0 }
                if (fresh.isNotEmpty()) { BlockHead("Nuevas"); ListCard { fresh.forEachIndexed { i, n -> NotifRow(n, i == fresh.lastIndex, nav) } } }
                if (old.isNotEmpty()) { BlockHead("Anteriores"); ListCard { old.forEachIndexed { i, n -> NotifRow(n, i == old.lastIndex, nav) } } }
            }
        }
    }
}

// ------------------------------------------------------------------ mensajes
@Composable
fun InboxScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("conversations").objs() }
    var sheet by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Mensajes", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            Btn("Nuevo", size = "sm", icon = "edit") { sheet = true }
        }
        Column(Modifier.padding(horizontal = PadX)) {
            val cs = l.data
            if (cs == null) Spin()
            else if (cs.isEmpty()) WebEmpty("send", "Sin conversaciones todavía", "Escríbele a otro miembro del gimnasio")
            else ListCard {
                cs.forEachIndexed { i, c ->
                    val u = c.o("user") ?: return@forEachIndexed
                    val last = c.o("last"); val unread = c.i("unread") > 0
                    Row(
                        Modifier.fillMaxWidth().then(if (i == cs.lastIndex) Modifier else Modifier.bottomLine()).clickable { nav.navigate("chat/${u.i("id")}") }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        Av(u.s("avatar"), u.s("name"), 52.dp)
                        Column(Modifier.weight(1f)) {
                            Text(u.s("name"), fontWeight = FontWeight.Bold)
                            Text((if (last?.b("from_me") == true) "Tú: " else "") + last?.s("text").orEmpty().take(60), color = if (unread) C.Text else C.Mut, fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(ago(last?.s("created_at")), color = C.Mut, fontSize = 12.5.sp)
                            if (unread) Box(Modifier.defaultMinSize(minWidth = 19.dp, minHeight = 19.dp).clip(CircleShape).background(C.Orange).padding(horizontal = 6.dp), Alignment.Center) { Text("${c.i("unread")}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                }
            }
        }
    }
    if (sheet) {
        var q by remember { mutableStateOf("") }
        var res by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        LaunchedEffect(q) { delay(200); res = runCatching { Net.arr("users?q=" + android.net.Uri.encode(q)).objs() }.getOrDefault(emptyList()).filter { it.i("id") != Session.id } }
        WebSheet("Nuevo mensaje", { sheet = false }) {
            Field("", q, { q = it }, placeholder = "Buscar miembro…")
            Column {
                res.forEach { u ->
                    Row(Modifier.fillMaxWidth().clickable { sheet = false; nav.navigate("chat/${u.i("id")}") }.padding(vertical = 9.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Av(u.s("avatar"), u.s("name"), 44.dp); Column { Text(u.s("name"), fontWeight = FontWeight.Bold); Text("@" + u.s("username"), color = C.Mut, fontSize = 12.5.sp) }
                    }
                }
                if (res.isEmpty()) WebEmpty("search", "Sin resultados")
            }
        }
    }
}

@Composable
fun ChatScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    suspend fun load() {
        runCatching { Net.obj("messages/$id") }.getOrNull()?.let { data = it }
        runCatching { Session.counters() }
    }
    LaunchedEffect(id) { while (true) { load(); delay(4000) } }
    val msgs = data?.a("messages")?.objs().orEmpty()
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.scrollToItem(msgs.size + 8) }
    Column(Modifier.fillMaxSize().imePadding()) {
        val u = data?.o("user")
        Row(Modifier.fillMaxWidth().background(Color(0xF20B0B0D)).bottomLine().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconBtn("back", iconSize = 24.dp) { nav.popBackStack() }
            if (u != null) Row(Modifier.weight(1f).clickable { nav.navigate("user/$id") }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Av(u.s("avatar"), u.s("name"), 38.dp)
                Column { Text(u.s("name"), fontWeight = FontWeight.Bold, lineHeight = 17.sp); Text("@" + u.s("username"), color = C.Mut, fontSize = 12.5.sp, lineHeight = 13.sp) }
            }
        }
        if (msgs.isEmpty() && data != null) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { WebEmpty("send", "Empieza la conversación", "Saluda a ${u?.s("name").orEmpty().substringBefore(' ')} 👋") }
        else LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            var lastDay = ""
            msgs.forEach { m ->
                val d = dayLabel(m.s("created_at"))
                if (d != lastDay) { lastDay = d; item(key = "d$d${m.i("id")}") { Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), Alignment.Center) { Text(d, color = C.Mut, fontSize = 11.5.sp, modifier = Modifier.clip(CircleShape).background(C.Card).padding(horizontal = 12.dp, vertical = 3.dp)) } } }
                item(key = "m${m.i("id")}") {
                    val mine = m.i("from_id") == Session.id
                    val shape = RoundedCornerShape(19.dp, 19.dp, if (mine) 6.dp else 19.dp, if (mine) 19.dp else 6.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max = 300.dp).clip(shape).background(if (mine) C.Grad else Brush.linearGradient(listOf(C.Card2, C.Card2))).padding(start = 13.dp, end = 13.dp, top = 9.dp, bottom = 6.dp)) {
                            val ref = m.o("ref"); val k = m.s("kind")
                            when {
                                k == "order" && ref != null -> Text("🛍️ ${ref.s("product")} · talla ${ref.s("size")} · x${ref.i("qty")}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                k == "post" && ref != null -> Text("📷 Publicación de ${ref.s("author")}: ${ref.s("text").ifBlank { "Ver publicación" }}", fontSize = 14.sp, modifier = Modifier.clickable { nav.navigate("post/${ref.i("id")}") })
                                k == "challenge" && ref != null -> Text("⚡ Reto: ${ref.s("title")}", fontSize = 14.sp, modifier = Modifier.clickable { nav.navigate("reto/${ref.i("id")}") })
                                k == "profile" && ref != null -> Text("👤 ${ref.s("name")} · @${ref.s("username")}", fontSize = 14.sp, modifier = Modifier.clickable { nav.navigate("user/${ref.i("id")}") })
                                k == "story_reply" -> { Text("Respondió a una historia" + (ref?.s("caption")?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""), color = Color.White.copy(.75f), fontSize = 12.sp); if (m.s("text").isNotBlank()) Text(m.s("text"), fontSize = 15.sp) }
                                else -> Text(m.s("text"), fontSize = 15.sp, lineHeight = 21.sp)
                            }
                            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(hhmm(m.s("created_at")), fontSize = 10.5.sp, color = Color.White.copy(.7f))
                                if (mine) Ico("check", 11.dp, Color.White.copy(if (m.b("read")) 1f else .6f))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().bottomLine(Color.Transparent).drawBehind { drawLine(C.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }.background(C.Bg).padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).clip(CircleShape).background(C.Card2).border(1.dp, C.Line2, CircleShape).padding(horizontal = 18.dp, vertical = 12.dp)) {
                androidx.compose.foundation.text.BasicTextField(
                    text, { text = it }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = C.Text, fontSize = 16.sp, fontFamily = Inter), cursorBrush = androidx.compose.ui.graphics.SolidColor(C.Orange),
                    modifier = Modifier.fillMaxWidth(), decorationBox = { inner -> Box { if (text.isEmpty()) Text("Escribe un mensaje…", color = C.Mut2, fontSize = 16.sp); inner() } },
                )
            }
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(C.Grad).clickable(enabled = text.isNotBlank()) {
                    val t = text.trim(); text = ""
                    scope.launch { try { Net.post("messages/$id", jsonOf("text" to t)); load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                },
                Alignment.Center,
            ) { Ico("send", 20.dp, Color.White) }
        }
    }
}

// ------------------------------------------------------------------ tienda
@Composable
private fun StockTag(p: JSONObject, long: Boolean = false) {
    when (p.s("level")) {
        "" -> {}
        "out" -> Tag("Agotado", C.Red)
        "low" -> Tag(if (long) "¡Quedan ${p.i("stock")}!" else "Quedan ${p.i("stock")}", C.Red)
        else -> Tag(if (long) "Disponible · ${p.i("stock")}" else "${p.i("stock")} disp.", C.Green)
    }
}

@Composable
fun StoreScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("store/products").objs() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        Row(Modifier.padding(start = PadX, end = PadX, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tienda", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            Btn("Mis pedidos", size = "sm", kind = "ghost", icon = "bag") { nav.navigate("pedidos") }
            if (Session.isStaff) Btn("Gestionar", size = "sm") { nav.navigate("admin") }
        }
        Text("Prendas oficiales de RADICAL CLUB. Elige el modelo y tu talla; el pedido le llega a la tienda por mensaje en la app.", color = C.Mut, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(start = PadX, end = PadX, bottom = 14.dp))
        val ps = l.data
        if (ps == null) Spin()
        else if (ps.isEmpty()) WebEmpty("bag", "Aún no hay prendas", "Pronto publicaremos nuevos modelos")
        else Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ps.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { p ->
                        val imgs = p.a("images").objs()
                        Column(Modifier.weight(1f).clickable { nav.navigate("producto/${p.i("id")}") }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.fillMaxWidth().aspectRatio(6f / 7f).clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp))) {
                                Img(imgs.firstOrNull()?.s("url"), Modifier.fillMaxSize())
                                val res = p.s("mode") == "reserva"
                                Text(if (res) "RESERVA" else "PEDIDO", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.66.sp,
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(CircleShape).background(if (res) C.Orange else Color(0xAA000000)).padding(horizontal = 9.dp, vertical = 4.dp))
                                if (imgs.size > 1) Text("${imgs.size} modelos", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(Color(0xAA000000)).padding(horizontal = 9.dp, vertical = 3.dp))
                            }
                            Text(p.s("name"), fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(price2(p.d("price")), color = C.Orange, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                StockTag(p)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun ProductScreen(id: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { Net.obj("store/products/$id") }
    val info = rememberLoader { Net.obj("store/info") }
    var model by remember { mutableStateOf(0) }
    var size by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf(1) }
    var note by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(Session.user?.s("phone").orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<JSONObject?>(null) }
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Load(l) { p ->
            val imgs = p.a("images").objs()
            val sizes = p.a("sizes").strs()
            val reserva = p.s("mode") == "reserva"
            val out = p.s("level") == "out"
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(6f / 7f).background(C.Card)) {
                    Img(imgs.getOrNull(model)?.s("url"), Modifier.fillMaxSize())
                }
                Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(p.s("name"), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, modifier = Modifier.weight(1f))
                        Text(price2(p.d("price")), color = C.Orange, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(if (reserva) "Reserva" else "Pedido", if (reserva) C.Orange else C.Mut)
                        if (p.s("category").isNotBlank()) Tag(p.s("category"), C.Mut)
                        StockTag(p, true)
                    }
                    if (p.s("description").isNotBlank()) Text(p.s("description"), color = C.Mut, fontSize = 15.sp, lineHeight = 22.sp)
                    if (imgs.isNotEmpty()) {
                        BlockHead("Modelo · " + imgs.getOrNull(model)?.s("label").orEmpty().ifBlank { "Elige uno" })
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            imgs.forEachIndexed { i, m ->
                                Column(Modifier.width(78.dp).clickable { model = i }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Img(m.s("url"), Modifier.size(78.dp, 90.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, if (i == model) C.Orange else C.Line, RoundedCornerShape(12.dp)))
                                    Text(m.s("label").ifBlank { "Modelo ${i + 1}" }, color = if (i == model) C.Text else C.Mut, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (sizes.isNotEmpty()) {
                        BlockHead("Talla")
                        FlowRowCompat(sizes) { s2 ->
                            val on = size == s2
                            Box(Modifier.defaultMinSize(minWidth = 54.dp).height(46.dp).clip(RoundedCornerShape(12.dp)).background(if (on) C.Orange else C.Card2)
                                .border(1.5.dp, if (on) C.Orange else C.Line2, RoundedCornerShape(12.dp)).clickable { size = s2 }.padding(horizontal = 14.dp), Alignment.Center) {
                                Text(s2, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                    }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Cantidad", color = C.Mut, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Row(Modifier.clip(RoundedCornerShape(12.dp)).background(C.Card2).border(1.dp, C.Line2, RoundedCornerShape(12.dp)), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clickable { if (qty > 1) qty-- }, Alignment.Center) { Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                            Text("$qty", fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Box(Modifier.size(40.dp).clickable { val mx = if (p.has("stock") && !p.isNull("stock")) maxOf(1, p.i("stock")) else 20; if (qty < mx) qty++ }, Alignment.Center) { Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                        }
                        Text(price2(p.d("price") * qty), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.widthIn(min = 70.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                    Field("Tu WhatsApp o teléfono (opcional)", phone, { phone = it }, keyboard = KeyboardType.Phone, placeholder = "Ej. 0991234567")
                    Field("Nota (opcional)", note, { note = it }, placeholder = "Ej. Lo retiro el viernes")
                    if (done != null) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("¡${if (reserva) "Reserva" else "Pedido"} enviado!", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                Text("Avisamos a la tienda con tu modelo y talla.", color = C.Mut, fontSize = 14.sp)
                                if (info.data?.s("payment_info").orEmpty().isNotBlank()) Text(info.data?.s("payment_info").orEmpty(), color = C.Mut, fontSize = 13.sp)
                                Btn("Mis pedidos", Modifier.fillMaxWidth(), kind = "ghost") { nav.navigate("pedidos") }
                            }
                        }
                    } else Btn(if (out) "Agotado" else if (reserva) "Reservar" else "Hacer pedido", Modifier.fillMaxWidth(), size = "lg", icon = "bag", loading = busy, enabled = !out && (sizes.isEmpty() || size.isNotEmpty())) {
                        busy = true
                        scope.launch {
                            try {
                                done = Net.post("store/orders", jsonOf("product_id" to id, "model" to model, "size" to size, "qty" to qty, "phone" to phone, "note" to note))
                                toast("Pedido registrado")
                            } catch (e: ApiError) { toast(e.message ?: "", true) }
                            busy = false
                        }
                    }
                    Text("Se enviará un mensaje a la tienda con tu modelo, talla y datos.", color = C.Mut, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    Box(Modifier.align(Alignment.TopStart).statusPad().padding(10.dp).size(42.dp).clip(CircleShape).background(Color(0xAA000000)).clickable { nav.popBackStack() }, Alignment.Center) { Ico("back", 22.dp, Color.White) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(items: List<String>, content: @Composable (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { content(it) } }
}

@Composable
fun OrdersScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("store/orders").objs() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        ScreenHeader("Mis pedidos", onBack = { nav.popBackStack() })
        Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val os = l.data
            if (os == null) Spin()
            else if (os.isEmpty()) WebEmpty("bag", "Aún no has hecho pedidos", "Cuando pidas algo de la tienda aparecerá aquí")
            else os.forEach { o ->
                Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Img(o.s("model_image"), Modifier.size(56.dp, 64.dp).clip(RoundedCornerShape(10.dp)).background(C.Card2))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(o.s("product_name"), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2)
                            Text("${o.s("model_label")} · talla ${o.s("size").ifBlank { "única" }} · x${o.i("qty")}", color = C.Mut, fontSize = 12.5.sp)
                            Text(price2(o.d("price") * o.i("qty")), color = C.Orange, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val st = o.s("status")
                            Tag(when (st) { "preparando" -> "En preparación"; "listo" -> "Listo para recoger"; else -> st.replaceFirstChar { it.uppercase() } }, when (st) { "entregado", "listo" -> C.Green; "cancelado" -> C.Red; "confirmado", "preparando" -> C.Orange; else -> C.Amber })
                            if (st == "nuevo") Text("Cancelar", color = C.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                scope.launch { try { Net.put("store/orders/${o.i("id")}", jsonOf("status" to "cancelado")); l.load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                            })
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ encuestas
@Composable
fun PollsScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("polls") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Encuestas", onBack = { nav.popBackStack() })
        Load(l) { d ->
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(d.a("items").objs()) { p ->
                    val mine = p.a("mine"); val open = p.b("open"); val show = p.b("show_results")
                    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row { Tag(if (open) "ABIERTA" else "CERRADA", if (open) C.Green else C.Mut); Spacer(Modifier.width(8.dp)); Muted("${p.i("voters")} votos", size = 12) }
                            Text(p.s("question"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            p.a("options").objs().forEach { o ->
                                val sel = (0 until mine.length()).any { mine.optInt(it) == o.i("id") }
                                Box(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card2)
                                        .border(1.5.dp, if (sel) C.Orange else Color.Transparent, RoundedCornerShape(16.dp))
                                        .clickable(enabled = open) {
                                            scope.launch { try { Net.post("polls/${p.i("id")}/vote", jsonOf("options" to JSONArray(listOf(o.i("id"))))); l.load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                                        },
                                ) {
                                    if (show) Box(Modifier.fillMaxWidth(o.i("pct") / 100f).height(48.dp).background(C.OrangeA))
                                    Row(Modifier.padding(horizontal = 14.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(o.s("text"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                        if (show) Text("${o.i("pct")}%", fontWeight = FontWeight.ExtraBold, color = C.Orange)
                                    }
                                }
                            }
                        }
                    }
                }
                if (d.a("items").length() == 0) item { Box(Modifier.fillMaxWidth().padding(horizontal = PadX)) { WebEmpty("chart", "Aún no hay encuestas", "Aquí aparecerán las votaciones del gimnasio") } }
            }
        }
    }
}

// ------------------------------------------------------------------ membresía y pagos
@Composable
fun MembershipScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("pagos/me") }
    var plan by remember { mutableStateOf(0) }
    var method by remember { mutableStateOf("Transferencia") }
    var ref by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { proof = it }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Mi membresía", onBack = { nav.popBackStack() })
        Load(l) { d ->
            val st = d.o("status")
            val cfg = d.o("config")
            val plans = d.a("plans").objs()
            if (plan == 0 && plans.isNotEmpty()) plan = st?.i("plan_id")?.takeIf { it > 0 } ?: plans.first().i("id")
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val state = st?.s("state").orEmpty()
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            when (state) { "al_dia" -> "✅ Membresía al día"; "por_vencer" -> "⏳ Por vencer"; "vencido" -> "⚠️ Vencida"; "pendiente" -> "🕓 Pago en revisión"; else -> if (st?.b("applies") == false) "Sin membresía que pagar" else "Sin pagos registrados" },
                            fontWeight = FontWeight.Black, fontSize = 19.sp,
                        )
                        if (st?.s("until").orEmpty().isNotBlank()) Muted("Válida hasta ${dayLabel(st?.s("until"))}${st?.let { if (it.hasVal("left")) " · ${it.i("left")} días" else "" }.orEmpty()}", Modifier.padding(top = 4.dp), 14)
                        if (st?.b("applies") == false) Muted("Tu cuenta (equipo del gimnasio) no requiere pago de membresía.", Modifier.padding(top = 4.dp), 14)
                    }
                }
                if (st?.b("applies") != false) {
                    Section("Enviar comprobante")
                    cfg?.s("instructions")?.takeIf { it.isNotBlank() }?.let { Card(Modifier.fillMaxWidth()) { Muted(it, size = 14) } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(plans) { p -> Pill("${p.s("name")} · ${money(p.i("price_c"))}", selected = plan == p.i("id")) { plan = p.i("id") } } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(cfg?.a("methods")?.strs().orEmpty()) { m -> Pill(m, selected = method == m) { method = m } } }
                    Field("Referencia (opcional)", ref, { ref = it })
                    Ghost(if (proof == null) "Adjuntar foto del comprobante" else "✓ Comprobante adjunto") { pick.launch("image/*") }
                    MorphButton("Enviar comprobante", loading = busy, enabled = proof != null) {
                        busy = true
                        scope.launch {
                            try {
                                Net.multipart("POST", "pagos/submit", mapOf("plan_id" to "$plan", "method" to method, "reference" to ref), "proof", proof)
                                toast("Comprobante enviado. Lo revisaremos pronto."); proof = null; ref = ""; l.load()
                            } catch (e: ApiError) { toast(e.message ?: "", true) }
                            busy = false
                        }
                    }
                }
                val pays = d.a("payments").objs()
                if (pays.isNotEmpty()) {
                    Section("Historial")
                    pays.forEach { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(p.s("plan_name"), fontWeight = FontWeight.ExtraBold); Muted(dayLabel(p.s("paid_on")), size = 12) }
                            Text(money(p.i("amount_c")), fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(10.dp))
                            val s = p.s("status")
                            Tag(when (s) { "approved" -> "Aprobado"; "rejected" -> "Rechazado"; "pending" -> "En revisión"; else -> s }, when (s) { "approved" -> C.Green; "rejected" -> C.Red; else -> C.Amber })
                        }
                    }
                }
            }
        }
    }
}

private fun price2(v: Double) = "$" + String.format(java.util.Locale.US, "%.2f", v)
