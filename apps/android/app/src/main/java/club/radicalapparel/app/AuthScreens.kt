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

    Column(
        Modifier.fillMaxSize().background(C.Bg).imePadding().verticalScroll(rememberScrollState()),
    ) {
        CurvedHeader(height = if (mode == Mode.Register) 210.dp else 290.dp) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 28.dp, vertical = 26.dp)) {
                Text("RADICAL", color = Color.White, fontWeight = FontWeight.Black, fontSize = 34.sp, letterSpacing = 7.sp)
                Text("CLUB", color = Color.White.copy(.85f), fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    when (mode) { Mode.Login -> "Bienvenido de vuelta.\nEntra para seguir sumando."; Mode.Register -> "Únete al equipo."; Mode.Forgot -> "Recupera tu acceso." },
                    color = Color.White.copy(.92f), fontSize = 15.sp, lineHeight = 21.sp,
                )
            }
        }
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 6.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                when (mode) { Mode.Login -> "Iniciar sesión"; Mode.Register -> "Crear cuenta"; Mode.Forgot -> "Olvidé mi clave" },
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            )
            when (mode) {
                Mode.Login -> {
                    Field("Correo o usuario", email, { email = it }, keyboard = KeyboardType.Email, placeholder = "tu@correo.com")
                    Field("Contraseña", pass, { pass = it }, password = true, ime = ImeAction.Go, onDone = { login() })
                    Text("¿Olvidaste tu contraseña?", color = C.Mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.End).clickable { mode = Mode.Forgot; info = null })
                    Spacer(Modifier.height(4.dp))
                    MorphButton("Entrar", loading = busy, enabled = email.isNotBlank() && pass.isNotBlank()) { login() }
                }
                Mode.Register -> {
                    Field("Nombre completo", name, { name = it })
                    Field("Correo", email, { email = it }, keyboard = KeyboardType.Email)
                    Field("Usuario", user, { user = it.lowercase() }, placeholder = "3 a 20 caracteres")
                    Field("Contraseña (mín. 8)", pass, { pass = it }, password = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("Hombre", selected = gender == "M") { gender = "M" }
                        Pill("Mujer", selected = gender == "F") { gender = "F" }
                    }
                    if (config.data?.b("invite") == true) Field("Código de invitación", invite, { invite = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(terms, { terms = it }, colors = CheckboxDefaults.colors(checkedColor = C.Orange, uncheckedColor = C.Mut2))
                        Text("Acepto los términos y la política de privacidad", color = C.Mut, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                    MorphButton("Crear cuenta", loading = busy, enabled = name.isNotBlank() && email.isNotBlank() && user.isNotBlank() && pass.length >= 8) { register() }
                }
                Mode.Forgot -> {
                    Field("Correo", email, { email = it }, keyboard = KeyboardType.Email, ime = ImeAction.Go, onDone = { forgot() })
                    info?.let { Text(it, color = C.Green, fontSize = 13.sp) }
                    MorphButton("Enviar enlace", loading = busy, enabled = email.isNotBlank()) { forgot() }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
                Text(if (mode == Mode.Login) "¿No tienes cuenta? " else "¿Ya tienes cuenta? ", color = C.Mut, fontSize = 14.sp)
                Text(
                    if (mode == Mode.Login) "Regístrate" else "Inicia sesión", color = C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
                    modifier = Modifier.clickable { mode = if (mode == Mode.Login) Mode.Register else Mode.Login; info = null },
                )
            }
            Text("Desarrollado por A.T.", color = C.Mut2, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

/** Cuenta registrada que el equipo aún no aprueba. */
@Composable
fun PendingScreen() {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().background(C.Bg).statusBarsPadding().navigationBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(92.dp).clip(CircleShape).background(C.OrangeA), Alignment.Center) { Text("🕓", fontSize = 40.sp) }
        Spacer(Modifier.height(22.dp))
        Text("Tu cuenta está en revisión", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text("El equipo de RADICAL aprobará tu acceso en breve. Te avisaremos cuando esté listo.", color = C.Mut, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        MorphButton("Ya me aprobaron, revisar") { scope.launch { runCatching { Session.refresh() } } }
        Spacer(Modifier.height(12.dp))
        Ghost("Cerrar sesión") { scope.launch { Session.logout() } }
    }
}
