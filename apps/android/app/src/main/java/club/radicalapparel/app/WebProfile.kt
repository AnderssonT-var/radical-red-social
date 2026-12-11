package club.radicalapparel.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.json.JSONObject

private val DAYS = listOf("L", "M", "X", "J", "V", "S", "D")
private val AWARD = mapOf(
    "champion_m" to "Campeón masculino", "champion_f" to "Campeona femenina", "consistent" to "Más constante", "progress" to "Mejor progreso",
    "lifter" to "Mejor levantador", "rookie" to "Revelación", "team" to "Equipo campeón",
)

/** Elemento de menú (menuSheet de la web). */
data class MenuItem(val label: String, val icon: String, val danger: Boolean = false, val run: () -> Unit)

@Composable
fun MenuSheet(items: List<MenuItem>, onClose: () -> Unit) {
    WebSheet("", onClose) {
        Column {
            items.forEachIndexed { i, it ->
                Row(
                    Modifier.fillMaxWidth().then(if (i == items.lastIndex) Modifier else Modifier.bottomLine()).clickable { onClose(); it.run() }.padding(horizontal = 4.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Ico(it.icon, 20.dp, if (it.danger) C.Red else C.Text)
                    Text(it.label, color = if (it.danger) C.Red else C.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(userId: Int, nav: NavController, mine: Boolean) {
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val u = rememberLoader(userId) { Net.obj("users/$userId") }
    val hl = rememberLoader(userId) { runCatching { Net.arr("users/$userId/highlights").objs() }.getOrDefault(emptyList()) }
    val allBadges = rememberLoader { runCatching { Net.arr("badges").objs() }.getOrDefault(emptyList()) }
    var tab by remember { mutableStateOf("posts") }
    var people by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var pwd by remember { mutableStateOf(false) }
    var badge by remember { mutableStateOf<JSONObject?>(null) }
    var following by remember(u.data) { mutableStateOf(u.data?.b("isFollowing") == true) }
    var followers by remember(u.data) { mutableStateOf(u.data?.i("followers") ?: 0) }
    val d = u.data
    if (d == null) { Box(Modifier.fillMaxSize(), Alignment.Center) { Spin() }; return }
    val me = userId == Session.id
    val st = d.o("streak")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        // .page-head.tight
        Row(Modifier.fillMaxWidth().padding(horizontal = PadX).padding(top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (me) Spacer(Modifier.size(42.dp)) else IconBtn("back", iconSize = 24.dp) { nav.popBackStack() }
            Text("@${d.s("username")}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconBtn(if (me) "sliders" else "more", iconSize = 24.dp) { menu = true }
        }
        Column(Modifier.padding(horizontal = PadX)) {
            // .ph
            Row(Modifier.padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Av(d.s("avatar"), d.s("name"), 92.dp)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceAround) {
                    PhStat("${num(d.d("posts"))}", "publicaciones", null)
                    PhStat(num(followers.toDouble()), "seguidores") { people = "followers" }
                    PhStat(num(d.d("following")), "seguidos") { people = "following" }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d.s("name"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                RoleTags(d.s("role"), d.b("creator"))
                if (d.s("status") == "pending") { Spacer(Modifier.width(6.dp)); Chip("Pendiente", color = C.Amber, small = true) }
                if (d.s("status") == "blocked") { Spacer(Modifier.width(6.dp)); Chip("Bloqueado", color = C.Red, small = true) }
            }
            if (d.s("bio").isNotBlank()) Text(d.s("bio"), color = Color(0xFFDDDDDD), fontSize = 14.5.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            val info = buildList {
                if (d.s("discipline").isNotBlank()) add("dumbbell" to d.s("discipline"))
                if (d.s("goal").isNotBlank()) add("flag" to d.s("goal"))
                if (d.d("weight") > 0) add("trend" to "${num(d.d("weight"))} kg" + (if (d.s("wcat").isNotBlank()) " · ${d.s("wcat")}" else ""))
                if (d.i("age") > 0) add("user" to "${d.i("age")} años")
                if (d.s("gender").isNotBlank()) add("users" to if (d.s("gender") == "M") "Hombre" else "Mujer")
                d.o("coach")?.let { add("shield" to "Coach: ${it.s("name")}") }
            }
            FlowRow(Modifier.padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                info.forEach { (ic, t) ->
                    Row(Modifier.clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ico(ic, 13.dp, C.Mut); Text(t, color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (me) {
                    Btn("Editar perfil", Modifier.weight(1f), kind = "ghost") { nav.navigate("editar") }
                    val ctx2 = androidx.compose.ui.platform.LocalContext.current
                    Btn("Compartir perfil", Modifier.weight(1f), kind = "ghost") {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, "Mira mi perfil en RADICAL CLUB: https://radicalapparel.club/app/#/u/${d.i("id")}") }
                        ctx2.startActivity(android.content.Intent.createChooser(send, "Compartir perfil").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } else {
                    Btn(if (following) "Siguiendo" else "Seguir", Modifier.weight(1f), kind = if (following) "ghost" else "primary") {
                        scope.launch { runCatching { Net.post("users/$userId/follow") }.onSuccess { following = it.b("following"); followers = it.i("followers") } }
                    }
                    Btn("Mensaje", Modifier.weight(1f), kind = "ghost") { nav.navigate("chat/$userId") }
                }
            }
            if (me) Btn("Mi rutina", Modifier.fillMaxWidth().padding(bottom = 14.dp), icon = "dumbbell") { nav.navigate("rutinas") }
            else if ((Session.isStaff || Session.isCoach) && d.s("status") == "active") Btn("Rutina de ${d.s("name").substringBefore(' ')}", Modifier.fillMaxWidth().padding(bottom = 14.dp), kind = "ghost", icon = "dumbbell") { nav.navigate("rutinas") }
            // .stat-row
            Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("flame", "${st?.i("current") ?: 0}", if (st?.i("current") == 1) "semana de racha" else "semanas de racha", Modifier.weight(1f))
                StatTile("star", num(d.d("season_points")), "puntos RADICAL", Modifier.weight(1f))
                StatTile("trophy", if (d.i("season_position") > 0) "#${d.i("season_position")}" else "–", "en el ranking", Modifier.weight(1f))
            }
        }
        // destacadas
        val hls = hl.data.orEmpty()
        if (hls.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(13.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            items(hls.size) { i ->
                val h = hls[i]
                Column(Modifier.width(68.dp).clickable { toast("Destacada: ${h.s("name")}") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(69.dp).background(Color(0xFF3A3A42), CircleShape), Alignment.Center) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(C.Bg), Alignment.Center) {
                            Box(Modifier.size(58.dp).clip(CircleShape).background(C.Card2), Alignment.Center) {
                                val s0 = h.a("stories").objs().firstOrNull()
                                if (s0 != null && s0.s("media_type") == "image") Img(s0.s("media"), Modifier.size(58.dp)) else Ico("star", 24.dp, C.Text)
                            }
                        }
                    }
                    Text(h.s("name"), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // insignias
        val bs = d.a("badges").objs()
        if (bs.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
            items(bs.size) { i ->
                val b = bs[i]
                Column(Modifier.width(74.dp).clickable { badge = b }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(C.Card2).border(1.5.dp, Color(0x66FF5A1F), CircleShape), Alignment.Center) { Text(b.s("icon"), fontSize = 24.sp) }
                    Text(b.s("name"), fontSize = 10.5.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, color = C.Mut, maxLines = 2)
                }
            }
        }
        // .ptabs
        Row(Modifier.padding(top = 6.dp).fillMaxWidth().background(Color(0xF20B0B0D)).bottomLine().drawBehind { drawLine(C.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }) {
            listOf(Triple("posts", "grid", "Publicaciones"), Triple("prs", "trophy", "PRs"), Triple("ach", "star", "Logros"), Triple("prog", "trend", "Progreso")).forEach { (k, ic, l) ->
                val on = tab == k
                Column(
                    Modifier.weight(1f).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { tab = k }
                        .drawBehind { if (on) drawLine(C.Orange, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx()) }.padding(top = 10.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) { Ico(ic, 22.dp, if (on) C.Orange else C.Mut2); Text(l, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (on) C.Text else C.Mut2) }
            }
        }
        Spacer(Modifier.height(12.dp))
        when (tab) {
            "posts" -> ProfilePosts(userId, me, nav)
            "prs" -> ProfilePrs(d, userId, me, nav)
            "ach" -> ProfileAch(d, allBadges.data.orEmpty()) { badge = it }
            "prog" -> ProfileProg(userId, me, nav)
        }
    }
    people?.let { which -> PeopleSheet(userId, which, nav) { people = null } }
    badge?.let { b ->
        val got = d.a("badges").objs().firstOrNull { it.s("code") == b.s("code") }
        val full = allBadges.data.orEmpty().firstOrNull { it.s("code") == b.s("code") } ?: b
        WebSheet("", { badge = null }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(full.s("icon"), fontSize = 72.sp, modifier = Modifier.graphicsLayer { alpha = if (got != null) 1f else .4f })
                Text(full.s("name"), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(full.s("description"), color = C.Mut, textAlign = TextAlign.Center)
                if (got != null) Chip("Conseguida el ${dayLabel(got.s("created_at"))}", icon = "check", color = C.Green) else Chip("Aún por desbloquear")
            }
        }
    }
    if (menu) {
        val items = buildList {
            if (me) {
                add(MenuItem("Editar perfil", "edit") { nav.navigate("editar") })
                add(MenuItem("Mi rutina", "dumbbell") { nav.navigate("rutinas") })
                if (Session.role == "user") add(MenuItem("Mi membresía", "wallet") { nav.navigate("membresia") })
                add(MenuItem("Biblioteca de ejercicios", "dumbbell") { nav.navigate("ejercicios") })
                add(MenuItem("Encuestas", "chart") { nav.navigate("encuestas") })
                add(MenuItem("Guardados", "bookmark") { nav.navigate("guardados") })
                add(MenuItem("Temporadas y campeones", "trophy") { nav.navigate("temporadas") })
                add(MenuItem("Cambiar contraseña", "lock") { pwd = true })
                if (Session.isStaff || Session.isCoach) add(MenuItem(if (Session.isStaff) "Panel de administración" else "Validar PRs de mis alumnos", "shield") { nav.navigate("admin") })
                add(MenuItem("Más opciones", "grid") { nav.navigate("mas") })
                add(MenuItem("Cerrar sesión", "logout", true) { scope.launch { Session.logout() } })
            } else {
                add(MenuItem("Compartir perfil", "send") { shareText(ctx, "https://radicalapparel.club/#/u/$userId") })
                add(MenuItem("Copiar enlace", "link") { copyText(ctx, "https://radicalapparel.club/#/u/$userId"); toast("Enlace copiado") })
                if (Session.isStaff) add(MenuItem("Administrar usuario", "shield") { nav.navigate("admin") })
            }
        }
        MenuSheet(items) { menu = false }
    }
    if (pwd) PasswordSheet { pwd = false }
}

private fun shareText(ctx: android.content.Context, t: String) {
    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, t), null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}
private fun copyText(ctx: android.content.Context, t: String) {
    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("enlace", t))
}

@Composable
private fun PhStat(v: String, l: String, onClick: (() -> Unit)?) {
    Column(Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold); Text(l, color = C.Mut, fontSize = 12.sp)
    }
}

@Composable
private fun StatTile(icon: String, v: String, l: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(horizontal = 6.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Ico(icon, 20.dp, C.Orange); Text(v, fontSize = 21.sp, fontWeight = FontWeight.Black); Text(l, color = C.Mut, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

// ----------------------------------------------------------------- pestañas
@Composable
private fun ProfilePosts(userId: Int, me: Boolean, nav: NavController) {
    val l = rememberLoader(userId) { Net.arr("users/$userId/posts").objs() }
    val ps = l.data
    if (ps == null) { Spin(); return }
    if (ps.isEmpty()) { WebEmpty("image", if (me) "Aún no has publicado" else "Sin publicaciones", if (me) "Toca Publicar y comparte tu entrenamiento" else ""); return }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        ps.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { p -> Tile(p, Modifier.weight(1f)) { nav.navigate("post/${p.i("id")}") } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Tile(p: JSONObject, modifier: Modifier, onClick: () -> Unit) {
    val k = p.s("kind"); val m = p.o("meta")
    Box(modifier.aspectRatio(1f).background(C.Card).clickable(onClick = onClick)) {
        if (p.s("media").isNotBlank() && p.s("media_type") != "video") Img(p.s("media"), Modifier.fillMaxSize())
        else if (p.s("media").isNotBlank()) {
            Box(Modifier.fillMaxSize().background(Color.Black))
            Ico("play", 16.dp, Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp))
        } else Column(
            Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x55FF5A1F), Color(0xFF0D0D10)), center = Offset(100f, 60f), radius = 420f)).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Ico(when (k) { "pr" -> "trophy"; "streak" -> "flame"; "workout" -> "dumbbell"; else -> "comment" }, 26.dp, C.Orange)
            val t = if (m != null && m.s("exercise").isNotBlank()) "${m.s("exercise")} ${m.s("value")}${m.s("unit")}" else p.s("text")
            Text(t.take(70), color = Color(0xFFDDDDDD), fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ProfilePrs(d: JSONObject, userId: Int, me: Boolean, nav: NavController) {
    val l = rememberLoader(userId) { Net.arr("prs/$userId").objs() }
    val prs = d.a("prs").objs()
    val best = prs.associate { it.s("code") to it.d("value") }
    val total = (best["squat"] ?: 0.0) + (best["bench"] ?: 0.0) + (best["deadlift"] ?: 0.0)
    Column(Modifier.padding(horizontal = PadX)) {
        if (me) Btn("Registrar nuevo PR", Modifier.fillMaxWidth(), icon = "plus") { nav.navigate("prs/$userId") }
        if (total > 0) Column(
            Modifier.padding(top = 12.dp, bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0x33FF5A1F), C.Card))).border(1.dp, Color(0x55FF5A1F), RoundedCornerShape(18.dp)).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("TOTAL (SENTADILLA + BANCA + PESO MUERTO)", color = C.Orange2, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.12.em, textAlign = TextAlign.Center)
            Row(verticalAlignment = Alignment.Bottom) { Text(num(total), fontSize = 46.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.04).em); Text(" kg", fontSize = 18.sp, color = C.Orange, modifier = Modifier.padding(bottom = 8.dp)) }
            if (d.d("weight") > 0) Text("${"%.1f".format(total / d.d("weight"))}× su peso corporal", color = C.Mut, fontSize = 12.5.sp)
        }
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            prs.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { x ->
                        val v = x.d("value")
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                            Text(x.s("name"), color = C.Mut, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (v > 0) num(v) else "–", color = if (v > 0) C.Text else C.Mut2, fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.03).em, modifier = Modifier.padding(top = 4.dp))
                            Text(if (v > 0) x.s("unit") else "sin registro", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        BlockHead("Historial")
        val list = l.data
        if (list == null) Spin() else if (list.isEmpty()) WebEmpty("trophy", "Sin PRs registrados", if (me) "Registra tu primer récord y gana puntos al validarse" else "")
        else ListCard {
            list.forEachIndexed { i, x ->
                ActRow(last = i == list.lastIndex) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(C.OrangeA), Alignment.Center) { Ico("trophy", 16.dp, C.Orange2) }
                    Column(Modifier.weight(1f)) {
                        Text(x.s("exercise"), fontWeight = FontWeight.Bold)
                        Text(dayLabel(x.s("created_at")) + (if (x.i("reps") > 1) " · ${x.i("reps")} reps" else "") + (if (x.s("note").isNotBlank()) " · " + x.s("note") else ""), color = C.Mut, fontSize = 12.5.sp)
                    }
                    when (x.s("status")) { "pending" -> Chip("Por validar", color = C.Amber, small = true); "rejected" -> Chip("Rechazado", color = C.Red, small = true) }
                    Text("${num(x.d("value"))} ${x.s("unit")}", color = C.Orange, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileAch(d: JSONObject, all: List<JSONObject>, onBadge: (JSONObject) -> Unit) {
    val st = d.o("streak") ?: return
    val week = st.o("thisWeek"); val days = week?.a("days")?.objs().orEmpty()
    val mine = d.a("badges").objs()
    Column(Modifier.padding(horizontal = PadX)) {
        Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("SEMANA ACTUAL", color = C.Mut, fontSize = 12.5.sp)
                        Text("${week?.i("trained") ?: 0} de ${st.i("goal")} entrenamientos", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 2.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico("flame", 20.dp, C.Orange); Text("${st.i("current")}", fontSize = 28.sp, fontWeight = FontWeight.Black); Text("semanas", color = C.Mut, fontSize = 11.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEachIndexed { i, dd ->
                        val on = dd.b("trained"); val today = dd.b("today")
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(DAYS.getOrElse(i) { "" }, color = if (today) C.Orange else C.Mut, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Box(
                                Modifier.width(38.dp).aspectRatio(1f).clip(CircleShape).then(if (on) Modifier.background(C.Grad) else Modifier.border(2.dp, if (today) C.Orange else C.Line2, CircleShape)),
                                Alignment.Center,
                            ) { if (on) Ico("check", 14.dp, Color.White, stroke = 2.6f) else Text("·", color = C.Mut2) }
                        }
                    }
                }
                Text(buildAnnotatedString {
                    append("Mejor racha histórica: "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append("${st.i("best")}") }
                    append(" sem · "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.Text)) { append("${st.i("totalWorkouts")}") }; append(" días entrenados")
                }, color = C.Mut, fontSize = 13.sp)
            }
        }
        val aw = d.a("awards").objs()
        if (aw.isNotEmpty()) {
            BlockHead("Trofeos de temporada")
            aw.chunked(2).forEach { r -> Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { a -> AwardTile(a.s("season"), AWARD[a.s("award")] ?: a.s("award"), Modifier.weight(1f)) }; if (r.size == 1) Spacer(Modifier.weight(1f))
            } }
        }
        Row(Modifier.padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Insignias", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold); Text("${mine.size} de ${all.size}", color = C.Mut, fontSize = 12.5.sp)
        }
        all.chunked(3).forEach { r ->
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { b ->
                    val got = mine.firstOrNull { it.s("code") == b.s("code") }
                    Column(
                        Modifier.weight(1f).graphicsLayer { alpha = if (got != null) 1f else .45f }.clip(RoundedCornerShape(16.dp))
                            .then(if (got != null) Modifier.background(Brush.verticalGradient(listOf(C.OrangeA, C.Card))).border(1.dp, Color(0x44FF5A1F), RoundedCornerShape(16.dp)) else Modifier.background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp)))
                            .clickable { onBadge(b) }.padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(b.s("icon"), fontSize = 34.sp); Text(b.s("name"), fontSize = 12.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(if (got != null) dayLabel(got.s("created_at")) else "Bloqueada", color = C.Mut, fontSize = 11.sp)
                    }
                }
                repeat(3 - r.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun AwardTile(small: String, title: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(C.Card2).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ico("trophy", 18.dp, C.Orange)
        Column { Text(small, color = C.Mut, fontSize = 11.sp); Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp) }
    }
}

@Composable
private fun ProfileProg(userId: Int, me: Boolean, nav: NavController) {
    val rows = rememberLoader(userId) { Net.arr("progress/$userId").objs() }
    val wos = rememberLoader(userId) { runCatching { Net.arr("workouts?user=$userId").objs() }.getOrDefault(emptyList()) }
    Column(Modifier.padding(horizontal = PadX)) {
        if (me) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Registrar progreso", Modifier.weight(1f), icon = "trend") { nav.navigate("progreso/$userId") }
            Btn("Entrenamiento", Modifier.weight(1f), kind = "ghost", icon = "dumbbell") { nav.navigate("entrenos") }
        }
        val r = rows.data
        if (r == null) { Spin(); return@Column }
        val pts = r.filter { it.d("weight") > 0 }.reversed()
        Spacer(Modifier.height(12.dp))
        if (pts.size >= 2) {
            val vals = pts.map { it.d("weight") }; val diff = vals.last() - vals.first()
            Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("PESO CORPORAL", color = C.Mut, fontSize = 12.5.sp); Text("${num(vals.last())} kg", fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.03).em) }
                        Tag("${if (diff > 0) "+" else ""}${"%.1f".format(diff)} kg", if (diff > 0) C.Orange else C.Green)
                    }
                    LineChart(vals, Modifier.fillMaxWidth().height(130.dp).padding(top = 8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(dayLabel(pts.first().s("date")), color = C.Mut, fontSize = 12.5.sp); Text(dayLabel(pts.last().s("date")), color = C.Mut, fontSize = 12.5.sp) }
                }
            }
        } else if (pts.size == 1) Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) { Column { Text("PESO CORPORAL", color = C.Mut, fontSize = 12.5.sp); Text("${num(pts[0].d("weight"))} kg", fontSize = 32.sp, fontWeight = FontWeight.Black); Text("Registra más semanas para ver tu evolución.", color = C.Mut, fontSize = 12.5.sp) } }
        BlockHead("Entrenamientos recientes")
        val w = wos.data
        if (w == null) Spin() else if (w.isEmpty()) WebEmpty("dumbbell", "Sin entrenamientos registrados", if (me) "Registra tus series, repeticiones y pesos" else "")
        else w.take(12).forEach { wo ->
            Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
                Column {
                    Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(wo.s("title")) }; withStyle(SpanStyle(color = C.Mut, fontSize = 12.5.sp)) { append(" · " + dayLabel(wo.s("date"))) } })
                    wo.a("sets").objs().forEach { s ->
                        Row(Modifier.fillMaxWidth().bottomLine().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.s("exercise"), fontSize = 14.5.sp, modifier = Modifier.weight(1f)); Text("${s.i("sets")}×${s.s("reps")}" + (if (s.d("weight") > 0) " · ${num(s.d("weight"))} kg" else ""), color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- hojas
@Composable
private fun PeopleSheet(userId: Int, which: String, nav: NavController, onClose: () -> Unit) {
    val l = rememberLoader(userId, which) { Net.arr("users/$userId/people/$which").objs() }
    WebSheet(if (which == "followers") "Seguidores" else "Seguidos", onClose) {
        val list = l.data
        if (list == null) Spin() else if (list.isEmpty()) WebEmpty("users", if (which == "followers") "Aún sin seguidores" else "No sigue a nadie todavía")
        else Column {
            list.forEach { p ->
                Row(Modifier.fillMaxWidth().clickable { onClose(); nav.navigate("user/${p.i("id")}") }.padding(horizontal = 4.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Av(p.s("avatar"), p.s("name"), 44.dp)
                    Column(Modifier.weight(1f)) { Text(p.s("name"), fontWeight = FontWeight.Bold); Text("@" + p.s("username"), color = C.Mut, fontSize = 12.5.sp) }
                }
            }
        }
    }
}

@Composable
private fun PasswordSheet(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var cur by remember { mutableStateOf("") }; var nxt by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    WebSheet("Cambiar contraseña", onClose) {
        Field("Contraseña actual", cur, { cur = it }, password = true)
        Field("Nueva contraseña (mín. 8)", nxt, { nxt = it }, password = true)
        Btn("Actualizar", Modifier.fillMaxWidth(), size = "lg", loading = busy, enabled = cur.isNotEmpty() && nxt.length >= 8) {
            busy = true
            scope.launch {
                try { Net.put("me/password", jsonOf("current" to cur, "next" to nxt)); toast("Contraseña actualizada"); onClose() } catch (e: ApiError) { toast(e.message ?: "", true) }
                busy = false
            }
        }
    }
}

// ----------------------------------------------------------------- temporadas
@Composable
fun SeasonsScreen(nav: NavController) {
    val l = rememberLoader { Net.obj("seasons") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        ScreenHeader("Temporadas", onBack = { nav.popBackStack() })
        val d = l.data
        if (d == null) { Spin(); return@Column }
        Column(Modifier.padding(horizontal = PadX)) {
            val c = d.o("current")
            if (c != null) Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag("En curso")
                    Text(c.s("name"), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp))
                    Text("${dayLabel(c.s("start_at"))} → ${dayLabel(c.s("end_at"))}", color = C.Mut)
                    RankRows(c.a("top").objs(), "pts", nav)
                }
            } else WebEmpty("trophy", "No hay temporada activa")
            BlockHead("Salón de campeones")
            val hist = d.a("history").objs()
            if (hist.isEmpty()) WebEmpty("trophy", "Aún no hay campeones", "Al terminar la primera temporada aparecerán aquí")
            hist.forEach { s ->
                Card(Modifier.padding(bottom = 14.dp).fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Chip("Finalizada")
                        Text(s.s("name"), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp))
                        Text("${dayLabel(s.s("start_at"))} → ${dayLabel(s.s("end_at"))}", color = C.Mut)
                        s.a("awards").objs().chunked(2).forEach { r -> Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            r.forEach { a -> AwardTile(AWARD[a.s("award")] ?: a.s("award"), if (a.s("team").isNotBlank()) "Equipo ${a.s("team")}" else a.s("name"), Modifier.weight(1f)) }
                            if (r.size == 1) Spacer(Modifier.weight(1f))
                        } }
                    }
                }
            }
        }
    }
}
