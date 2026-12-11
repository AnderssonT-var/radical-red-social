package club.radicalapparel.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

/** Ejecuta una acción de red mostrando el error en un aviso. */
private fun CoroutineScope.run(block: suspend () -> Unit, done: () -> Unit = {}) {
    launch { try { block(); done() } catch (e: ApiError) { toast(e.message ?: "Error", true) } catch (e: Exception) { toast("Sin conexión", true) } }
}

/** Formulario a pantalla completa. */
@Composable
private fun FormDialog(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(C.Bg)) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
                ScreenHeader(title, onBack = onClose)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            }
            Toaster()
        }
    }
}

@Composable
private fun Chips(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(options) { (k, n) -> Pill(n, selected = value == k) { onPick(k) } } }
}

private fun today(plus: Long = 0) = LocalDate.now().plusDays(plus).toString()

// ------------------------------------------------------------------ Retos
private val TYPES = listOf("max_reps" to "Máx. reps", "max_weight" to "Peso máx.", "max_pullups" to "Dominadas", "max_plank" to "Plancha", "weekly_volume" to "Volumen semanal", "most_workouts" to "Más entrenos")
private val CLASSES = listOf("gender" to "Por género", "general" to "General", "weight" to "Por peso")

@Composable
fun AdminChallenges() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("challenges") }
    var form by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Muted("Crea, finaliza y elimina retos.", Modifier.weight(1f)); Pill("+ Nuevo reto", filled = true) { form = true }
        }
        Load(l) { d ->
            val all = d.a("active").objs() + d.a("upcoming").objs() + d.a("past").objs()
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(all) { c ->
                    Card(Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(c.s("title"), fontWeight = FontWeight.ExtraBold); Muted("${c.i("participants")} participantes · ${c.i("points")} pts · ${endsIn(c.s("end_at"))}", size = 12) }
                                Tag(when (c.s("status")) { "active" -> "ACTIVO"; "upcoming" -> "PRÓXIMO"; else -> "TERMINADO" })
                            }
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (c.s("status") != "upcoming") Pill("Finalizar") { scope.run({ Net.post("admin/challenges/${c.i("id")}/finalize") }) { toast("Reto finalizado"); l.load() } }
                                Pill("Eliminar") { scope.run({ Net.delete("admin/challenges/${c.i("id")}") }) { toast("Reto eliminado"); l.load() } }
                            }
                        }
                    }
                }
                if (all.isEmpty()) item { Empty("Aún no hay retos.") }
            }
        }
    }
    if (form) ChallengeForm({ form = false }) { form = false; l.load() }
}

@Composable
private fun ChallengeForm(onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }; var desc by remember { mutableStateOf("") }; var ex by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("max_reps") }; var cls by remember { mutableStateOf("gender") }
    var weight by remember { mutableStateOf("") }; var points by remember { mutableStateOf("50") }; var prize by remember { mutableStateOf("") }
    var attempts by remember { mutableStateOf("1") }; var days by remember { mutableStateOf(7) }; var featured by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    FormDialog("Nuevo reto", onClose) {
        Field("Título", title, { title = it }, placeholder = "Reto Press de Pierna 120 kg")
        Field("Descripción", desc, { desc = it }, singleLine = false, minLines = 2)
        Field("Ejercicio", ex, { ex = it }, placeholder = "Prensa de pierna")
        Muted("Qué se mide"); Chips(TYPES, type) { type = it }
        Muted("Clasificación"); Chips(CLASSES, cls) { cls = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Peso (kg)", weight, { weight = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal)
            Field("Puntos", points, { points = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
            Field("Intentos", attempts, { attempts = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number)
        }
        Field("Premio", prize, { prize = it }, placeholder = "Mes de membresía gratis")
        Muted("Duración"); Chips(listOf(3, 7, 14, 30).map { "$it" to "$it días" }, "$days") { days = it.toInt() }
        Chips(listOf("1" to "Destacado", "0" to "Normal"), if (featured) "1" else "0") { featured = it == "1" }
        MorphButton("Crear reto", loading = busy, modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank()) {
            busy = true
            scope.run({
                Net.post("admin/challenges", jsonOf("title" to title, "description" to desc, "exercise" to ex, "type" to type, "classification" to cls, "weight" to weight,
                    "points" to (points.toIntOrNull() ?: 50), "attempts" to (attempts.toIntOrNull() ?: 1), "prize" to prize,
                    "start_at" to "${today()}T00:00:00", "end_at" to "${today(days.toLong())}T23:59:59", "featured" to if (featured) "1" else "0"))
            }) { toast("Reto creado y avisado a todos"); onSaved() }
            busy = false
        }
    }
}

// ------------------------------------------------------------------ Temporadas
@Composable
fun AdminSeasons() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("admin/dashboard") }
    var name by remember { mutableStateOf("") }; var weeks by remember { mutableStateOf(8) }
    Load(l) { d ->
        val s = d.o("season")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Tag(if (s != null) "TEMPORADA ACTUAL" else "SIN TEMPORADA")
                    if (s != null) {
                        Text(s.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
                        Muted("${s.s("start_at")} → ${s.s("end_at")}", size = 13)
                        Pill("Cerrar temporada", Modifier.padding(top = 12.dp)) { scope.run({ Net.post("admin/seasons/${s.i("id")}/close") }) { toast("Temporada cerrada"); l.load() } }
                    }
                }
            }
            H("Nueva temporada")
            Muted("Al crearla se cierra la actual y el ranking arranca de cero.")
            Field("Nombre", name, { name = it }, placeholder = "Temporada Verano")
            Chips(listOf(4, 8, 10, 12, 16).map { "$it" to "$it semanas" }, "$weeks") { weeks = it.toInt() }
            MorphButton("Crear temporada", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                scope.run({ Net.post("admin/seasons", jsonOf("name" to name, "start_at" to today(), "end_at" to today(weeks * 7L))) }) { toast("Temporada creada"); name = ""; l.load() }
            }
        }
    }
}

