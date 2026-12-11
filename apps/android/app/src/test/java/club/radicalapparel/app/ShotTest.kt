package club.radicalapparel.app

import android.graphics.Bitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
class ShotTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun snap(name: String) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle()
        val v = rule.activity.window.decorView
        val w = v.width.takeIf { it > 0 } ?: 1170; val h = v.height.takeIf { it > 0 } ?: 2532
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File("/tmp/shots-app").mkdirs()
        File("/tmp/shots-app/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitNet(ms: Long = 3500) { val end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end) { rule.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(60) } }

    @Test
    fun shots() {
        BASE = "http://localhost:3120"
        Net.init(ApplicationProvider.getApplicationContext())
        WebIcons.init(ApplicationProvider.getApplicationContext())
        val only = System.getenv("SHOTS")?.split(",")?.filter { it.isNotBlank() }
        coil.Coil.setImageLoader(coil.ImageLoader.Builder(ApplicationProvider.getApplicationContext<android.content.Context>()).okHttpClient(Net.okClient()).crossfade(false).build())
        runBlocking { val j = Net.post("auth/login", jsonOf("email" to (System.getenv("SHOT_USER") ?: "andersson") + "@radical.test", "password" to "radical123")); Session.user = j.o("user"); Session.refresh() }
        var dest by androidx.compose.runtime.mutableStateOf("login")
        rule.setContent {
            RadicalTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(C.Bg)) {
                    when (dest) {
                        "login" -> AuthFlow()
                        else -> ShellAt(dest)
                    }
                }
            }
        }
        waitNet(600); Session.user = null; snap("00-login"); waitNet(100)
        runBlocking { val j = Net.post("auth/login", jsonOf("email" to (System.getenv("SHOT_USER") ?: "andersson") + "@radical.test", "password" to "radical123")); Session.user = j.o("user") }
        for (d in listOf("home", "ranking", "retos", "ejercicios", "perfil", "mas", "ejercicio/3", "rutina/4", "reto/1", "post/2", "user/3", "notifs", "inbox", "chat/6", "tienda", "producto/6", "pedidos", "encuestas", "membresia", "ajustes", "editar", "crear", "buscar", "guardados", "progreso/1", "prs/1", "insignias", "noticias", "entrenos", "rutinas")) {
            if (only != null && d !in only) continue
            dest = d; waitNet(2200); snap("01-" + d.replace('/', '_'))
        }
        if (only != null && "paytabs" in only) for (t in listOf("resumen", "revisar", "miembros", "pagos", "planes")) {
            payStartTab = t; adminStartTab = "pagos"; dest = "home"; waitNet(150); dest = "admin"; waitNet(2200); snap("03-pay_$t")
        }
        if (only == null || "admin" in only) for (t in listOf("resumen", "validar", "usuarios", "retos", "temporadas", "puntos", "anuncios", "tienda", "pagos", "insignias", "reportes")) {
            adminStartTab = t; dest = "home"; waitNet(150); dest = "admin"; waitNet(2200); snap("02-admin_$t")
        }
    }
}
