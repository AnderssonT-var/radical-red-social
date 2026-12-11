package club.radicalapparel.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private enum class Mode { Login, Register, Forgot }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthFlow() {
    // cuenta creada pero aún sin aprobar
    val u = Session.user
    var mode by remember { mutableStateOf(Mode.Login) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    val config = rememberLoader { Net.obj("config") }

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true; info = null
        scope.launch {
            try { block() } catch (e: ApiError) { toast(e.message ?: "Error", true) } catch (e: Exception) { toast("Algo falló. Intenta de nuevo.", true) }
            busy = false
        }
    }

    fun login() = run {
        val j = Net.post("auth/login", jsonOf("email" to email.trim(), "password" to pass))
        Session.expired = false
        Session.user = j.o("user")
        runCatching { Session.refresh() }
    }

    fun register() = run {
        if (!terms) throw ApiError("Debes aceptar los términos y la política de privacidad")
        val j = Net.post(
            "auth/register",
            jsonOf("name" to name.trim(), "email" to email.trim(), "username" to user.trim(), "password" to pass, "gender" to gender, "invite" to invite.trim(), "terms" to true),
        )
        Session.user = j.o("user")
        runCatching { Session.refresh() }
    }

    fun forgot() = run {
        Net.post("auth/forgot", jsonOf("email" to email.trim()))
        info = "Si el correo existe, te enviamos un enlace para crear una clave nueva."
    }

    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val demo = config.data?.b("demo") == true
    val firstRun = config.data?.b("firstRun") == true
    AuthShell(
        tag = when (mode) { Mode.Login -> "La comunidad privada de tu gimnasio"; Mode.Register -> "Únete a la comunidad"; Mode.Forgot -> "Recupera tu acceso" },
        onLegal = { uri.openUri("https://radicalapparel.club/#/legal/$it") },
    ) {
        when (mode) {
            Mode.Login -> {
                Field("Correo o usuario", email, { email = it }, keyboard = KeyboardType.Email)
                Field("Contraseña", pass, { pass = it }, password = true, ime = ImeAction.Go, onDone = { login() })
                Btn("Entrar", Modifier.fillMaxWidth(), size = "lg", loading = busy, enabled = email.isNotBlank() && pass.isNotBlank()) { login() }
                Text("¿Olvidaste tu contraseña?", color = C.Orange2, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clickable { mode = Mode.Forgot; info = null })
                AltLine("¿Aún no tienes cuenta? ", "Solicita tu acceso") { mode = Mode.Register; info = null }
                if (demo) Column(
                    Modifier.fillMaxWidth().dashedBorder().padding(12.dp),
                ) {
                    Text("MODO DEMO · contraseña radical123", color = C.Mut, fontSize = 12.5.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("andersson" to "Dueño", "maria" to "Admin", "gabriel" to "Coach", "diego" to "Miembro").forEach { (u, r) ->
                            Pill("$r · $u") { email = "$u@radical.test"; pass = "radical123"; login() }
                        }
                    }
                }
            }
            Mode.Register -> {
                Field("Nombre completo", name, { name = it })
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field("Usuario", user, { user = it.lowercase() }, Modifier.weight(1f), placeholder = "tu_usuario")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Género", color = C.Mut, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp)) {
                            Pill("H", selected = gender == "M") { gender = if (gender == "M") "" else "M" }
                            Pill("M", selected = gender == "F") { gender = if (gender == "F") "" else "F" }
                        }
                    }
                }
                Field("Correo", email, { email = it }, keyboard = KeyboardType.Email)
                Field("Contraseña (mín. 8)", pass, { pass = it }, password = true)
                if (config.data?.b("invite") == true) Field("Código de invitación del gimnasio", invite, { invite = it })
                if (firstRun) Note("🔥 Eres la primera persona en registrarse: tu cuenta será la del dueño y tendrás acceso total al panel de administración.")
                else Text("Tu cuenta será revisada por la administración del gimnasio antes de darte acceso completo.", color = C.Mut, fontSize = 12.5.sp)
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Checkbox(terms, { terms = it }, colors = CheckboxDefaults.colors(checkedColor = C.Orange, uncheckedColor = C.Mut2), modifier = Modifier.size(22.dp))
                    Text("Acepto los términos y la política de privacidad", color = C.Mut, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Btn(if (firstRun) "Crear cuenta de dueño" else "Solicitar acceso", Modifier.fillMaxWidth(), size = "lg", loading = busy,
                    enabled = name.isNotBlank() && email.isNotBlank() && user.isNotBlank() && pass.length >= 8) { register() }
                AltLine("¿Ya tienes cuenta? ", "Inicia sesión") { mode = Mode.Login; info = null }
            }
            Mode.Forgot -> {
                Field("Correo de tu cuenta", email, { email = it }, keyboard = KeyboardType.Email, ime = ImeAction.Go, onDone = { forgot() })
                Btn("Recuperar contraseña", Modifier.fillMaxWidth(), size = "lg", loading = busy, enabled = email.isNotBlank()) { forgot() }
                info?.let { Note(it) }
                AltLine("", "Volver a iniciar sesión") { mode = Mode.Login; info = null }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(text, color = C.Mut, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun AltLine(pre: String, link: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        if (pre.isNotEmpty()) Text(pre, color = C.Mut, fontSize = 14.sp)
        Text(link, color = C.Orange2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClick))
    }
}

private fun Modifier.dashedBorder(): Modifier = this.drawBehind {
    val r = 14.dp.toPx()
    drawRoundRect(
        C.Line2, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** .auth de la web: fondo con resplandor naranja y rayas, tarjeta de vidrio con el logo apilado y el pie de página. */
@Composable
fun AuthShell(tag: String, onLegal: (String) -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val w = size.width; val h = size.height
                // .auth-glow: elipse naranja arriba
                drawRect(
                    Brush.radialGradient(listOf(Color(0x55FF5A1F), Color.Transparent), center = Offset(w / 2, 0f), radius = w * 0.95f),
                    size = Size(w, h * 0.7f),
                )
                // rayas diagonales a 35°
                val step = 30.dp.toPx(); val lw = 2.dp.toPx()
                val ang = Math.toRadians(35.0 - 90.0)
                val nx = Math.cos(ang).toFloat(); val ny = Math.sin(ang).toFloat()
                val diag = kotlin.math.hypot(w, h)
                var d = -diag
                while (d < diag) {
                    val cx = w / 2 + nx * d; val cy = h / 2 + ny * d
                    val tx = -ny; val ty = nx
                    drawLine(Color(0x05FFFFFF), Offset(cx - tx * diag, cy - ty * diag), Offset(cx + tx * diag, cy + ty * diag), lw)
                    d += step
                }
            },
        )
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Column(
                Modifier.widthIn(max = 410.dp).fillMaxWidth()
                    .shadow(28.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(26.dp)).background(Color(0xD1151519)).border(1.dp, C.Line2, RoundedCornerShape(26.dp))
                    .padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(R.drawable.logo_stack), "RADICAL CLUB",
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 6.dp).width(190.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                )
                Text(tag, color = C.Mut, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().offset(y = (-8).dp))
                content()
            }
            Spacer(Modifier.height(22.dp))
            Text("SI NO DUELE, NO ES RADICAL.", color = C.Mut2, fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.Center) {
                Text("PRIVACIDAD", color = C.Mut, fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { onLegal("privacidad") })
                Text(" · ", color = C.Mut2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("TÉRMINOS", color = C.Mut, fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { onLegal("terminos") })
            }
            Text("DESARROLLADO POR A.T.", color = C.Mut2, fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** Cuenta registrada que el equipo aún no aprueba. */
@Composable
fun PendingScreen() {
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    AuthShell("Casi listo", onLegal = { uri.openUri("https://radicalapparel.club/#/legal/$it") }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Ico("clock", 44.dp, C.Orange)
            Text("Cuenta en revisión", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
            Text(
                "Hola ${Session.user?.s("name").orEmpty().split(" ").firstOrNull().orEmpty()}, tu solicitud ya llegó a la administración de RADICAL. Te avisaremos apenas sea aprobada.",
                color = C.Mut, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 21.sp,
            )
            Btn("Ya me aprobaron · actualizar", Modifier.fillMaxWidth()) { scope.launch { runCatching { Session.refresh() } } }
            Btn("Cerrar sesión", Modifier.fillMaxWidth(), kind = "ghost") { scope.launch { Session.logout() } }
        }
    }
}
