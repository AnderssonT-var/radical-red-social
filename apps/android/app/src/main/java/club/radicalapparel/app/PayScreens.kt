package club.radicalapparel.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ======================================================================= utilidades de pagos
private fun cur(c: Long, sym: String) = sym + String.format(Locale.US, "%.2f", c / 100.0)
private fun val2(c: Long?) = if (c == null) "" else String.format(Locale.US, "%.2f", c / 100.0)
private fun today() = LocalDate.now().toString()
private fun fdate(s: String?): String = try {
    if (s.isNullOrBlank()) "—" else LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es")))
} catch (e: Exception) { s.orEmpty() }

private fun leftTxt(left: Int?): String = when {
    left == null -> ""
    left < 0 -> "venció hace ${-left} día${if (left == -1) "" else "s"}"
    left == 0 -> "vence hoy"
    else -> "quedan $left día${if (left == 1) "" else "s"}"
}

private val STATE = mapOf(
    "al_dia" to ("Al día" to C.Green), "por_vencer" to ("Por vencer" to C.Amber), "vencido" to ("Vencido" to C.Red),
    "sin_pago" to ("Sin pago" to C.Red), "exento" to ("Exento" to C.Mut),
)
private val PSTATUS = mapOf("pending" to ("En revisión" to C.Amber), "approved" to ("Aprobado" to C.Green), "rejected" to ("Rechazado" to C.Red), "void" to ("Anulado" to C.Mut))

@Composable
private fun StateTag(k: String) { val (t, c) = STATE[k] ?: (k to C.Mut); Tag(t, c) }

private fun planLbl(p: JSONObject, sym: String): String {
    val d = p.i("dur"); val u = if (p.s("unit") == "days") (if (d == 1) "día" else "$d días") else (if (d == 1) "mes" else "$d meses")
    return "${p.s("name")} · ${cur(p.l("price_c"), sym)} / $u"
}

private fun CoroutineScope2.go(block: suspend () -> Unit, done: () -> Unit = {}) {
    launch { try { block(); done() } catch (e: ApiError) { toast(e.message ?: "Error", true) } catch (e: Exception) { toast("No se pudo completar", true) } }
}
private typealias CoroutineScope2 = kotlinx.coroutines.CoroutineScope

@Composable
private fun SheetBody(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun Label(t: String) { Text(t, color = C.Mut, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp)
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Orange))
    }
}

// ======================================================================= Miembro: Mi membresía
@Composable
fun MembershipScreen(nav: NavController) {
    val l = rememberLoader { Net.obj("pagos/me") }
    var upload by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 130.dp)) {
        ScreenHeader("Mi membresía", onBack = { nav.popBackStack() })
        val d = l.data
        if (d == null) { Spin(); return@Column }
        val cfg = d.o("config")!!; val st = d.o("status")!!; val sym = cfg.s("symbol")
        val state = st.s("state"); val plans = d.a("plans").objs()
        Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!st.b("applies")) { WebEmpty("wallet", "Tu cuenta no tiene membresía", "El pago mensual aplica a los miembros del gimnasio"); return@Column }
            val tone = (STATE[state]?.second ?: C.Mut)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, tone.copy(.55f), RoundedCornerShape(18.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StateTag(state); Spacer(Modifier.weight(1f))
                    Text(cur(st.l("price_c"), sym), fontWeight = FontWeight.Black, fontSize = 22.sp, color = C.Orange)
                }
                val until = st.s("until"); val left = if (st.hasVal("left")) st.i("left") else null
                Text(
                    when {
                        state == "exento" -> "Membresía sin costo"
                        until.isNotBlank() -> (if (state == "vencido") "Venció el " else "Vigente hasta el ") + fdate(until)
                        else -> "Aún no registras un pago"
                    }, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    when { state == "exento" -> "No necesitas pagar."; until.isNotBlank() -> leftTxt(left).replaceFirstChar { it.uppercase() }; else -> "Sube tu comprobante para activar tu membresía." },
                    color = C.Mut, fontSize = 14.sp,
                )
                if (state == "vencido" || state == "sin_pago") Text("Tu membresía no está activa. Renueva para seguir entrenando.", color = C.Red, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                if (st.i("pending") > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ico("clock", 14.dp, C.Amber); Text("Tienes ${st.i("pending")} comprobante${if (st.i("pending") > 1) "s" else ""} en revisión", color = C.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                st.o("last_rejected")?.takeIf { st.i("pending") == 0 && state != "al_dia" }?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ico("x", 14.dp, C.Red); Text("Tu último comprobante fue rechazado: ${it.s("reason")}", color = C.Red, fontSize = 13.sp)
                    }
                }
            }
            if (state != "exento") Card(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cómo pagar", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(cfg.s("instructions").ifBlank { "Pregunta en recepción cómo realizar tu pago." }, color = C.Mut, fontSize = 14.sp, lineHeight = 20.sp)
                    Btn("Subir comprobante", Modifier.fillMaxWidth(), size = "lg", icon = "camera") { upload = true }
                }
            }
            BlockHead("Historial")
            val pays = d.a("payments").objs()
            if (pays.isEmpty()) WebEmpty("wallet", "Sin pagos todavía")
            pays.forEach { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cur(p.l("amount_c"), sym), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            val (t, c) = PSTATUS[p.s("status")] ?: (p.s("status") to C.Mut); Tag(t, c)
                        }
                        Text("${p.s("plan_name").ifBlank { "Pago" }} · ${p.s("method").ifBlank { "—" }} · ${fdate(p.s("paid_on"))}" +
                            (if (p.s("status") == "approved") " · cubre ${fdate(p.s("period_start"))} → ${fdate(p.s("period_end"))}" else ""), color = C.Mut, fontSize = 12.5.sp, lineHeight = 17.sp)
                        if (p.s("status") == "rejected" && p.s("reject_reason").isNotBlank()) Text(p.s("reject_reason"), color = C.Red, fontSize = 12.5.sp)
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            media(p.s("proof"))?.let { u ->
                                Text("Ver comprobante", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable {
                                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                })
                            }
                            if (p.s("status") == "approved") Text("Recibo ${p.s("no")}", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable {
                                scope.go({ receipt = Net.obj("pagos/receipt/${p.i("id")}") })
                            })
                            if (p.s("status") == "pending") Text("Cancelar", color = C.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable {
                                scope.go({ Net.post("pagos/${p.i("id")}/cancel") }) { l.load() }
                            })
                        }
                    }
                }
            }
        }
        if (upload) UploadProofSheet(d, onClose = { upload = false }) { upload = false; l.load() }
        receipt?.let { r -> ReceiptSheet(r) { receipt = null } }
    }
}