// ------------------------------------------------------------------ Puntos y gimnasio
@Composable
fun AdminSettings() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("admin/settings") }
    val keys = listOf(
        "points.attendance" to "Asistencia", "points.workout" to "Entreno registrado", "points.pr_validated" to "PR validado", "points.challenge_join" to "Unirse a un reto",
        "points.challenge_complete" to "Completar un reto", "points.challenge_win" to "Ganar un reto", "points.event" to "Asistir a un evento",
    )
    val extra = listOf("gym.name" to "Nombre del gimnasio", "store.whatsapp" to "WhatsApp de la tienda", "store.payment_info" to "Datos de pago de la tienda")
    val edits = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    Load(l) { d ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            H("Puntos por acción")
            keys.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (k, n) -> Field(n, edits[k] ?: d.s(k), { edits[k] = it.filter(Char::isDigit) }, Modifier.weight(1f), keyboard = KeyboardType.Number) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            H("Gimnasio y tienda")
            extra.forEach { (k, n) -> Field(n, edits[k] ?: d.s(k), { edits[k] = it }, singleLine = k != "store.payment_info", minLines = if (k == "store.payment_info") 3 else 1) }
            MorphButton("Guardar cambios", modifier = Modifier.fillMaxWidth(), enabled = edits.isNotEmpty()) {
                val body = JSONObject(); edits.forEach { (k, v) -> body.put(k, v) }
                scope.run({ Net.put("admin/settings", body) }) { toast("Configuración guardada"); edits.clear(); l.load() }
            }
        }
    }
}

// ------------------------------------------------------------------ Anuncios
private val KINDS = listOf("notice" to "Aviso", "promo" to "Promoción", "discount" to "Descuento", "event" to "Evento", "schedule" to "Horario", "closure" to "Cierre", "competition" to "Competencia")

@Composable
fun AdminAnnouncements() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("admin/announcements").objs() }
    var form by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Muted("Avisos, promociones y eventos para todos.", Modifier.weight(1f)); Pill("+ Nuevo", filled = true) { form = true }
        }
        Load(l) { rows ->
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { a ->
                    Card(Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Tag(KINDS.firstOrNull { it.first == a.s("kind") }?.second?.uppercase() ?: "AVISO"); Spacer(Modifier.width(8.dp)); Muted(ago(a.s("created_at")), size = 12)
                            }
                            Text(a.s("title"), fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
                            if (a.s("body").isNotBlank()) Muted(a.s("body"), Modifier.padding(top = 4.dp), 13, 3)
                            Pill("Eliminar", Modifier.padding(top = 10.dp)) { scope.run({ Net.delete("admin/announcements/${a.i("id")}") }) { toast("Anuncio eliminado"); l.load() } }
                        }
                    }
                }
                if (rows.isEmpty()) item { Empty("Aún no hay anuncios.") }
            }
        }
    }
    if (form) AnnouncementForm({ form = false }) { form = false; l.load() }
}

