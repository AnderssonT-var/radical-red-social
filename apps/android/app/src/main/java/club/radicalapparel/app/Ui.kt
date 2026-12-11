package club.radicalapparel.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ avisos
object Toasts {
    var msg by mutableStateOf<String?>(null)
    var error by mutableStateOf(false)
}

fun toast(m: String, error: Boolean = false) { Toasts.msg = m; Toasts.error = error }

// ------------------------------------------------------------------ cargas
@Stable
class Loader<T>(private val scope: CoroutineScope, private val fetch: suspend () -> T) {
    var data by mutableStateOf<T?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)

    fun load() {
        if (loading) return
        loading = true; error = null
        scope.launch {
            try { data = fetch() } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "No se pudo cargar" }
            loading = false
        }
    }

    fun set(v: T) { data = v }

    /** Recarga sin mostrar el indicador ni borrar lo que ya se ve (para actualizaciones en vivo). */
    fun loadQuiet() {
        scope.launch { try { data = fetch() } catch (_: Exception) { } }
    }
}

@Composable
fun <T> rememberLoader(vararg keys: Any?, fetch: suspend () -> T): Loader<T> {
    val scope = rememberCoroutineScope()
    val l = remember(*keys) { Loader(scope, fetch) }
    LaunchedEffect(l) { l.load() }
    return l
}

@Composable
fun <T> Load(l: Loader<T>, modifier: Modifier = Modifier.fillMaxSize(), content: @Composable (T) -> Unit) {
    val d = l.data
    when {
        d != null -> content(d)
        l.error != null -> Box(modifier, Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Text(l.error ?: "", color = C.Mut, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Pill("Reintentar", filled = true) { l.load() }
            }
        }
        else -> Box(modifier, Alignment.Center) { CircularProgressIndicator(color = C.Orange, strokeWidth = 3.dp, modifier = Modifier.size(34.dp)) }
    }
}

// ------------------------------------------------------------------ imágenes y avatares
@Composable
fun Img(url: String?, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, bg: Color = C.Card2) {
    val u = media(url)
    if (u == null) { Box(modifier.background(bg)); return }
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(u).crossfade(true).build(),
        contentDescription = null,
        contentScale = scale,
        modifier = modifier.background(bg),
    )
}

/** Avatar de la web (.av): imagen, o iniciales sobre degradado; el gimnasio es negro con borde naranja y "R". */
@Composable
fun Av(url: String?, name: String, size: Dp = 40.dp, ring: Boolean = false, modifier: Modifier = Modifier, gym: Boolean = false) {
    val shape = CircleShape
    Box(modifier.size(size).clip(shape), Alignment.Center) {
        if (gym) {
            Box(Modifier.fillMaxSize().background(Color.Black).border(2.dp, C.Orange, shape), Alignment.Center) {
                Text("R", color = C.Orange, fontWeight = FontWeight.Black, fontSize = (size.value * 0.5f).sp)
            }
        } else if (media(url) != null) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFF7A2E), Color(0xFFB02A00))))) {
                Img(url, Modifier.fillMaxSize())
            }
        } else {
            val ini = name.trim().split(" ").filter { it.isNotEmpty() }.map { it.first() }.take(2).joinToString("").uppercase().ifEmpty { "?" }
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFF7A2E), Color(0xFFB02A00)))), Alignment.Center) {
                Text(ini, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.38f).sp, letterSpacing = (-0.02).em)
            }
        }
    }
}

// ------------------------------------------------------------------ superficies
@Composable
fun Card(modifier: Modifier = Modifier, pad: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed && onClick != null) 0.97f else 1f, tween(160), label = "press")
    val shape = RoundedCornerShape(18.dp)
    val m = modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(shape).background(C.Card).border(1.dp, C.Line, shape)
        .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier)
    Box(m.padding(pad)) { content() }
}

@Composable
fun H(text: String, modifier: Modifier = Modifier) =
    Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = modifier)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Int = 13, maxLines: Int = Int.MAX_VALUE) =
    Text(text, color = C.Mut, fontSize = size.sp, lineHeight = (size + 5).sp, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** Equivale a .chip-btn de la web. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, filled: Boolean = false, selected: Boolean = false, onClick: () -> Unit) {
    val on = filled || selected
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.97f else 1f, tween(160), label = "press")
    val bgc by animateColorAsState(if (on) C.Orange else C.Card2, tween(160), label = "pillbg")
    Box(
        modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape)
            .background(bgc)
            .border(1.dp, if (on) C.Orange else C.Line, CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = if (on) Color.White else C.Text, maxLines = 1) }
}