@Composable
private fun UploadProofSheet(d: JSONObject, onClose: () -> Unit, onSent: () -> Unit) {
    val scope = rememberCoroutineScope()
    val cfg = d.o("config")!!; val st = d.o("status")!!; val sym = cfg.s("symbol"); val plans = d.a("plans").objs()
    var plan by remember { mutableStateOf(st.i("plan_id").takeIf { it > 0 } ?: plans.firstOrNull()?.i("id") ?: 0) }
    var amount by remember { mutableStateOf(val2(st.l("price_c"))) }
    var method by remember { mutableStateOf(cfg.a("methods").strs().firstOrNull() ?: "Transferencia") }
    var paidOn by remember { mutableStateOf(today()) }
    var ref by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) proof = it }
    WebSheet("Subir comprobante", onClose) {
        SheetBody {
            if (plans.size > 1) { Label("Plan"); SelectBox(plan.toString(), plans.map { it.i("id").toString() to planLbl(it, sym) }, Modifier.fillMaxWidth()) { plan = it.toInt(); plans.firstOrNull { p -> p.i("id") == plan }?.let { p -> amount = val2(p.l("price_c")) } } }
            Field("Monto pagado ($sym)", amount, { amount = it }, keyboard = KeyboardType.Decimal)
            Label("Método"); ChipRow(cfg.a("methods").strs().map { it to it }, method, pad = 0.dp) { method = it }
            Field("Fecha del pago (AAAA-MM-DD)", paidOn, { paidOn = it })
            Field("N.º de referencia (opcional)", ref, { ref = it })
            Field("Nota (opcional)", note, { note = it })
            Btn(if (proof == null) "Elegir foto del comprobante" else "✓ Comprobante adjunto — cambiar", Modifier.fillMaxWidth(), kind = "ghost", icon = "image") { pick.launch("image/*") }
            Btn("Enviar comprobante", Modifier.fillMaxWidth(), size = "lg", loading = busy, enabled = proof != null && amount.isNotBlank()) {
                busy = true
                scope.launch {
                    try {
                        Net.multipart("POST", "pagos/submit", mapOf("plan_id" to "$plan", "amount" to amount.replace(',', '.'), "method" to method, "paid_on" to paidOn, "reference" to ref, "note" to note), "proof", proof)
                        toast("Comprobante enviado. Te avisaremos al revisarlo"); onSent()
                    } catch (e: ApiError) { toast(e.message ?: "", true) } catch (e: Exception) { toast("No se pudo enviar", true) }
                    busy = false
                }
            }
        }
    }
}