@Composable
private fun AnnouncementForm(onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("notice") }; var title by remember { mutableStateOf("") }; var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }; var story by remember { mutableStateOf(false) }
    FormDialog("Nuevo anuncio", onClose) {
        Chips(KINDS, kind) { kind = it }
        Field("Título", title, { title = it }, placeholder = "Mañana abrimos a las 6:00")
        Field("Mensaje", body, { body = it }, singleLine = false, minLines = 3)
        Chips(listOf("1" to "Fijar arriba", "0" to "Sin fijar"), if (pinned) "1" else "0") { pinned = it == "1" }
        Chips(listOf("1" to "Mostrar en historias", "0" to "Solo en inicio"), if (story) "1" else "0") { story = it == "1" }
        MorphButton("Publicar y avisar", modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank()) {
            scope.run({ Net.post("admin/announcements", jsonOf("kind" to kind, "title" to title, "body" to body, "pinned" to if (pinned) "1" else "0", "in_story" to if (story) "1" else "0")) }) { toast("Anuncio publicado"); onSaved() }
        }
    }
}

// ------------------------------------------------------------------ Tienda (pedidos)
private val ORDER_STATES = listOf("nuevo", "confirmado", "preparando", "listo", "entregado", "cancelado")

@Composable
fun AdminStore() {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("") }
    val l = rememberLoader(filter) { Net.arr("store/orders?all=1" + if (filter.isNotEmpty()) "&status=$filter" else "").objs() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(bottom = 6.dp)) { Chips(listOf("" to "Todos") + ORDER_STATES.map { it to it.replaceFirstChar(Char::uppercase) }, filter) { filter = it } }
        Load(l) { rows ->
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { o ->
                    Card(Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${o.s("product")}${if (o.s("size").isNotBlank()) " · talla ${o.s("size")}" else ""}", fontWeight = FontWeight.ExtraBold)
                                    Muted("${o.o("buyer")?.s("name").orEmpty()} · x${o.i("qty")} · ${money(o.d("price") * o.i("qty"))}", size = 12)
                                }
                                Tag(o.s("status").uppercase())
                            }
                            if (o.s("phone").isNotBlank()) Muted("Tel. ${o.s("phone")}", Modifier.padding(top = 4.dp), 12)
                            if (o.s("pay_status") == "revision") {
                                Muted("Comprobante en revisión", Modifier.padding(top = 6.dp), 12)
                                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill("Confirmar pago", filled = true) { scope.run({ Net.put("store/orders/${o.i("id")}/payment", jsonOf("action" to "confirm")) }) { toast("Pago confirmado"); l.load() } }
                                    Pill("Rechazar") { scope.run({ Net.put("store/orders/${o.i("id")}/payment", jsonOf("action" to "reject", "note" to "Comprobante no válido")) }) { l.load() } }
                                }
                            }
                            Box(Modifier.padding(top = 10.dp)) {
                                Chips(ORDER_STATES.map { it to it.replaceFirstChar(Char::uppercase) }, o.s("status")) { st ->
                                    if (st != o.s("status")) scope.run({ Net.put("store/orders/${o.i("id")}", jsonOf("status" to st)) }) { toast("Pedido: $st"); l.load() }
                                }
                            }
                        }
                    }
                }
                if (rows.isEmpty()) item { Empty("No hay pedidos con este filtro.") }
            }
        }
    }
}

// ------------------------------------------------------------------ Insignias
@Composable
fun AdminBadges() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("admin/badges").objs() }
    var form by remember { mutableStateOf(false) }
    var grantFor by remember { mutableStateOf<JSONObject?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Muted("Otorga insignias a los miembros.", Modifier.weight(1f)); Pill("+ Nueva", filled = true) { form = true }
        }
        Load(l) { rows ->
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { b ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b.s("icon").ifBlank { "🏅" }, fontSize = 30.sp); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { Text(b.s("name"), fontWeight = FontWeight.ExtraBold); Muted("${b.i("holders")} la tienen · ${b.s("description")}", size = 12, maxLines = 2) }
                            if (b.s("kind") == "manual") Pill("Otorgar") { grantFor = b }
                        }
                    }
                }
            }
        }
    }
    if (form) BadgeForm({ form = false }) { form = false; l.load() }
    grantFor?.let { b -> GrantDialog(b, { grantFor = null }) { grantFor = null; l.load() } }
}

@Composable
private fun BadgeForm(onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }; var desc by remember { mutableStateOf("") }; var icon by remember { mutableStateOf("🏅") }
    FormDialog("Nueva insignia", onClose) {
        Field("Icono (emoji)", icon, { icon = it.take(4) })
        Field("Nombre", name, { name = it }, placeholder = "Madrugador")
        Field("Descripción", desc, { desc = it }, placeholder = "Entrena antes de las 6:00")
        MorphButton("Crear insignia", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
            scope.run({ Net.post("admin/badges", jsonOf("name" to name, "description" to desc, "icon" to icon)) }) { toast("Insignia creada"); onSaved() }
        }
    }
}

