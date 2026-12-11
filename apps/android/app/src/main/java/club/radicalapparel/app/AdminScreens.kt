package club.radicalapparel.app

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Pestaña inicial del panel (usada por las pruebas de captura). */
var adminStartTab: String? = null

/** Panel del equipo: resumen, validaciones, usuarios, retos, temporadas, puntos, anuncios, tienda, pagos, insignias y reportes. */
@Composable
fun AdminScreen(nav: NavController) {
    var tab by remember { mutableStateOf(adminStartTab ?: if (Session.isStaff) "resumen" else "validar") }
    val tabs = buildList {
        if (Session.isStaff) add("resumen" to "Resumen")
        add("validar" to "Por validar")
        if (Session.isStaff) addAll(listOf("usuarios" to "Usuarios", "retos" to "Retos", "temporadas" to "Temporadas", "puntos" to "Puntos", "anuncios" to "Anuncios",
            "tienda" to "Tienda", "pagos" to "Pagos", "insignias" to "Insignias", "reportes" to "Reportes"))
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Panel del equipo", onBack = { nav.popBackStack() })
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs) { (k, n) -> Pill(n, selected = tab == k) { tab = k } }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.animation.AnimatedContent(
            tab, Modifier.fillMaxSize(), label = "admintab",
            transitionSpec = { (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 24 }) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
        ) { t ->
            when (t) {
                "resumen" -> AdminSummary { payStartTab = it; tab = "pagos" }
                "validar" -> AdminReview()
                "usuarios" -> AdminUsers(nav)
                "retos" -> AdminChallenges()
                "temporadas" -> AdminSeasons()
                "puntos" -> AdminSettings()
                "anuncios" -> AdminAnnouncements()
                "tienda" -> AdminStore()
                "pagos" -> AdminPayments()
                "insignias" -> AdminBadges()
                else -> AdminReports()
            }
        }
    }
}