@Composable
private fun ReceiptSheet(r: JSONObject, onClose: () -> Unit) {
    val sym = r.s("symbol"); val ctx = androidx.compose.ui.platform.LocalContext.current
    WebSheet("Recibo de pago", onClose) {
        Text(r.s("gym"), fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text("Recibo ${r.s("no")}", color = C.Mut, fontSize = 13.sp)
        Kv("user", "Miembro", r.o("user")?.s("name").orEmpty())
        Kv("tag", "Concepto", r.s("plan_name").ifBlank { "Membresía" })
        Kv("wallet", "Monto", cur(r.l("amount_c"), sym))
        Kv("send", "Método", r.s("method").ifBlank { "—" } + if (r.s("reference").isNotBlank()) " · ${r.s("reference")}" else "")
        Kv("calendar", "Fecha de pago", fdate(r.s("paid_on")))
        Kv("clock", "Periodo cubierto", "${fdate(r.s("period_start"))} → ${fdate(r.s("period_end"))}")
        Btn("Compartir recibo", Modifier.fillMaxWidth(), kind = "ghost", icon = "link") {
            val txt = "RECIBO ${r.s("no")} · ${r.s("gym")}\n${r.o("user")?.s("name").orEmpty()}\n${r.s("plan_name")} · ${cur(r.l("amount_c"), sym)}\nPagado: ${fdate(r.s("paid_on"))}\nCubre: ${fdate(r.s("period_start"))} → ${fdate(r.s("period_end"))}"
            val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, txt) }
            ctx.startActivity(android.content.Intent.createChooser(i, "Compartir recibo").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

// ======================================================================= Aviso en el inicio + aviso destacado
@Composable
fun PayBanner(nav: NavController) {
    val l = rememberLoader { Net.obj("pagos/banner") }
    val b = l.data ?: return
    if (!b.b("applies") || b.s("state") == "al_dia" || b.s("state") == "exento") return
    val state = b.s("state"); val left = if (b.hasVal("left")) b.i("left") else 0
    val pending = b.i("pending") > 0
    val (title, sub, tone) = when {
        pending -> Triple("Comprobante en revisión", "Te avisaremos cuando lo aprueben", C.Amber)
        state == "por_vencer" -> Triple(if (left == 0) "Tu membresía vence hoy" else "Tu membresía vence en $left día${if (left == 1) "" else "s"}", "Toca para renovar y subir tu comprobante", C.Amber)
        state == "vencido" -> Triple("Tu membresía terminó", "Venció el ${fdate(b.s("until"))}. Toca para renovar", C.Red)
        else -> Triple("Activa tu membresía", "Aún no registras tu pago. Toca para subir tu comprobante", C.Red)
    }
    Row(
        Modifier.padding(horizontal = PadX).padding(bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tone.copy(.12f)).border(1.dp, tone.copy(.5f), RoundedCornerShape(16.dp))
            .clickable { nav.navigate("membresia") }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Ico("wallet", 22.dp, tone)
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp); Text(sub, color = C.Mut, fontSize = 13.sp, lineHeight = 17.sp) }
        Ico("chevR", 18.dp, C.Mut)
    }
    // aviso destacado una vez por sesión cuando ya terminó o vence hoy/mañana
    var gate by remember { mutableStateOf(!pending && !payGateShown && (state == "vencido" || state == "sin_pago" || (state == "por_vencer" && left <= 1))) }
    if (gate) {
        LaunchedEffect(Unit) { payGateShown = true }
        WebSheet(title, { gate = false }) {
            Text(sub, color = C.Mut, fontSize = 15.sp, lineHeight = 21.sp)
            Btn("Renovar y subir comprobante", Modifier.fillMaxWidth(), size = "lg", icon = "camera") { gate = false; nav.navigate("membresia") }
            Btn("Más tarde", Modifier.fillMaxWidth(), kind = "ghost") { gate = false }
        }
    }
}
private var payGateShown = false

// ======================================================================= Panel del equipo: Pagos
/** Subpestaña inicial (pruebas de captura). */
var payStartTab: String? = null

@Composable
fun AdminPayments() {
    var tab by remember { mutableStateOf(payStartTab ?: "resumen") }
    var filter by remember { mutableStateOf("") }
    val owner = Session.user?.s("role") == "owner"
    val tabs = buildList { add("resumen" to "Resumen"); add("revisar" to "Por revisar"); add("miembros" to "Miembros"); add("pagos" to "Pagos"); if (owner) add("planes" to "Planes y ajustes") }
    Column(Modifier.fillMaxSize()) {
        Seg(tabs, tab, Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState())) { tab = it }
        Spacer(Modifier.height(10.dp))
        when (tab) {
            "resumen" -> PaySummary(go = { f -> filter = f; tab = "miembros" }, review = { tab = "revisar" })
            "revisar" -> PayQueue()
            "miembros" -> PayMembers(filter) { filter = it }
            "pagos" -> PayHistory(owner)
            else -> PayPlans()
        }
    }
}