@Composable
private fun GrantDialog(badge: JSONObject, onClose: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    val us = rememberLoader { Net.arr("admin/users?status=active").objs() }
    FormDialog("Otorgar ${badge.s("name")}", onClose) {
        Field("", q, { q = it }, placeholder = "Buscar miembro")
        Load(us, Modifier.fillMaxWidth().height(520.dp)) { all ->
            LazyColumn {
                items(all.filter { q.isBlank() || (it.s("name") + it.s("username")).contains(q, true) }.take(40)) { u ->
                    UserRow(u, sub = "@${u.s("username")}", trailing = { Pill("Dar", filled = true) { scope.run({ Net.post("admin/badges/${badge.i("id")}/grant", jsonOf("user_id" to u.i("id"))) }) { toast("Insignia otorgada a ${u.s("name")}"); onDone() } } }) {}
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Reportes
@Composable
fun AdminReports() {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.arr("admin/reports").objs() }
    Load(l) { rows ->
        LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rows) { r ->
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) { Tag(r.s("target_type").uppercase()); Spacer(Modifier.width(8.dp)); Muted("por ${r.s("reporter")} · ${ago(r.s("created_at"))}", size = 12) }
                        if (r.s("reason").isNotBlank()) Text(r.s("reason"), Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Muted("“${r.s("preview")}”", Modifier.padding(top = 4.dp), 13, 4)
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (r.s("target_type") in listOf("post", "comment", "story")) Pill("Borrar contenido", filled = true) { scope.run({ Net.put("admin/reports/${r.i("id")}", jsonOf("action" to "delete")) }) { toast("Contenido borrado"); l.load() } }
                            Pill("Descartar") { scope.run({ Net.put("admin/reports/${r.i("id")}", jsonOf()) }) { l.load() } }
                        }
                    }
                }
            }
            if (rows.isEmpty()) item { Empty("Sin reportes abiertos. 🎉") }
        }
    }
}

// ------------------------------------------------------------------ Pagos de membresía
@Composable
fun AdminPayments() {
    val scope = rememberCoroutineScope()
    val sum = rememberLoader { Net.obj("pagos/admin/summary") }
    val q = rememberLoader { Net.obj("pagos/admin/payments?status=pending") }
    fun cur(c: Long, sym: String) = "$sym${"%.2f".format(c / 100.0)}"
    LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sum.data?.let { d ->
            val sym = d.s("symbol"); val c = d.o("counts")
            item {
                Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Donut(d.i("collection") / 100f, "${d.i("collection")}%", "cobrado")
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Muted("Ingresos del mes", size = 12); Text(cur(d.o("income_month")?.l("s") ?: 0, sym), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Muted("Por cobrar ${cur(d.l("owed_c"), sym)}", Modifier.padding(top = 4.dp), 12)
                        }
                    }
                }
            }
            if (c != null) item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoBox("Al día", "${c.i("al_dia")}", Modifier.weight(1f)); InfoBox("Por vencer", "${c.i("por_vencer")}", Modifier.weight(1f))
                    InfoBox("Vencidos", "${c.i("vencido")}", Modifier.weight(1f)); InfoBox("Sin pago", "${c.i("sin_pago")}", Modifier.weight(1f))
                }
            }
        }
        item { Section("Comprobantes por revisar") }
        val items = q.data?.a("items")?.objs().orEmpty(); val sym = q.data?.s("symbol").orEmpty()
        items(items) { p ->
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Av(p.o("user")?.s("avatar"), p.o("user")?.s("name").orEmpty(), 40.dp); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(p.o("user")?.s("name").orEmpty(), fontWeight = FontWeight.ExtraBold); Muted("${p.s("plan_name")} · ${p.s("method")} · ${p.s("paid_on")}", size = 12) }
                        Text(cur(p.l("amount_c"), sym), fontWeight = FontWeight.Black, fontSize = 17.sp)
                    }
                    if (p.b("dup")) Text("⚠ Posible comprobante repetido", Modifier.padding(top = 6.dp), color = C.Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    ProofLink(p.s("proof"))
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Aprobar", filled = true) { scope.run({ Net.post("pagos/admin/payments/${p.i("id")}/approve", jsonOf()) }) { toast("Pago aprobado"); q.load(); sum.load() } }
                        Pill("Rechazar") { scope.run({ Net.post("pagos/admin/payments/${p.i("id")}/reject", jsonOf("reason" to "Comprobante no válido")) }) { q.load() } }
                    }
                }
            }
        }
        if (q.data != null && items.isEmpty()) item { Empty("Todo revisado. No hay comprobantes pendientes.") }
    }
}

@Composable
private fun ProofLink(path: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val u = media(path) ?: return
    Text("Ver comprobante", color = C.Orange, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).androidxClick {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    })
}

private fun Modifier.androidxClick(f: () -> Unit) = this.then(Modifier.clickable { f() })
