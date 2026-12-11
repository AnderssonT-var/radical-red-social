package club.radicalapparel.app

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

@Composable
fun NotificationsScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("notifications").objs() }
    LaunchedEffect(l.data) {
        if (l.data != null) { runCatching { Net.post("notifications/read") }; Session.notifications = 0 }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Notificaciones", onBack = { nav.popBackStack() })
        Load(l) { ns ->
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(ns) { n ->
                    val r = linkToRoute(n.s("link"))
                    Row(
                        Modifier.fillMaxWidth().background(if (n.i("read") == 0) C.OrangeA else Color.Transparent)
                            .clickable(enabled = r != null) { nav.navigate(r!!) }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Av(n.s("actor_avatar"), n.s("actor_name"), 42.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.s("text"), fontSize = 14.sp, lineHeight = 19.sp)
                            Muted(ago(n.s("created_at")), size = 12)
                        }
                    }
                }
                if (ns.isEmpty()) item { Empty("Estás al día. No tienes notificaciones.") }
            }
        }
    }
}

// ------------------------------------------------------------------ mensajes
@Composable
fun InboxScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("conversations").objs() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Mensajes", onBack = { nav.popBackStack() }) { Pill("Nuevo", filled = true) { nav.navigate("buscar") } }
        Load(l) { cs ->
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(cs) { c ->
                    val u = c.o("user") ?: return@items
                    val last = c.o("last")
                    UserRow(u, sub = (if (last?.b("from_me") == true) "Tú: " else "") + last?.s("text").orEmpty(), trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            Muted(ago(last?.s("created_at")), size = 11)
                            if (c.i("unread") > 0) Box(Modifier.padding(top = 4.dp).clip(CircleShape).background(C.Orange).padding(horizontal = 7.dp, vertical = 2.dp)) { Text("${c.i("unread")}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                        }
                    }) { nav.navigate("chat/${u.i("id")}") }
                }
                if (cs.isEmpty()) item { Empty("Aún no tienes conversaciones.\nBusca a alguien y escríbele.") }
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
    LaunchedEffect(id) { while (true) { load(); delay(6000) } }
    val msgs = data?.a("messages")?.objs().orEmpty()
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }
    Column(Modifier.fillMaxSize().imePadding()) {
        val u = data?.o("user")
        Row(Modifier.fillMaxWidth().statusPad().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(C.Card2).clickable { nav.popBackStack() }, Alignment.Center) { Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, null) }
            Spacer(Modifier.width(12.dp))
            if (u != null) {
                Av(u.s("avatar"), u.s("name"), 40.dp, modifier = Modifier.clickable { nav.navigate("user/$id") })
                Spacer(Modifier.width(10.dp))
                Column { Text(u.s("name"), fontWeight = FontWeight.ExtraBold); Muted("@" + u.s("username"), size = 12) }
            }
        }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(msgs) { m ->
                val mine = m.i("from_id") == Session.id
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp, 20.dp, if (mine) 6.dp else 20.dp, if (mine) 20.dp else 6.dp))
                            .background(if (mine) C.Orange else C.Card2).padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        m.o("ref")?.takeIf { m.s("kind") == "order" }?.let { r -> Text("🛍️ ${r.s("product")} · talla ${r.s("size")} · x${r.i("qty")}", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        if (m.s("kind") != "order" || m.o("ref") == null) Text(m.s("text"), fontSize = 15.sp, lineHeight = 20.sp)
                        Text(ago(m.s("created_at")), fontSize = 10.sp, color = Color.White.copy(.6f), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        Row(Modifier.padding(12.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Field("", text, { text = it }, Modifier.weight(1f), placeholder = "Escribe un mensaje…", ime = ImeAction.Send)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(if (text.isBlank()) C.Card2 else C.Orange).clickable(enabled = text.isNotBlank()) {
                    val t = text.trim(); text = ""
                    scope.launch { try { Net.post("messages/$id", jsonOf("text" to t)); load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                },
                Alignment.Center,
            ) { Icon(Icons.Rounded.Send, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
        }
    }
}

// ------------------------------------------------------------------ tienda
@Composable
fun StoreScreen(nav: NavController) {
    val l = rememberLoader { Net.arr("store/products").objs() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Tienda", onBack = { nav.popBackStack() }) { Pill("Mis pedidos") { nav.navigate("pedidos") } }
        Load(l) { ps ->
            val cats = ps.map { it.s("category") }.filter { it.isNotBlank() }.distinct()
            var cat by remember { mutableStateOf("") }
            val shown = ps.filter { cat.isEmpty() || it.s("category") == cat }
            if (cats.size > 1) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Pill("Todo", selected = cat.isEmpty()) { cat = "" } }
                items(cats) { c -> Pill(c, selected = cat == c) { cat = c } }
            }
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shown.size) { i ->
                    val p = shown[i]
                    val img = p.a("images").objs().firstOrNull()?.s("url")
                    Column(Modifier.clip(RoundedCornerShape(22.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(22.dp)).clickable { nav.navigate("producto/${p.i("id")}") }) {
                        Box {
                            Img(img, Modifier.fillMaxWidth().aspectRatio(1f))
                            if (p.s("level") == "out") Box(Modifier.align(Alignment.TopStart).padding(10.dp)) { Tag("AGOTADO", C.Red) }
                            else if (p.s("mode") == "reserva") Box(Modifier.align(Alignment.TopStart).padding(10.dp)) { Tag("RESERVA", C.Amber) }
                        }
                        Column(Modifier.padding(12.dp)) {
                            Text(p.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2)
                            Text(money(p.d("price")), color = C.Orange, fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            if (shown.isEmpty()) Empty("Pronto habrá prendas nuevas.")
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
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Prenda", onBack = { nav.popBackStack() })
        Load(l) { p ->
            val imgs = p.a("images").objs()
            val sizes = p.a("sizes").strs()
            val reserva = p.s("mode") == "reserva"
            val out = p.s("level") == "out"
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Img(imgs.getOrNull(model)?.s("url"), Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp)))
                if (imgs.size > 1) LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(imgs.size) { i -> Pill(imgs[i].s("label").ifBlank { "Modelo ${i + 1}" }, selected = model == i) { model = i } }
                }
                Column(Modifier.padding(20.dp)) {
                    if (reserva) Tag("RESERVA · se fabrica por tandas", C.Amber)
                    Text(p.s("name"), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
                    Text(money(p.d("price")), color = C.Orange, fontWeight = FontWeight.Black, fontSize = 26.sp, modifier = Modifier.padding(vertical = 6.dp))
                    Muted(p.s("description"), size = 14)
                    if (sizes.isNotEmpty()) {
                        Text("Talla", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { sizes.forEach { s -> Pill(s, selected = size == s) { size = s } } }
                    }
                    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Cantidad", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Pill("−") { if (qty > 1) qty-- }; Text("  $qty  ", fontWeight = FontWeight.Black, fontSize = 18.sp); Pill("+") { if (qty < 20) qty++ }
                    }
                    Spacer(Modifier.height(12.dp))
                    Field("Tu teléfono", phone, { phone = it }, keyboard = KeyboardType.Phone)
                    Spacer(Modifier.height(10.dp))
                    Field("Nota (opcional)", note, { note = it })
                    Spacer(Modifier.height(16.dp))
                    if (done != null) {
                        Card(Modifier.fillMaxWidth()) {
                            Column {
                                Text("✅ ¡Listo! Pedido registrado", fontWeight = FontWeight.ExtraBold)
                                Muted(info.data?.s("payment_info").orEmpty(), Modifier.padding(top = 6.dp), 13)
                                Spacer(Modifier.height(10.dp))
                                Ghost("Ver mis pedidos") { nav.navigate("pedidos") }
                            }
                        }
                    } else MorphButton(if (out) "Agotado" else if (reserva) "Reservar" else "Pedir", loading = busy, enabled = !out && (sizes.isEmpty() || size.isNotEmpty())) {
                        busy = true
                        scope.launch {
                            try {
                                done = Net.post("store/orders", jsonOf("product_id" to id, "model" to model, "size" to size, "qty" to qty, "phone" to phone, "note" to note))
                                toast("Pedido registrado")
                            } catch (e: ApiError) { toast(e.message ?: "", true) }
                            busy = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrdersScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("store/orders").objs() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Mis pedidos", onBack = { nav.popBackStack() })
        Load(l) { os ->
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(os) { o ->
                    Card(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Img(o.s("model_image"), Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.s("product_name"), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 2)
                                Muted("${o.s("model_label")} · talla ${o.s("size").ifBlank { "única" }} · x${o.i("qty")} · ${money(o.d("price") * o.i("qty"))}", size = 12)
                                Muted(dayLabel(o.s("created_at")), size = 11)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val st = o.s("status")
                                Tag(st.replaceFirstChar { it.uppercase() }, when (st) { "entregado" -> C.Green; "cancelado" -> C.Red; "listo" -> C.Green; else -> C.Amber })
                                if (st == "nuevo") Text("Cancelar", color = C.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).clickable {
                                    scope.launch { try { Net.put("store/orders/${o.i("id")}", jsonOf("status" to "cancelado")); l.load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                                })
                            }
                        }
                    }
                }
                if (os.isEmpty()) item { Empty("Aún no has hecho pedidos.") }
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
                if (d.a("items").length() == 0) item { Empty("No hay encuestas por ahora.") }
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
        ScreenHeader("Membresía", onBack = { nav.popBackStack() })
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