@Composable
private fun Kpi(icon: String, value: String, label: String, modifier: Modifier = Modifier, hot: Boolean = false, onClick: (() -> Unit)? = null) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (hot) C.OrangeA else C.Card).border(1.dp, if (hot) C.Orange.copy(.5f) else C.Line, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Ico(icon, 18.dp, C.Orange); Text(value, fontWeight = FontWeight.Black, fontSize = 20.sp); Text(label, color = C.Mut, fontSize = 11.5.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun MemberMini(m: JSONObject, sym: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Av(m.s("avatar"), m.s("name"), 36.dp)
        Column(Modifier.weight(1f)) {
            Text(m.s("name"), fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Text("${leftTxt(if (m.hasVal("left")) m.i("left") else null).ifBlank { "Sin pagos" }} · ${fdate(m.s("until"))}", color = C.Mut, fontSize = 12.5.sp)
        }
        Text(cur(m.l("price_c"), sym), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun PaySummary(go: (String) -> Unit, review: () -> Unit) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader { Net.obj("pagos/admin/summary") }
    var manual by remember { mutableStateOf(false) }
    var init by remember { mutableStateOf(false) }
    var member by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val d = l.data
        if (d == null) { Spin(); return@Column }
        val sym = d.s("symbol"); val c = d.o("counts")!!
        val prev = d.o("income_prev")!!.l("s"); val now = d.o("income_month")!!.l("s")
        val delta = if (prev > 0) ((now - prev) * 100.0 / prev).toInt() else null
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi("wallet", cur(now, sym), "Ingresos del mes" + (delta?.let { " · ${if (it >= 0) "+" else ""}$it%" } ?: ""), Modifier.weight(1f), hot = true)
            Kpi("chart", cur(d.o("income_year")!!.l("s"), sym), "Ingresos del año", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi("clock", cur(d.l("owed_c"), sym), "Por cobrar (vencidos y por vencer)", Modifier.weight(1f))
            Kpi("users", "${d.i("collection")}%", "Cobranza del mes · ${d.i("paid_this_month")}/${c.i("total") - c.i("exento")}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("al_dia", "por_vencer", "vencido", "sin_pago").forEach { k ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp)).clickable { go(k) }.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(STATE[k]?.first.orEmpty(), color = STATE[k]?.second ?: C.Mut, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1); Text("${c.i(k)}", fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
            }
        }
        if (d.i("pending") > 0) Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Amber.copy(.12f)).border(1.dp, C.Amber.copy(.5f), RoundedCornerShape(16.dp)).clickable { review() }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Ico("clock", 20.dp, C.Amber)
            Column(Modifier.weight(1f)) { Text("${d.i("pending")} comprobante${if (d.i("pending") > 1) "s" else ""} por revisar", fontWeight = FontWeight.ExtraBold); Text("Toca para aprobar o rechazar", color = C.Mut, fontSize = 13.sp) }
            Ico("chevR", 18.dp, C.Mut)
        }
        Card(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ingresos por mes", fontWeight = FontWeight.ExtraBold)
                val months = d.a("months").objs(); val mx = (months.maxOfOrNull { it.l("total_c") } ?: 1L).coerceAtLeast(1L)
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    months.forEach { m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height((88f * m.l("total_c") / mx).coerceAtLeast(2f).dp).clip(RoundedCornerShape(4.dp)).background(if (m.s("m") == d.s("month")) C.Orange else C.Orange.copy(.45f)))
                            Text(m.s("m").takeLast(2), color = C.Mut, fontSize = 9.sp)
                        }
                    }
                }
                Text("Total histórico: ${cur(d.o("income_total")!!.l("s"), sym)} · Esperado si todos pagan: ${cur(d.l("expected_c"), sym)}", color = C.Mut, fontSize = 12.sp)
            }
        }
        for ((key, title, seg) in listOf(Triple("upcoming", "Por vencer · ${c.i("por_vencer")}", "por_vencer"), Triple("overdue", "Vencidos · ${c.i("vencido")}", "vencido"))) {
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Text("Ver todos", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { go(seg) }.padding(4.dp))
                    }
                    val rows = d.a(key).objs()
                    if (rows.isEmpty()) Text(if (seg == "vencido") "Sin vencidos" else "Nadie por vencer 🎉", color = C.Mut, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                    rows.forEach { m -> MemberMini(m, sym) { member = m.i("id") } }
                    if (rows.isNotEmpty()) Btn("Recordar a todos", Modifier.padding(top = 8.dp).fillMaxWidth(), kind = "ghost", size = "sm", icon = "bell") {
                        scope.go({ val r = Net.post("pagos/admin/remind", jsonOf("segment" to seg)); toast("Recordatorio enviado a ${r.i("n")}") })
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Este mes por método", fontWeight = FontWeight.ExtraBold)
                val ms = d.a("methods").objs()
                if (ms.isEmpty()) Text("Sin ingresos este mes", color = C.Mut, fontSize = 14.sp)
                ms.forEach { m ->
                    val frac = if (now > 0) m.l("total_c").toFloat() / now else 0f
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(m.s("method"), Modifier.width(92.dp), fontSize = 13.sp, maxLines = 1)
                        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(C.Card2)) { Box(Modifier.fillMaxWidth(frac.coerceIn(0.02f, 1f)).height(8.dp).clip(CircleShape).background(C.Orange)) }
                        Text(cur(m.l("total_c"), sym), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Registrar pago", Modifier.weight(1f), size = "sm", icon = "plus") { manual = true }
            Btn("Inicializar miembros", Modifier.weight(1f), size = "sm", kind = "ghost") { init = true }
        }
    }
    if (manual) ManualPaySheet(null, { manual = false }) { manual = false; l.load() }
    if (init) InitSheet({ init = false }) { init = false; l.load() }
    member?.let { id -> MemberSheet(id, { member = null }) { l.load() } }
}