/** Equivale a .chip de la web (etiqueta pequeña). */
@Composable
fun Tag(text: String, color: Color = C.Orange, modifier: Modifier = Modifier, icon: String? = null) {
    val orange = color == C.Orange
    val fg = if (orange) C.Orange2 else color
    Row(
        modifier.clip(CircleShape).background(if (orange) C.OrangeA else color.copy(alpha = .12f))
            .border(1.dp, if (orange) Color(0x55FF5A1F) else color.copy(alpha = .27f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Ico(icon, 12.dp, fg)
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Equivale a .chip neutro de la web. */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, icon: String? = null, color: Color = C.Text, small: Boolean = false) {
    Row(
        modifier.clip(CircleShape).background(C.Card2).border(1.dp, C.Line, CircleShape)
            .padding(horizontal = if (small) 8.dp else 10.dp, vertical = if (small) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Ico(icon, if (small) 11.dp else 12.dp, color)
        Text(text, color = color, fontSize = if (small) 11.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Botón de la web (.btn): degradado naranja, .ghost y .danger; tamaños sm / md / lg. */
@Composable
fun Btn(
    text: String, modifier: Modifier = Modifier, kind: String = "primary", size: String = "md", icon: String? = null, iconEnd: String? = null,
    enabled: Boolean = true, loading: Boolean = false, onClick: () -> Unit,
) {
    val (padH, padV, fs, r) = when (size) { "sm" -> listOf(14, 7, 13, 10); "lg" -> listOf(22, 15, 16, 15); else -> listOf(20, 11, 15, 13) }
    val shape = RoundedCornerShape(r.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "btn")
    val bg: Modifier = when (kind) {
        "ghost" -> Modifier.background(C.Card2, shape).border(1.dp, C.Line2, shape)
        "danger" -> Modifier.background(C.Red, shape)
        else -> Modifier.shadow(8.dp, shape, ambientColor = Color(0x55FF5A1F), spotColor = Color(0x55FF5A1F)).background(C.Grad, shape)
    }
    Row(
        modifier.graphicsLayer { scaleX = sc; scaleY = sc; alpha = if (enabled) 1f else .7f }.then(bg).clip(shape)
            .clickable(interactionSource = src, indication = null, enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = padH.dp, vertical = padV.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Ico(icon, (fs + 1).dp, Color.White)
        Text(text, color = if (kind == "ghost") C.Text else Color.White, fontWeight = FontWeight.Bold, fontSize = fs.sp, maxLines = 1)
        if (iconEnd != null) Ico(iconEnd, (fs + 1).dp, if (kind == "ghost") C.Text else Color.White)
        if (loading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
    }
}

/** Botón principal a todo el ancho (.btn.block.lg); muestra un indicador mientras carga. */
@Composable
fun MorphButton(text: String, loading: Boolean = false, modifier: Modifier = Modifier, dark: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Btn(text, modifier.fillMaxWidth(), size = "lg", kind = if (dark) "ghost" else "primary", enabled = enabled, loading = loading, onClick = onClick)
}

@Composable
fun Ghost(text: String, modifier: Modifier = Modifier, color: Color = C.Text, onClick: () -> Unit) {
    Btn(text, modifier, kind = "ghost", onClick = onClick)
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true,
    placeholder: String = "", minLines: Int = 1, ime: ImeAction = ImeAction.Next, onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, color = C.Mut, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Box(
            Modifier.fillMaxWidth()
                .then(if (focused) Modifier.border(3.dp, C.OrangeA, RoundedCornerShape(15.dp)).padding(3.dp) else Modifier.padding(3.dp))
                .clip(shape).background(C.Card2).border(1.dp, if (focused) C.Orange else C.Line2, shape).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = value, onValueChange = onChange, singleLine = singleLine, minLines = minLines,
                textStyle = androidx.compose.ui.text.TextStyle(color = C.Text, fontSize = 16.sp, fontFamily = Inter, fontWeight = FontWeight.Medium),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(C.Orange),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, imeAction = ime),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }, onGo = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                decorationBox = { inner -> Box { if (value.isEmpty()) Text(placeholder, color = C.Mut2, fontSize = 16.sp); inner() } },
            )
        }
    }
}

// ------------------------------------------------------------------ cabeceras
val LocalRoute = androidx.compose.runtime.compositionLocalOf<String?> { null }
private val TOP_LEVEL = setOf("ranking", "retos", "rutinas", "tienda", "noticias", "notifs", "inbox", "home", "perfil")

/** Equivale a .page-head de la web: flecha (opcional) + título de 24 px. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val back = if (LocalRoute.current in TOP_LEVEL) null else onBack
    Row(
        Modifier.fillMaxWidth().padding(start = if (back != null) 8.dp else 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (back != null) {
            Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = back), Alignment.Center) { Ico("back", 24.dp, C.Text) }
        }
        Text(title, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
fun RoundBtn(icon: ImageVector, desc: String, badge: Int = 0, onClick: () -> Unit) {
    Box(Modifier.size(44.dp), Alignment.Center) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(C.Card2).clickable(onClick = onClick), Alignment.Center) {
            Icon(icon, desc, tint = C.Text, modifier = Modifier.size(22.dp))
        }
        if (badge > 0) Box(
            Modifier.align(Alignment.TopEnd).clip(CircleShape).background(C.Orange).padding(horizontal = 5.dp, vertical = 1.dp),
        ) { Text(if (badge > 9) "9+" else "$badge", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/** Cabecera de login/registro: bloque naranja con borde inferior curvo, como en el video de referencia. */
@Composable
fun CurvedHeader(modifier: Modifier = Modifier, height: Dp = 280.dp, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(height).drawBehind {
            val w = size.width; val h = size.height
            val p = Path().apply {
                moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.62f)
                cubicTo(w * 0.78f, h * 1.02f, w * 0.34f, h * 1.02f, 0f, h * 0.70f)
                close()
            }
            drawPath(p, Brush.linearGradient(listOf(Color(0xFFFF7A2E), Color(0xFFFF5A1F), Color(0xFFE5340A)), Offset.Zero, Offset(w, h)))
            // brillo suave
            drawCircle(Color.White.copy(alpha = .10f), radius = w * 0.55f, center = Offset(w * 0.9f, -h * 0.05f))
        },
    ) { content() }
}

// ------------------------------------------------------------------ menú inferior: cápsula de vidrio flotante
/** Elemento del menú: icono de la web, o "+" central (compose) o avatar del usuario. */
data class Tab(val route: String, val label: String, val icon: String, val kind: String = "normal")

@Composable
fun GlassNav(tabs: List<Tab>, selected: String?, haze: HazeState, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val itemW = 62.dp; val pad = 6.dp; val h = 64.dp
    val shape = CircleShape
    val style = remember {
        HazeStyle(backgroundColor = C.Bg, tint = HazeTint(Color.Black.copy(alpha = 0.20f)), blurRadius = 26.dp, noiseFactor = 0.03f)
    }
    Box(
        modifier.navigationBarsPadding().padding(bottom = 12.dp)
            .shadow(22.dp, shape, ambientColor = Color.Black.copy(.5f), spotColor = Color.Black.copy(.6f))
            .clip(shape)
            .hazeEffect(haze, style)
            .background(Color.Black.copy(.22f))
            .background(Brush.verticalGradient(listOf(Color.White.copy(.14f), Color.White.copy(.03f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(.50f), Color.White.copy(.06f), Color.White.copy(.18f))), shape),
    ) {
        Row(Modifier.padding(horizontal = pad).height(h)) {
            tabs.forEach { t ->
                val on = t.route == selected
                val src = remember { MutableInteractionSource() }
                val pressed by src.collectIsPressedAsState()
                val sc by animateFloatAsState(if (pressed) 0.88f else 1f, tween(140), label = "tabsc")
                Box(
                    Modifier.width(itemW).fillMaxSize().clickable(interactionSource = src, indication = null) { onSelect(t.route) },
                    Alignment.Center,
                ) {
                    when (t.kind) {
                        "compose" -> Box(
                            Modifier.graphicsLayer { scaleX = sc; scaleY = sc }.size(50.dp, 38.dp).shadow(10.dp, RoundedCornerShape(13.dp), ambientColor = Color(0x66FF5A1F), spotColor = Color(0x88FF5A1F))
                                .clip(RoundedCornerShape(13.dp)).background(C.Grad),
                            Alignment.Center,
                        ) { Ico("plus", 24.dp, Color.White, stroke = 2.4f) }
                        else -> Column(Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (t.kind == "avatar") {
                                Box(Modifier.size(28.dp).then(if (on) Modifier.border(2.dp, C.Orange, CircleShape) else Modifier).padding(if (on) 2.dp else 0.dp), Alignment.Center) {
                                    Av(Session.user?.s("avatar"), Session.user?.s("name").orEmpty(), if (on) 24.dp else 26.dp)
                                }
                            } else Ico(t.icon, 24.dp, if (on) C.Orange else Color.White.copy(.80f), stroke = if (on) 2.4f else 2f)
                            Text(t.label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Color.White.copy(.65f), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Barra superior de la web (.topbar): logo a la izquierda y los 5 iconos de acción. */
@Composable
fun WebTopBar(onNav: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xDB0B0B0D)).windowInsetsPadding(WindowInsets.statusBars).height(54.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.logo_h), "RADICAL",
            Modifier.height(26.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onNav("home") },
            contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
        )
        Spacer(Modifier.weight(1f))
        TopIcon("search", 0) { onNav("buscar") }
        TopIcon("megaphone", 0) { onNav("noticias") }
        TopIcon("bag", 0) { onNav("tienda") }
        TopIcon("bell", Session.notifications) { onNav("notifs") }
        TopIcon("send", Session.messages) { onNav("inbox") }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
}

@Composable
fun TopIcon(name: String, badge: Int, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick), Alignment.Center) {
        Ico(name, 23.dp, C.Text)
        if (badge > 0) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 1.dp).clip(CircleShape).background(C.Orange)
                .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp).padding(horizontal = 4.dp),
            Alignment.Center,
        ) { Text(if (badge > 9) "9+" else "$badge", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = C.Orange, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onAction))
    }
}

@Composable
fun Empty(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { Text(text, color = C.Mut, textAlign = TextAlign.Center) }
}

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Text(label, color = C.Mut, fontSize = 12.sp)
    }
}

@Composable
fun Scroll(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
}

val NavPad = PaddingValues(bottom = 118.dp)

@Composable
fun Modifier.statusPad(): Modifier = this.windowInsetsPadding(WindowInsets.statusBars)
