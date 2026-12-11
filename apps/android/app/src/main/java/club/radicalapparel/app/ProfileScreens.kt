package club.radicalapparel.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.json.JSONObject

// ------------------------------------------------------------------ perfil
@Composable
fun ProfileScreen(userId: Int, nav: NavController, mine: Boolean) {
    val scope = rememberCoroutineScope()
    val u = rememberLoader(userId) { Net.obj("users/$userId") }
    val posts = rememberLoader(userId) { Net.arr("users/$userId/posts").objs() }
    var people by remember { mutableStateOf<String?>(null) }
    var following by remember(u.data) { mutableStateOf(u.data?.b("isFollowing") == true) }

    Column(Modifier.fillMaxSize()) {
        if (!mine) ScreenHeader("Perfil", onBack = { nav.popBackStack() })
        Load(u) { d ->
            LazyColumn(contentPadding = NavPad) {
                if (mine) item {
                    Row(Modifier.fillMaxWidth().statusPad().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Mi perfil", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                        RoundBtn(Icons.Rounded.Settings, "Ajustes") { nav.navigate("ajustes") }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Av(d.s("avatar"), d.s("name"), 104.dp, ring = true)
                        Text(d.s("name"), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
                        Muted("@${d.s("username")}${if (d.s("role") != "user") " · " + roleName(d.s("role")) else ""}")
                        if (d.s("bio").isNotBlank()) Text(d.s("bio"), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp), lineHeight = 20.sp)
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (d.s("discipline").isNotBlank()) Tag(d.s("discipline"))
                            if (d.s("wcat").isNotBlank()) Tag(d.s("wcat"), C.Mut)
                            if (d.s("team").isNotBlank()) Tag("Equipo ${d.s("team")}", C.Amber)
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("${d.i("posts")}", "Posts")
                            Stat("${d.i("followers")}", "Seguidores", Modifier.clickable { people = "followers" })
                            Stat("${d.i("following")}", "Siguiendo", Modifier.clickable { people = "following" })
                            Stat("${d.i("season_points")}", "Puntos")
                        }
                        if (mine) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Ghost("Editar perfil") { nav.navigate("editar") }
                            Ghost("Mis entrenos") { nav.navigate("entrenos") }
                        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(160.dp)) {
                                MorphButton(if (following) "Siguiendo" else "Seguir", dark = following) {
                                    following = !following
                                    scope.launch { runCatching { Net.post("users/$userId/follow") }; u.load() }
                                }
                            }
                            Ghost("Mensaje") { nav.navigate("chat/$userId") }
                        }
                    }
                }
                d.o("streak")?.let { st ->
                    item {
                        Card(Modifier.padding(16.dp).fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Stat("🔥 ${st.i("current")}", "Racha (sem)"); Stat("${st.i("best")}", "Mejor racha")
                                Stat("${st.i("totalWorkouts")}", "Entrenos"); Stat(if (d.i("season_position") > 0) "#${d.i("season_position")}" else "–", "Temporada")
                            }
                        }
                    }
                }
                val prs = d.a("prs").objs()
                if (prs.isNotEmpty()) {
                    item { Section("Récords personales", action = "Ver todos") { nav.navigate("prs/$userId") } }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(prs) { p ->
                                Column(Modifier.clip(RoundedCornerShape(20.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(num(p.d("value")), fontWeight = FontWeight.Black, fontSize = 26.sp, color = C.Orange)
                                    Muted("${p.s("unit")} · ${p.s("name")}", size = 12)
                                }
                            }
                        }
                    }
                }
                val badges = d.a("badges").objs()
                if (badges.isNotEmpty()) {
                    item { Section("Insignias", action = if (mine) "Ver todas" else null) { nav.navigate("insignias") } }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(badges) { b -> Column(Modifier.width(86.dp).clip(RoundedCornerShape(18.dp)).background(C.Card).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(b.s("icon"), fontSize = 26.sp); Text(b.s("name"), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 13.sp, color = C.Mut, maxLines = 2) } }
                        }
                    }
                }
                item { Row(Modifier.padding(top = 8.dp)) { Section("Progreso", Modifier.weight(1f), action = "Ver peso") { nav.navigate("progreso/$userId") } } }
                item { Section("Publicaciones") }
                posts.data?.let { ps -> items(ps.size) { PostCard(ps[it], nav) }; if (ps.isEmpty()) item { Empty("Sin publicaciones todavía.") } }
            }
        }
    }
    people?.let { which -> PeopleDialog(userId, which, nav) { people = null } }
}

private fun roleName(r: String) = when (r) { "owner" -> "Dueño"; "admin" -> "Admin"; "coach" -> "Coach"; else -> r }