@Composable
private fun InitSheet(onClose: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var until by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    WebSheet("Inicializar miembros", onClose) {
        Text("Asigna una fecha de vencimiento a los miembros que aún no tienen ninguna (para arrancar con los socios que ya pagaron).", color = C.Mut, fontSize = 14.sp, lineHeight = 20.sp)
        Field("Vigentes hasta (AAAA-MM-DD)", until, { until = it })
        Btn("Aplicar", Modifier.fillMaxWidth(), size = "lg") { scope.go({ val r = Net.post("pagos/admin/init", jsonOf("until" to until)); toast("Listo: ${r.i("n")} miembros") }) { onDone() } }
    }
}

// ---- comprobantes por revisar
@Composable
private fun PayCard(p: JSONObject, sym: String, queue: Boolean, owner: Boolean, onChange: () -> Unit) {
    val scope = rememberCoroutineScope()
    var approve by remember { mutableStateOf(false) }
    var reject by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<JSONObject?>(null) }
    val u = p.o("user")
    Card(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Av(u?.s("avatar"), u?.s("name").orEmpty(), 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(u?.s("name").orEmpty(), fontWeight = FontWeight.Bold)
                    Text("${fdate(p.s("paid_on"))} · ${p.s("method").ifBlank { "—" }}" + if (p.s("reference").isNotBlank()) " · ref ${p.s("reference")}" else "", color = C.Mut, fontSize = 12.5.sp)
                }
                Text(cur(p.l("amount_c"), sym), fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
            if (p.b("dup")) Text("⚠ Posible duplicado: otro pago comparte referencia o imagen", color = C.Red, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Text(p.s("plan_name") + (if (p.s("status") == "approved") " · ${p.s("no")} · cubre ${fdate(p.s("period_start"))} → ${fdate(p.s("period_end"))}${if (p.s("source") == "manual") " · manual" else ""}" else "") +
                (if (p.s("note").isNotBlank()) " · “${p.s("note")}”" else "") + (if (p.s("reject_reason").isNotBlank() && p.s("status") != "approved") " · ${p.s("reject_reason")}" else ""), color = C.Mut, fontSize = 12.5.sp, lineHeight = 17.sp)
            if (p.s("proof").isNotBlank()) Img(p.s("proof"), Modifier.fillMaxWidth().heightIn(max = 240.dp).height(200.dp).clip(RoundedCornerShape(12.dp)).background(C.Card2), androidx.compose.ui.layout.ContentScale.Fit)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (queue) { Btn("Aprobar", size = "sm") { approve = true }; Btn("Rechazar", size = "sm", kind = "ghost") { reject = true } }
                else {
                    val (t, c) = PSTATUS[p.s("status")] ?: (p.s("status") to C.Mut); Tag(t, c)
                    if (p.s("status") == "approved") {
                        Text("Recibo", color = C.Orange2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { scope.go({ receipt = Net.obj("pagos/receipt/${p.i("id")}") }) }.padding(4.dp))
                        if (owner) Text("Anular", color = C.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { scope.go({ Net.post("pagos/admin/payments/${p.i("id")}/void", jsonOf()); toast("Pago anulado") }) { onChange() } }.padding(4.dp))
                    }
                }
            }
        }
    }
    if (approve) {
        var amount by remember { mutableStateOf(val2(p.l("amount_c"))) }
        WebSheet("Aprobar pago", { approve = false }) {
            Text("${u?.s("name").orEmpty()} · ${p.s("plan_name")}", color = C.Mut, fontSize = 14.sp)
            Field("Monto confirmado ($sym)", amount, { amount = it }, keyboard = KeyboardType.Decimal)
            Btn("Aprobar y activar membresía", Modifier.fillMaxWidth(), size = "lg") {
                scope.go({ val r = Net.post("pagos/admin/payments/${p.i("id")}/approve", jsonOf("amount" to amount.replace(',', '.'))); toast("Aprobado. Activa hasta ${fdate(r.s("period_end"))}") }) { approve = false; onChange() }
            }
        }
    }
    if (reject) {
        var reason by remember { mutableStateOf("") }
        WebSheet("Rechazar comprobante", { reject = false }) {
            Field("Motivo (lo verá el miembro)", reason, { reason = it }, placeholder = "Comprobante no válido")
            Btn("Rechazar", Modifier.fillMaxWidth(), size = "lg", kind = "danger") {
                scope.go({ Net.post("pagos/admin/payments/${p.i("id")}/reject", jsonOf("reason" to reason)); toast("Comprobante rechazado") }) { reject = false; onChange() }
            }
        }
    }
    receipt?.let { ReceiptSheet(it) { receipt = null } }
}

