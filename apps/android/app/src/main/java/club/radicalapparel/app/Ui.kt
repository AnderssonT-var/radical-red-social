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

@Composable
fun Av(url: String?, name: String, size: Dp = 40.dp, ring: Boolean = false, modifier: Modifier = Modifier) {
    val inner = if (ring) size - 6.dp else size
    Box(
        modifier.size(size).then(if (ring) Modifier.border(2.5.dp, C.Grad, CircleShape) else Modifier),
        Alignment.Center,
    ) {
        if (media(url) != null) {
            Img(url, Modifier.size(inner).clip(CircleShape))
        } else {
            Box(Modifier.size(inner).clip(CircleShape).background(C.Card2), Alignment.Center) {
                Text(name.trim().take(1).uppercase().ifEmpty { "R" }, fontWeight = FontWeight.ExtraBold, fontSize = (inner.value * 0.42f).sp, color = C.Orange)
            }
        }
    }
}

// ------------------------------------------------------------------ superficies
@Composable
fun Card(modifier: Modifier = Modifier, pad: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.975f else 1f, spring(0.7f, 600f), label = "press")
    val m = modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(RoundedCornerShape(24.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(24.dp))
        .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier)
    Box(m.padding(pad)) { content() }
}

@Composable
fun H(text: String, modifier: Modifier = Modifier) =
    Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = modifier)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Int = 13, maxLines: Int = Int.MAX_VALUE) =
    Text(text, color = C.Mut, fontSize = size.sp, lineHeight = (size + 5).sp, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, filled: Boolean = false, selected: Boolean = false, onClick: () -> Unit) {
    val on = filled || selected
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.93f else 1f, spring(0.6f, 700f), label = "press")
    val bgc by androidx.compose.animation.animateColorAsState(if (on) C.Orange else C.Card2, tween(180), label = "pillbg")
    Box(
        modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape)
            .background(bgc)
            .border(1.dp, if (on) C.Orange else C.Line2, CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) Color.White else C.Text, maxLines = 1) }
}

@Composable
fun Tag(text: String, color: Color = C.Orange) {
    Box(Modifier.clip(CircleShape).background(color.copy(alpha = .16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** Botón en cápsula que se transforma en un círculo con indicador al cargar (como el del video). */
@Composable
fun MorphButton(text: String, loading: Boolean = false, modifier: Modifier = Modifier, dark: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val h = 54.dp
    BoxWithWidth(modifier.fillMaxWidth(), Alignment.Center) { full ->
        val w by animateDpAsState(if (loading) h else full, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "w")
        Box(
            Modifier.width(w).height(h).clip(CircleShape)
                .background(if (dark) Color.Black else C.Orange)
                .then(if (dark) Modifier.border(1.dp, C.Line2, CircleShape) else Modifier)
                .clickable(enabled = enabled && !loading, onClick = onClick),
            Alignment.Center,
        ) {
            if (loading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            else Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
        }
    }
}

@Composable
private fun BoxWithWidth(modifier: Modifier, alignment: Alignment, content: @Composable (Dp) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, alignment) { content(maxWidth) }
}

@Composable
fun Ghost(text: String, modifier: Modifier = Modifier, color: Color = C.Text, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).clip(CircleShape).border(1.dp, C.Line2, CircleShape).clickable(onClick = onClick).padding(horizontal = 20.dp),
        Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = color) }
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true,
    placeholder: String = "", minLines: Int = 1, ime: ImeAction = ImeAction.Next, onDone: (() -> Unit)? = null,
) {
    var show by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) Text(label, color = C.Mut, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        TextField(
            value = value, onValueChange = onChange, singleLine = singleLine, minLines = minLines,
            placeholder = { Text(placeholder, color = C.Mut2) },
            visualTransformation = if (password && !show) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, imeAction = ime),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }, onGo = { onDone?.invoke() }),
            trailingIcon = if (password) ({
                Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null, tint = C.Mut,
                    modifier = Modifier.clip(CircleShape).clickable { show = !show }.padding(8.dp))
            }) else null,
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = C.Card2, unfocusedContainerColor = C.Card2, disabledContainerColor = C.Card2,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                cursorColor = C.Orange, focusedTextColor = C.Text, unfocusedTextColor = C.Text,
            ),
            modifier = Modifier.fillMaxWidth().border(1.dp, C.Line, RoundedCornerShape(18.dp)),
        )
    }
}

// ------------------------------------------------------------------ cabeceras
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(C.Card2).clickable(onClick = onBack), Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = C.Text)
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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

// ------------------------------------------------------------------ menú inferior: cápsula de vidrio
data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun GlassNav(tabs: List<Tab>, selected: String?, haze: HazeState, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val itemW = 58.dp; val pad = 8.dp; val h = 66.dp
    val idx = tabs.indexOfFirst { it.route == selected }
    val x by animateDpAsState(if (idx >= 0) itemW * idx else 0.dp, spring(dampingRatio = 0.68f, stiffness = 420f), label = "x")
    val show by animateFloatAsState(if (idx >= 0) 1f else 0f, tween(180), label = "show")
    val shape = CircleShape
    val style = remember {
        HazeStyle(
            backgroundColor = C.Bg,
            tint = HazeTint(Color.Black.copy(alpha = 0.22f)),
            blurRadius = 26.dp,
            noiseFactor = 0.03f,
        )
    }
    Box(
        modifier.navigationBarsPadding().padding(bottom = 14.dp)
            .shadow(22.dp, shape, ambientColor = Color.Black.copy(.5f), spotColor = Color.Black.copy(.6f))
            .clip(shape)
            .hazeEffect(haze, style)
            .background(Color.Black.copy(.24f))
            .background(Brush.verticalGradient(listOf(Color.White.copy(.16f), Color.White.copy(.04f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(.55f), Color.White.copy(.07f), Color.White.copy(.20f))), shape),
    ) {
        Box(Modifier.padding(horizontal = pad).height(h).width(itemW * tabs.size)) {
            // burbuja de selección
            Box(
                Modifier.offset(x = x + 5.dp, y = 8.dp).size(itemW - 10.dp, h - 16.dp)
                    .scale(show).clip(shape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(.34f), Color.White.copy(.14f))))
                    .border(1.dp, Color.White.copy(.35f), shape),
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { i, t ->
                    val on = i == idx
                    val tint by animateColorAsState(if (on) Color.White else Color.White.copy(.74f), tween(160), label = "t")
                    val sc by animateFloatAsState(if (on) 1.08f else 1f, spring(0.6f, 500f), label = "s")
                    Box(
                        Modifier.width(itemW).fillMaxSize()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(t.route) },
                        Alignment.Center,
                    ) { Icon(t.icon, t.label, tint = tint, modifier = Modifier.size(25.dp).scale(sc)) }
                }
            }
        }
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