@Composable
private fun AdminSummary(openPay: (String) -> Unit) {
    val l = rememberLoader { Net.obj("admin/dashboard") }
    val pay = rememberLoader { runCatching { Net.obj("pagos/admin/summary") }.getOrDefault(JSONObject()) }
    Load(l) { d ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            pay.data?.o("counts")?.let { c ->
                val pend = pay.data?.i("pending") ?: 0
                val alert = c.i("vencido") + c.i("por_vencer") + c.i("sin_pago") + pend
                if (alert > 0) item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Amber.copy(.12f)).border(1.dp, C.Amber.copy(.5f), RoundedCornerShape(16.dp))
                            .clickable { openPay(if (pend > 0) "revisar" else "miembros") }.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("💳 Cobros que necesitan atención", fontWeight = FontWeight.ExtraBold)
                        Text(buildList { if (c.i("vencido") > 0) add("${c.i("vencido")} vencidos"); if (c.i("por_vencer") > 0) add("${c.i("por_vencer")} por vencer"); if (c.i("sin_pago") > 0) add("${c.i("sin_pago")} sin pago"); if (pend > 0) add("$pend comprobantes por revisar") }.joinToString(" · "), color = C.Mut, fontSize = 13.5.sp)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBox("Activos", "${d.i("active")}", Modifier.weight(1f)); InfoBox("Pendientes", "${d.i("pending")}", Modifier.weight(1f)); InfoBox("Bloqueados", "${d.i("blocked")}", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBox("Posts", "${d.i("posts")}", Modifier.weight(1f)); InfoBox("Posts/sem", "${d.i("postsWeek")}", Modifier.weight(1f)); InfoBox("Reportes", "${d.i("openReports")}", Modifier.weight(1f))
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Por atender", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Muted("Resultados de retos: ${d.i("pendingEntries")}", size = 14); Muted("PRs: ${d.i("pendingPrs")}", size = 14); Muted("Pedidos nuevos: ${d.i("pendingOrders")}", size = 14); Muted("Cuentas por aprobar: ${d.i("pending")}", size = 14)
                    }
                }
            }
            d.o("challenge")?.let { c -> item { Card(Modifier.fillMaxWidth()) { Column { Tag("RETO ACTIVO"); Text(c.s("title"), fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp)); Muted("${c.i("participants")} participantes · ${endsIn(c.s("end_at"))}", size = 13) } } } }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        Text("Actividad de los últimos 7 días", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 12.dp))
                        val wk = d.a("week").objs()
                        StackedBars(
                            wk.map { runCatching { "LMXJVSD"[java.time.LocalDate.parse(it.s("date")).dayOfWeek.value - 1].toString() }.getOrDefault("·") },
                            listOf(BarSeries("Asistencias", C.Orange, wk.map { it.i("checkins") }), BarSeries("Entrenos", Color(0xFF3B82F6), wk.map { it.i("workouts") }), BarSeries("Posts", Color(0xFF22C55E), wk.map { it.i("posts") })),
                        )
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        Text("Más activos del mes", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 10.dp))
                        val top = d.a("top").objs(); val mx = (top.maxOfOrNull { it.i("score") } ?: 1).coerceAtLeast(1)
                        top.forEach { u ->
                            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Av(u.s("avatar"), u.s("name"), 34.dp); Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) { Text(u.s("name"), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1); ProgressBar(u.i("score") / mx.toFloat(), Modifier.padding(top = 4.dp)) }
                                Text("${u.i("score")}", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReview() {
    val scope = rememberCoroutineScope()
    val prs = rememberLoader { Net.arr("review/prs?status=pending").objs() }
    val entries = rememberLoader { if (Session.isStaff) Net.arr("admin/entries?status=pending").objs() else emptyList() }
    val users = rememberLoader { if (Session.isStaff) Net.arr("admin/users?status=pending").objs() else emptyList() }
    fun act(block: suspend () -> Unit, done: () -> Unit) { scope.launch { try { block(); done() } catch (e: ApiError) { toast(e.message ?: "", true) } } }
    LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
        val us = users.data.orEmpty(); val es = entries.data.orEmpty(); val ps = prs.data.orEmpty()
        if (us.isNotEmpty()) item { Section("Cuentas por aprobar (${us.size})") }
        items(us) { u ->
            Card(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Av(u.s("avatar"), u.s("name"), 44.dp); Spacer(Modifier.width(12.dp)); Column { Text(u.s("name"), fontWeight = FontWeight.ExtraBold); Muted("@${u.s("username")} · ${u.s("email")}", size = 12) } }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("Aprobar", filled = true) { act({ Net.put("admin/users/${u.i("id")}", jsonOf("status" to "active")) }) { toast("Cuenta aprobada"); users.load() } }
                        Pill("Rechazar") { act({ Net.put("admin/users/${u.i("id")}", jsonOf("status" to "blocked")) }) { users.load() } }
                    }
                }
            }
        }
        if (es.isNotEmpty()) item { Section("Resultados de retos (${es.size})") }
        items(es) { e ->
            Card(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Av(e.s("avatar"), e.s("name"), 40.dp); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(e.s("name"), fontWeight = FontWeight.ExtraBold); Muted(e.s("challenge"), size = 12) }; Text("${num(e.d("result"))} ${e.s("unit")}", fontWeight = FontWeight.Black, fontSize = 18.sp) }
                    if (e.s("note").isNotBlank()) Muted(e.s("note"), Modifier.padding(top = 6.dp), 13)
                    VideoLink(e.s("video"))
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("Validar", filled = true) { act({ Net.put("admin/entries/${e.i("id")}", jsonOf("status" to "approved")) }) { toast("Resultado validado"); entries.load() } }
                        Pill("Rechazar") { act({ Net.put("admin/entries/${e.i("id")}", jsonOf("status" to "rejected")) }) { entries.load() } }
                    }
                }
            }
        }
        if (ps.isNotEmpty()) item { Section("Récords por validar (${ps.size})") }
        items(ps) { p ->
            Card(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Av(p.s("avatar"), p.s("name"), 40.dp); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(p.s("name"), fontWeight = FontWeight.ExtraBold); Muted(p.s("exercise"), size = 12) }; Text("${num(p.d("value"))} ${p.s("unit")}", fontWeight = FontWeight.Black, fontSize = 18.sp) }
                    if (p.s("note").isNotBlank()) Muted(p.s("note"), Modifier.padding(top = 6.dp), 13)
                    VideoLink(p.s("video"))
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("Validar", filled = true) { act({ Net.put("review/prs/${p.i("id")}", jsonOf("status" to "approved")) }) { toast("PR validado"); prs.load() } }
                        Pill("Rechazar") { act({ Net.put("review/prs/${p.i("id")}", jsonOf("status" to "rejected")) }) { prs.load() } }
                    }
                }
            }
        }
        if (us.isEmpty() && es.isEmpty() && ps.isEmpty()) item { Empty("Todo al día. No hay nada por validar. 🎉") }
    }
}

@Composable
private fun VideoLink(path: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val u = media(path) ?: return
    Text("▶ Ver video", color = C.Orange, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).clickable {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    })
}

@Composable
private fun AdminUsers(nav: NavController) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    val l = rememberLoader { Net.arr("admin/users").objs() }
    Column(Modifier.fillMaxSize()) {
        Field("", q, { q = it }, Modifier.padding(horizontal = 16.dp), placeholder = "Buscar por nombre o usuario")
        Load(l) { us ->
            val shown = us.filter { q.isBlank() || (it.s("name") + it.s("username")).contains(q, ignoreCase = true) }
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                items(shown) { u ->
                    UserRow(u, sub = "@${u.s("username")} · ${u.s("role")} · ${u.s("status")}", trailing = {
                        if (u.s("role") != "owner" && u.i("id") != Session.id) {
                            val blocked = u.s("status") == "blocked"
                            Pill(if (blocked) "Activar" else "Bloquear") {
                                scope.launch { try { Net.put("admin/users/${u.i("id")}", jsonOf("status" to if (blocked) "active" else "blocked")); l.load() } catch (e: ApiError) { toast(e.message ?: "", true) } }
                            }
                        }
                    }) { nav.navigate("user/${u.i("id")}") }
                }
            }
        }
    }
}