@Composable
private fun PeopleDialog(userId: Int, which: String, nav: NavController, onClose: () -> Unit) {
    val l = rememberLoader(userId, which) { Net.arr("users/$userId/people/$which").objs() }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(C.Bg)) {
            ScreenHeader(if (which == "followers") "Seguidores" else "Siguiendo", onBack = onClose)
            Load(l) { list ->
                LazyColumn { items(list) { p -> UserRow(p) { onClose(); nav.navigate("user/${p.i("id")}") } }; if (list.isEmpty()) item { Empty("Nadie por aquí todavía.") } }
            }
        }
    }
}

// ------------------------------------------------------------------ peso / progreso
@Composable
fun ProgressScreen(userId: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(userId) { Net.arr("progress/$userId").objs() }
    var w by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { photo = it }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Progreso", onBack = { nav.popBackStack() })
        Load(l) { rows ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                val pts = rows.reversed().map { it.d("weight") }.filter { it > 0 }
                if (pts.size >= 2) {
                    Card(Modifier.padding(16.dp).fillMaxWidth()) {
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Peso corporal", fontWeight = FontWeight.ExtraBold)
                                Text("${num(pts.last())} kg  (${if (pts.last() - pts.first() >= 0) "+" else ""}${num(pts.last() - pts.first())})", color = C.Orange, fontWeight = FontWeight.Bold)
                            }
                            LineChart(pts, Modifier.fillMaxWidth().height(150.dp).padding(top = 14.dp))
                        }
                    }
                }
                if (userId == Session.id) {
                    Section("Nueva medición")
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field("Peso (kg)", w, { w = it }, keyboard = KeyboardType.Decimal)
                        Field("Nota", note, { note = it })
                        Ghost(if (photo == null) "Adjuntar foto (opcional)" else "✓ Foto adjunta") { pick.launch("image/*") }
                        MorphButton("Guardar", loading = busy, enabled = w.replace(',', '.').toDoubleOrNull() != null) {
                            busy = true
                            scope.launch {
                                try {
                                    Net.multipart("POST", "progress", mapOf("weight" to w.replace(',', '.'), "note" to note), "photo", photo)
                                    toast("Medición guardada"); w = ""; note = ""; photo = null; l.load()
                                } catch (e: ApiError) { toast(e.message ?: "", true) }
                                busy = false
                            }
                        }
                    }
                }
                Section("Historial")
                rows.forEach { r ->
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (r.s("photo").isNotBlank()) Img(r.s("photo"), Modifier.padding(end = 12.dp).size(48.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f)) { Text("${num(r.d("weight"))} kg", fontWeight = FontWeight.ExtraBold); if (r.s("note").isNotBlank()) Muted(r.s("note"), size = 12) }
                        Muted(dayLabel(r.s("date")), size = 12)
                    }
                }
                if (rows.isEmpty()) Empty("Aún no hay mediciones.")
            }
        }
    }
}

@Composable
fun LineChart(values: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val mn = values.min(); val mx = values.max(); val span = (mx - mn).takeIf { it > 0.01 } ?: 1.0
        val pts = values.mapIndexed { i, v -> Offset(size.width * i / (values.size - 1), (size.height * (1 - (v - mn) / span)).toFloat().coerceIn(8f, size.height - 8f)) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, C.Orange, style = Stroke(width = 6f, cap = StrokeCap.Round))
        pts.forEach { drawCircle(C.Bg, 9f, it); drawCircle(C.Orange, 6f, it) }
    }
}

// ------------------------------------------------------------------ PRs
@Composable
fun PrsScreen(userId: Int, nav: NavController) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(userId) { Net.arr("prs/$userId").objs() }
    val exs = rememberLoader { Net.arr("pr-exercises").objs() }
    var ex by remember { mutableStateOf(0) }
    var v by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf("1") }
    var video by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { video = it }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Récords personales", onBack = { nav.popBackStack() })
        Load(l) { rows ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                if (userId == Session.id) {
                    Section("Registrar un PR")
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(exs.data.orEmptyList()) { e -> Pill(e.s("name"), selected = ex == e.i("id")) { ex = e.i("id") } } }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Field("Peso (kg)", v, { v = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal)
                            Field("Repeticiones", reps, { reps = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
                        }
                        Ghost(if (video == null) "Adjuntar video (recomendado)" else "✓ Video adjunto") { pick.launch("video/*") }
                        MorphButton("Enviar para validar", loading = busy, enabled = ex > 0 && v.replace(',', '.').toDoubleOrNull() != null) {
                            busy = true
                            scope.launch {
                                try {
                                    Net.multipart("POST", "prs", mapOf("exercise_id" to "$ex", "value" to v.replace(',', '.'), "reps" to reps.ifBlank { "1" }), "video", video)
                                    toast("PR enviado. El coach lo validará."); v = ""; video = null; l.load()
                                } catch (e: ApiError) { toast(e.message ?: "", true) }
                                busy = false
                            }
                        }
                    }
                }
                Section("Historial")
                rows.forEach { p ->
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.s("exercise"), fontWeight = FontWeight.ExtraBold)
                            Muted(dayLabel(p.s("created_at")) + (p.i("reps").takeIf { it > 1 }?.let { " · $it reps" } ?: ""), size = 12)
                        }
                        Text("${num(p.d("value"))} ${p.s("unit")}", fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        val st = p.s("status")
                        Tag(when (st) { "approved" -> "Validado"; "rejected" -> "Rechazado"; else -> "Pendiente" }, when (st) { "approved" -> C.Green; "rejected" -> C.Red; else -> C.Amber })
                    }
                }
                if (rows.isEmpty()) Empty("Todavía no hay récords.")
            }
        }
    }
}