@Composable
private fun PayQueue() {
    val l = rememberLoader { Net.obj("pagos/admin/payments?status=pending") }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val d = l.data
        if (d == null) Spin()
        else {
            val items = d.a("items").objs()
            if (items.isEmpty()) WebEmpty("check", "Todo revisado", "No hay comprobantes pendientes")
            items.forEach { PayCard(it, d.s("symbol"), true, false) { l.load() } }
        }
    }
}

@Composable
private fun PayHistory(owner: Boolean) {
    var status by remember { mutableStateOf("approved") }
    var q by remember { mutableStateOf("") }
    val l = rememberLoader("$status|$q") { delay(250); Net.obj("pagos/admin/payments?status=$status&q=${Uri.encode(q)}") }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Field("", q, { q = it }, placeholder = "Buscar miembro o referencia…")
        ChipRow(listOf("approved" to "Aprobados", "pending" to "En revisión", "rejected" to "Rechazados", "void" to "Anulados", "" to "Todos"), status, pad = 0.dp) { status = it }
        val d = l.data
        if (d == null) Spin()
        else {
            val items = d.a("items").objs()
            if (status == "approved" && items.isNotEmpty()) Text("${items.size} pagos · ${cur(items.sumOf { it.l("amount_c") }, d.s("symbol"))}", color = C.Mut, fontSize = 13.sp)
            if (items.isEmpty()) WebEmpty("wallet", "Sin pagos")
            items.forEach { PayCard(it, d.s("symbol"), false, owner) { l.load() } }
        }
    }
}

// ---- miembros
@Composable
private fun PayMembers(filter: String, setFilter: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var member by remember { mutableStateOf<Int?>(null) }
    var manual by remember { mutableStateOf(false) }
    val l = rememberLoader("$filter|$q") { delay(250); Net.obj("pagos/admin/members?filter=$filter&q=${Uri.encode(q)}") }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Field("", q, { q = it }, placeholder = "Buscar miembro…")
        ChipRow(listOf("" to "Todos", "al_dia" to "Al día", "por_vencer" to "Por vencer", "vencido" to "Vencidos", "sin_pago" to "Sin pago", "revision" to "En revisión", "exento" to "Exentos"), filter, pad = 0.dp) { setFilter(it) }
        val d = l.data
        if (d == null) Spin()
        else {
            val sym = d.s("symbol"); val items = d.a("items").objs()
            Text("${items.size} miembro${if (items.size == 1) "" else "s"}", color = C.Mut, fontSize = 13.sp)
            if (items.isEmpty()) WebEmpty("users", "Sin resultados")
            items.forEach { m ->
                Card(Modifier.fillMaxWidth(), onClick = { member = m.i("id") }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Av(m.s("avatar"), m.s("name"), 42.dp)
                        Column(Modifier.weight(1f)) {
                            Text(m.s("name"), fontWeight = FontWeight.Bold)
                            Text(if (m.s("state") == "exento") "Exento" else if (m.s("until").isNotBlank()) "${leftTxt(m.i("left")).replaceFirstChar { it.uppercase() }} · hasta ${fdate(m.s("until"))}" else "Sin pagos registrados", color = C.Mut, fontSize = 12.5.sp)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StateTag(m.s("state")); if (m.i("pending") > 0) Tag("${m.i("pending")} en revisión", C.Amber)
                        }
                    }
                }
            }
        }
        Btn("Registrar pago", Modifier.fillMaxWidth(), size = "md", kind = "ghost", icon = "plus") { manual = true }
    }
    if (manual) ManualPaySheet(null, { manual = false }) { manual = false; l.load() }
    member?.let { id -> MemberSheet(id, { member = null }) { l.load() } }
}

