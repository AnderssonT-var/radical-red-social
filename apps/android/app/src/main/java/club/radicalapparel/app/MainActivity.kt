package club.radicalapparel.app

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.Coil
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebIcons.init(applicationContext)
        Net.init(this)
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(Net.okClient())
                .components { add(ImageDecoderDecoder.Factory()); add(SvgDecoder.Factory()) }
                .crossfade(true)
                .build(),
        )
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        setContent { RadicalTheme { App() } }
    }
}

@Composable
fun App() {
    var boot by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val t0 = System.currentTimeMillis()
        runCatching { Session.refresh() }
        val left = 1100 - (System.currentTimeMillis() - t0)
        if (left > 0) delay(left)
        boot = false
    }
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        when {
            boot -> Splash()
            Session.user == null -> AuthFlow()
            Session.user?.optString("status") == "pending" -> PendingScreen()
            else -> Shell()
        }
        Toaster()
    }
}

@Composable
fun Splash() {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(700)) }
    Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(a.value)) {
            Text("RADICAL", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 9.sp)
            Spacer(Modifier.height(6.dp))
            Text("CLUB", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.Orange, letterSpacing = 14.sp)
            Spacer(Modifier.height(18.dp))
            Text("Si no duele, no es radical.", fontSize = 12.sp, color = C.Mut)
        }
    }
}

@Composable
fun Toaster() {
    val m = Toasts.msg
    LaunchedEffect(m) { if (m != null) { delay(2800); if (Toasts.msg == m) Toasts.msg = null } }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), Alignment.TopCenter) {
        AnimatedVisibility(m != null, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) {
            Box(
                Modifier.padding(horizontal = 24.dp).clip(CircleShape)
                    .background(if (Toasts.error) C.Red else Color(0xFF26262C))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text(m ?: "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

val TABS = listOf(
    Tab("home", "Inicio", "home"),
    Tab("ranking", "Ranking", "rank"),
    Tab("crear", "Publicar", "plus", "compose"),
    Tab("retos", "Retos", "bolt"),
    Tab("perfil", "Perfil", "user", "avatar"),
)
/** Como en la web: la barra superior y el menú se ven en todas partes menos en el chat y al crear. */
fun chromeVisible(route: String?) = route != null && route != "chat/{id}" && route != "crear" && route != "post/{id}"

@Composable
fun Shell(start: String = "home") {
    val nav = rememberNavController()
    val haze = remember { HazeState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    LaunchedEffect(Unit) {
        while (true) { runCatching { Session.counters() }; delay(45_000) }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().hazeSource(haze)) {
            if (chromeVisible(route)) WebTopBar { r -> if (r != route) nav.navigate(r) { launchSingleTop = true } }
            Box(Modifier.weight(1f).then(if (chromeVisible(route)) Modifier else Modifier.statusBarsPadding())) { androidx.compose.runtime.CompositionLocalProvider(LocalRoute provides route) { Routes(nav, start) } }
        }
        AnimatedVisibility(
            chromeVisible(route),
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { it },
        ) {
            GlassNav(TABS, route, haze) { r ->
                if (r == "crear") nav.navigate("crear")
                else if (r != route) nav.navigate(r) {
                    popUpTo("home") { saveState = true }
                    launchSingleTop = true; restoreState = true
                }
            }
        }
    }
}

private fun intArg(e: NavBackStackEntry, k: String) = e.arguments?.getInt(k) ?: 0

@Composable
fun Routes(nav: NavHostController, start: String = "home") {
    val id = listOf(navArgument("id") { type = NavType.IntType })
    NavHost(
        nav, startDestination = start,
        enterTransition = { fadeIn(tween(260)) + androidx.compose.animation.slideInHorizontally(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 9 } },
        exitTransition = { fadeOut(tween(180)) + androidx.compose.animation.slideOutHorizontally(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { -it / 14 } },
        popEnterTransition = { fadeIn(tween(260)) + androidx.compose.animation.slideInHorizontally(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { -it / 14 } },
        popExitTransition = { fadeOut(tween(180)) + androidx.compose.animation.slideOutHorizontally(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 9 } },
    ) {
        composable("home") { HomeScreen(nav) }
        composable("ranking") { RankingScreen(nav) }
        composable("temporadas") { SeasonsScreen(nav) }
        composable("retos") { ChallengesScreen(nav) }
        composable("ejercicios") { ExercisesScreen(nav) }
        composable("perfil") { ProfileScreen(Session.id, nav, mine = true) }
        composable("user/{id}", id) { ProfileScreen(intArg(it, "id"), nav, mine = intArg(it, "id") == Session.id) }
        composable("post/{id}", id) { PostScreen(intArg(it, "id"), nav) }
        composable("reto/{id}", id) { ChallengeScreen(intArg(it, "id"), nav) }
        composable("ejercicio/{id}", id) { ExerciseScreen(intArg(it, "id"), nav) }
        composable("rutinas") { RoutinesScreen(nav) }
        composable("rutina/{id}", id) { RoutineScreen(intArg(it, "id"), nav) }
        composable("entrenos") { WorkoutsScreen(nav) }
        composable("notifs") { NotificationsScreen(nav) }
        composable("inbox") { InboxScreen(nav) }
        composable("chat/{id}", id) { ChatScreen(intArg(it, "id"), nav) }
        composable("tienda") { StoreScreen(nav) }
        composable("producto/{id}", id) { ProductScreen(intArg(it, "id"), nav) }
        composable("pedidos") { OrdersScreen(nav) }
        composable("encuestas") { PollsScreen(nav) }
        composable("membresia") { MembershipScreen(nav) }
        composable("mas") { MoreScreen(nav) }
        composable("ajustes") { SettingsScreen(nav) }
        composable("editar") { EditProfileScreen(nav) }
        composable("crear") { ComposeScreen(nav) }
        composable("buscar") { SearchScreen(nav) }
        composable("guardados") { SavedScreen(nav) }
        composable("progreso/{id}", id) { ProgressScreen(intArg(it, "id"), nav) }
        composable("prs/{id}", id) { PrsScreen(intArg(it, "id"), nav) }
        composable("insignias") { BadgesScreen(nav) }
        composable("noticias") { NewsScreen(nav) }
        composable("admin") { AdminScreen(nav) }
    }
}

/** Solo para pruebas de capturas: abre el menú en una pantalla concreta. */
@Composable
fun ShellAt(route: String) = Shell(route)