private fun <T> List<T>?.orEmptyList(): List<T> = this ?: emptyList()

// ------------------------------------------------------------------ insignias
@Composable
fun BadgesScreen(nav: NavController) {
    val all = rememberLoader { Net.arr("badges").objs() }
    val me = rememberLoader { Net.obj("users/${Session.id}") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Insignias", onBack = { nav.popBackStack() })
        Load(all) { list ->
            val have = me.data?.a("badges")?.objs()?.map { it.s("code") }?.toSet().orEmpty()
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(list) { b ->
                    val on = b.s("code") in have
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(C.Card).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(if (on) C.OrangeA else C.Card2), Alignment.Center) { Text(b.s("icon"), fontSize = 26.sp, color = if (on) Color.Unspecified else C.Mut2) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.s("name"), fontWeight = FontWeight.ExtraBold, color = if (on) C.Text else C.Mut)
                            Muted(b.s("description"), size = 12)
                        }
                        if (on) Tag("Logrado", C.Green)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ editar perfil y ajustes
@Composable
fun EditProfileScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val u = Session.user ?: return
    var name by remember { mutableStateOf(u.s("name")) }
    var username by remember { mutableStateOf(u.s("username")) }
    var bio by remember { mutableStateOf(u.s("bio")) }
    var age by remember { mutableStateOf(if (u.i("age") > 0) "${u.i("age")}" else "") }
    var weight by remember { mutableStateOf(if (u.d("weight") > 0) num(u.d("weight")) else "") }
    var goal by remember { mutableStateOf(u.s("goal")) }
    var disc by remember { mutableStateOf(u.s("discipline")) }
    var weekly by remember { mutableStateOf(u.i("weekly_goal").coerceAtLeast(1)) }
    var gender by remember { mutableStateOf(u.s("gender")) }
    var phone by remember { mutableStateOf(u.s("phone")) }
    var avatar by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { avatar = it }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Editar perfil", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().clickable { pick.launch("image/*") }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (avatar != null) Img(avatar.toString(), Modifier.size(100.dp).clip(CircleShape)) else Av(u.s("avatar"), name, 100.dp, ring = true)
                Text("Cambiar foto", color = C.Orange, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
            Field("Nombre", name, { name = it })
            Field("Usuario", username, { username = it.lowercase() })
            Field("Biografía", bio, { bio = it }, singleLine = false, minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Edad", age, { age = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
                Field("Peso (kg)", weight, { weight = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Hombre", selected = gender == "M") { gender = "M" }
                Pill("Mujer", selected = gender == "F") { gender = "F" }
            }
            Field("Objetivo", goal, { goal = it })
            Field("Disciplina", disc, { disc = it })
            Field("Teléfono", phone, { phone = it }, keyboard = KeyboardType.Phone)
            Text("Meta semanal: $weekly días", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..7).forEach { d -> Pill("$d", selected = weekly == d) { weekly = d } } }
            MorphButton("Guardar cambios", loading = busy, enabled = name.isNotBlank()) {
                busy = true
                scope.launch {
                    try {
                        Net.multipart("PUT", "me", mapOf("name" to name, "username" to username, "bio" to bio, "age" to age, "weight" to weight.replace(',', '.'), "gender" to gender, "goal" to goal, "discipline" to disc, "weekly_goal" to "$weekly", "phone" to phone), "avatar", avatar)
                        Session.refresh(); toast("Perfil actualizado"); nav.popBackStack()
                    } catch (e: ApiError) { toast(e.message ?: "", true) }
                    busy = false
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var cur by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Ajustes", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), onClick = { nav.navigate("editar") }) { Row(verticalAlignment = Alignment.CenterVertically) { Av(Session.user?.s("avatar"), Session.user?.s("name").orEmpty(), 48.dp); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(Session.user?.s("name").orEmpty(), fontWeight = FontWeight.ExtraBold); Muted(Session.user?.s("email").orEmpty(), size = 12) }; Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = C.Mut) } }
            Section("Cambiar contraseña")
            Field("Contraseña actual", cur, { cur = it }, password = true)
            Field("Contraseña nueva (mín. 8)", next, { next = it }, password = true)
            MorphButton("Actualizar contraseña", loading = busy, enabled = cur.isNotBlank() && next.length >= 8) {
                busy = true
                scope.launch {
                    try { Net.put("me/password", jsonOf("current" to cur, "next" to next)); toast("Contraseña actualizada"); cur = ""; next = "" } catch (e: ApiError) { toast(e.message ?: "", true) }
                    busy = false
                }
            }
            Spacer(Modifier.height(8.dp))
            Ghost("Cerrar sesión", Modifier.fillMaxWidth(), color = C.Red) { scope.launch { Session.logout() } }
            Text("RADICAL CLUB · versión 2.0.0\nDesarrollado por A.T.", color = C.Mut2, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}

// ------------------------------------------------------------------ más
@Composable
fun MoreScreen(nav: NavController) {
    data class Item(val e: String, val t: String, val s: String, val r: String)
    val items = buildList {
        add(Item("📰", "Noticias", "Avisos y novedades del gimnasio", "noticias"))
        add(Item("📋", "Rutinas", "Planes listos para seguir", "rutinas"))
        add(Item("🏋️", "Mis entrenos", "Registra y revisa tus sesiones", "entrenos"))
        add(Item("🛍️", "Tienda", "Prendas RADICAL", "tienda"))
        add(Item("📦", "Mis pedidos", "Estado de tus compras", "pedidos"))
        add(Item("📊", "Encuestas", "Tu voz cuenta", "encuestas"))
        add(Item("💳", "Membresía y pagos", "Plan, vencimiento y comprobantes", "membresia"))
        add(Item("🔖", "Guardados", "Publicaciones que guardaste", "guardados"))
        add(Item("🎖️", "Insignias", "Tus logros", "insignias"))
        add(Item("📈", "Mi progreso", "Peso y fotos", "progreso/${Session.id}"))
        add(Item("💬", "Mensajes", "Conversaciones directas", "inbox"))
        if (Session.isStaff || Session.isCoach) add(Item("🛠️", "Panel del equipo", "Validar resultados y gestionar", "admin"))
        add(Item("⚙️", "Ajustes", "Cuenta y contraseña", "ajustes"))
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Más", onBack = { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
            items(items) { it ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(C.Card).clickable { nav.navigate(it.r) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(C.Card2), Alignment.Center) { Text(it.e, fontSize = 22.sp) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) { Text(it.t, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp); Muted(it.s, size = 12) }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = C.Mut2)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ crear publicación / historia
@Composable
fun ComposeScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var story by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var loc by remember { mutableStateOf("") }
    var media by remember { mutableStateOf<Uri?>(null) }
    var onlyFollowers by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { media = it }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Crear", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Pill("Publicación", selected = !story) { story = false }; Pill("Historia (24 h)", selected = story) { story = true } }
            Field("", text, { text = it }, singleLine = false, minLines = 4, placeholder = if (story) "Texto de tu historia…" else "¿Cómo va tu entrenamiento? Usa #hashtags y @menciones")
            if (media != null) Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp))) { Img(media.toString(), Modifier.fillMaxSize()) }
            Ghost(if (media == null) "Agregar foto o video" else "Cambiar archivo") { pick.launch("*/*") }
            if (!story) {
                Field("Ubicación (opcional)", loc, { loc = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Solo mis seguidores", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Switch(onlyFollowers, { onlyFollowers = it }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = C.Orange))
                }
            }
            MorphButton(if (story) "Publicar historia" else "Publicar", loading = busy, enabled = text.isNotBlank() || media != null) {
                busy = true
                scope.launch {
                    try {
                        if (story) Net.multipart("POST", "stories", mapOf("caption" to text), "media", media)
                        else Net.multipart("POST", "posts", mapOf("text" to text, "location" to loc, "visibility" to if (onlyFollowers) "followers" else "all"), "media", media)
                        toast("¡Publicado!"); nav.popBackStack()
                    } catch (e: ApiError) { toast(e.message ?: "", true) }
                    busy = false
                }
            }
        }
    }
}