@Composable
private fun MemberSheet(id: Int, onClose: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    val l = rememberLoader(id) { val ms = Net.obj("pagos/admin/members?q=").a("items").objs().first { it.i("id") == id }; val h = Net.obj("pagos/admin/payments?user=$id"); ms.put("history", h.a("items")); ms.put("symbol", h.s("symbol")); ms }
    var manual by remember { mutableStateOf(false) }
    WebSheet("Miembro", onClose) {
        val m = l.data
        if (m == null) { Spin(); return@WebSheet }
        val sym = m.s("symbol")
        var price by remember(m) { mutableStateOf(if (m.hasVal("custom")) val2(m.l("custom")) else "") }
        var until by remember(m) { mutableStateOf(m.s("until")) }
        var note by remember(m) { mutableStateOf(m.s("note")) }
        var exempt by remember(m) { mutableStateOf(m.b("exempt")) }
        SheetBody {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Av(m.s("avatar"), m.s("name"), 48.dp)
                Column(Modifier.weight(1f)) { Text(m.s("name"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp); Text("@${m.s("username")}${if (m.s("phone").isNotBlank()) " · ${m.s("phone")}" else ""}", color = C.Mut, fontSize = 13.sp) }
                StateTag(m.s("state"))
            }
            Text(if (m.s("until").isNotBlank()) "${if (m.s("state") == "vencido") "Venció" else "Vigente hasta"} ${fdate(m.s("until"))} · ${leftTxt(m.i("left"))}" else "Sin pagos registrados", color = C.Mut, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Registrar pago", Modifier.weight(1f), size = "sm", icon = "plus") { manual = true }
                if (m.s("state") in listOf("vencido", "por_vencer", "sin_pago")) Btn("Recordar", Modifier.weight(1f), size = "sm", kind = "ghost", icon = "bell") {
                    scope.go({ Net.post("pagos/admin/remind", jsonOf("user_id" to id)); toast("Recordatorio enviado") })
                }
            }
            Field("Precio especial ($sym) — vacío = precio del plan", price, { price = it }, keyboard = KeyboardType.Decimal)
            Field("Vigente hasta (AAAA-MM-DD)", until, { until = it })
            Field("Nota interna", note, { note = it })
            ToggleRow("Exento de pago (becado, staff, familia…)", exempt) { exempt = it }
            Btn("Guardar cambios", Modifier.fillMaxWidth(), size = "lg") {
                scope.go({ Net.post("pagos/admin/members/$id", jsonOf("custom_price" to price, "until" to until, "note" to note, "exempt" to exempt)); toast("Guardado") }) { onChanged(); onClose() }
            }
            Text("Historial", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp))
            val h = m.a("history").objs()
            if (h.isEmpty()) Text("Sin pagos", color = C.Mut, fontSize = 14.sp)
            h.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("${fdate(p.s("paid_on"))} · ${p.s("plan_name")}", fontSize = 13.5.sp); if (p.s("status") == "approved") Text("cubre ${fdate(p.s("period_start"))} → ${fdate(p.s("period_end"))}", color = C.Mut, fontSize = 12.sp) }
                    Text(cur(p.l("amount_c"), sym), fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Spacer(Modifier.width(8.dp))
                    val (t, c) = PSTATUS[p.s("status")] ?: (p.s("status") to C.Mut); Tag(t, c)
                }
            }
        }
    }
    if (manual) ManualPaySheet(id, { manual = false }) { manual = false; l.load(); onChanged() }
}

@Composable
private fun ManualPaySheet(userId: Int?, onClose: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val base = rememberLoader { Net.obj("pagos/admin/plans").a("items").objs().filter { it.b("active") } to Net.obj("pagos/admin/members?q=").a("items").objs() }
    var uid by remember { mutableStateOf(userId ?: 0) }
    var plan by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("Efectivo") }
    var paidOn by remember { mutableStateOf(today()) }
    var note by remember { mutableStateOf("") }
    WebSheet("Registrar pago", onClose) {
        val b = base.data
        if (b == null) { Spin(); return@WebSheet }
        val (plans, members) = b
        if (plan == 0 && plans.isNotEmpty()) plan = plans.first().i("id")
        SheetBody {
            if (userId == null) { Label("Miembro"); SelectBox(uid.toString(), listOf("0" to "Elige un miembro…") + members.map { it.i("id").toString() to it.s("name") }, Modifier.fillMaxWidth()) { uid = it.toInt() } }
            Label("Plan"); SelectBox(plan.toString(), plans.map { it.i("id").toString() to planLbl(it, "$") }, Modifier.fillMaxWidth()) { plan = it.toInt() }
            Field("Monto (vacío = precio del plan)", amount, { amount = it }, keyboard = KeyboardType.Decimal)
            Label("Método"); ChipRow(listOf("Efectivo", "Transferencia", "Depósito", "Otro").map { it to it }, method, pad = 0.dp) { method = it }
            Field("Fecha del pago (AAAA-MM-DD)", paidOn, { paidOn = it })
            Field("Nota (opcional)", note, { note = it })
            Btn("Registrar y activar", Modifier.fillMaxWidth(), size = "lg", enabled = uid > 0) {
                scope.go({ val r = Net.post("pagos/admin/manual", jsonOf("user_id" to uid, "plan_id" to plan, "amount" to amount.replace(',', '.'), "method" to method, "paid_on" to paidOn, "note" to note)); toast("Pago registrado. Activa hasta ${fdate(r.s("period_end"))}") }) { onDone() }
            }
        }
    }
}

// ---- planes y ajustes (solo dueño)
@Composable
private fun PayPlans() {
    val scope = rememberCoroutineScope()
    val plans = rememberLoader { Net.obj("pagos/admin/plans").a("items").objs() }
    val st = rememberLoader { Net.obj("pagos/admin/settings") }
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BlockHead("Planes", action = "Nuevo") { edit = JSONObject() }
        val ps = plans.data
        if (ps == null) Spin()
        else ps.forEach { p ->
            Card(Modifier.fillMaxWidth(), onClick = { edit = p }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(p.s("name"), fontWeight = FontWeight.Bold); Text(planLbl(p, st.data?.s("symbol") ?: "$"), color = C.Mut, fontSize = 13.sp) }
                    if (!p.b("active")) Tag("Oculto", C.Mut) else Tag("Activo", C.Green)
                }
            }
        }
        BlockHead("Ajustes de cobro")
        val s = st.data
        if (s == null) Spin()
        else {
            var symbol by remember(s) { mutableStateOf(s.s("symbol")) }
            var ins by remember(s) { mutableStateOf(s.s("instructions")) }
            var days by remember(s) { mutableStateOf(s.i("remind_days").toString()) }
            var methods by remember(s) { mutableStateOf(s.a("methods").strs().joinToString(", ")) }
            var adm by remember(s) { mutableStateOf(s.b("admin_review")) }
            var auto by remember(s) { mutableStateOf(s.b("auto_remind")) }
            Card(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Símbolo de moneda", symbol, { symbol = it })
                    Field("Instrucciones de pago (banco, cuenta, titular…)", ins, { ins = it }, singleLine = false, minLines = 3)
                    Field("Avisar con ___ días de anticipación", days, { days = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number)
                    Field("Métodos de pago (separados por coma)", methods, { methods = it })
                    ToggleRow("Los administradores también pueden aprobar pagos", adm) { adm = it }
                    ToggleRow("Enviar recordatorios automáticos a los miembros", auto) { auto = it }
                    Btn("Guardar ajustes", Modifier.fillMaxWidth(), size = "lg") {
                        scope.go({ Net.put("pagos/admin/settings", jsonOf("symbol" to symbol, "instructions" to ins, "remind_days" to (days.toIntOrNull() ?: 5), "methods" to methods, "admin_review" to adm, "auto_remind" to auto)); toast("Ajustes guardados") }) { st.load() }
                    }
                }
            }
        }
    }
    edit?.let { p ->
        var name by remember(p) { mutableStateOf(p.s("name")) }
        var price by remember(p) { mutableStateOf(if (p.has("price_c")) val2(p.l("price_c")) else "") }
        var dur by remember(p) { mutableStateOf(if (p.has("dur")) p.i("dur").toString() else "1") }
        var unit by remember(p) { mutableStateOf(p.s("unit").ifBlank { "months" }) }
        var active by remember(p) { mutableStateOf(if (p.has("active")) p.b("active") else true) }
        WebSheet(if (p.has("id")) "Editar plan" else "Nuevo plan", { edit = null }) {
            Field("Nombre", name, { name = it })
            Field("Precio", price, { price = it }, keyboard = KeyboardType.Decimal)
            Field("Duración", dur, { dur = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number)
            Seg(listOf("months" to "Meses", "days" to "Días"), unit) { unit = it }
            if (p.has("id")) ToggleRow("Plan activo", active) { active = it }
            Btn("Guardar plan", Modifier.fillMaxWidth(), size = "lg", enabled = name.isNotBlank() && price.isNotBlank()) {
                scope.go({ Net.post("pagos/admin/plans", jsonOf("id" to (if (p.has("id")) p.i("id") else 0), "name" to name, "price" to price.replace(',', '.'), "dur" to (dur.toIntOrNull() ?: 1), "unit" to unit, "active" to active)); toast("Plan guardado") }) { edit = null; plans.load() }
            }
        }
    }
}
