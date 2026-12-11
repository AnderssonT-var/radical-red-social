package club.radicalapparel.app

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

var BASE = "https://radicalapparel.club"

class ApiError(message: String, val code: Int = 0) : Exception(message)

/** Guarda la cookie de sesión (`rt`) entre aperturas de la app. */
private class Jar(ctx: Context) : CookieJar {
    private val sp = ctx.getSharedPreferences("jar", Context.MODE_PRIVATE)
    private val mem = mutableMapOf<String, Cookie>()

    init {
        val u = BASE.toHttpUrl()
        sp.all.values.forEach { v -> (v as? String)?.let { s -> Cookie.parse(u, s)?.let { c -> mem[c.name] = c } } }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = System.currentTimeMillis()
        cookies.forEach { if (it.expiresAt < now) mem.remove(it.name) else mem[it.name] = it }
        val e = sp.edit().clear()
        mem.values.forEach { e.putString(it.name, it.toString()) }
        e.apply()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return mem.values.filter { it.expiresAt > now }
    }

    @Synchronized
    fun clear() { mem.clear(); sp.edit().clear().apply() }
}

object Net {
    private lateinit var jar: Jar
    private lateinit var client: OkHttpClient
    private lateinit var app: Context
    private val JSON = "application/json; charset=utf-8".toMediaType()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        jar = Jar(app)
        client = OkHttpClient.Builder()
            .cookieJar(jar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    fun okClient() = client
    fun forgetSession() = jar.clear()

    private suspend fun call(req: Request): String = withContext(Dispatchers.IO) {
        try {
            client.newCall(req).execute().use { r ->
                val txt = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val msg = runCatching { JSONObject(txt).optString("error") }.getOrNull().orEmpty()
                    if (r.code == 401 && Session.user != null) Session.expire()
                    throw ApiError(msg.ifBlank { "Error ${r.code}" }, r.code)
                }
                txt
            }
        } catch (e: ApiError) {
            throw e
        } catch (e: java.io.IOException) {
            throw ApiError("Sin conexión. Revisa tu internet.")
        }
    }

    private fun builder(path: String) = Request.Builder().url(BASE + "/api/" + path.trimStart('/')).header("X-Client", "native")

    suspend fun get(path: String): String = call(builder(path).get().build())

    suspend fun send(method: String, path: String, body: JSONObject? = null): String {
        val rb: RequestBody = (body ?: JSONObject()).toString().toRequestBody(JSON)
        return call(builder(path).method(method, rb).build())
    }

    suspend fun multipart(method: String, path: String, fields: Map<String, String>, fileField: String? = null, file: Uri? = null): String {
        val mb = MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach { (k, v) -> mb.addFormDataPart(k, v) }
        if (fileField != null && file != null) {
            val cr = app.contentResolver
            val mime = cr.getType(file) ?: "application/octet-stream"
            val ext = when {
                mime.contains("png") -> "png"; mime.contains("webp") -> "webp"; mime.contains("mp4") -> "mp4"
                mime.contains("quicktime") -> "mov"; mime.contains("video") -> "mp4"; else -> "jpg"
            }
            val bytes = withContext(Dispatchers.IO) { cr.openInputStream(file)?.use { it.readBytes() } } ?: throw ApiError("No se pudo leer el archivo")
            if (bytes.size > 60 * 1024 * 1024) throw ApiError("El archivo es muy pesado (máx. 60 MB)")
            mb.addFormDataPart(fileField, "archivo.$ext", bytes.toRequestBody(mime.toMediaType()))
        }
        return call(builder(path).method(method, mb.build()).build())
    }

    // atajos que devuelven JSON ya parseado
    suspend fun obj(path: String) = JSONObject(get(path))
    suspend fun arr(path: String) = JSONArray(get(path))
    suspend fun post(path: String, body: JSONObject? = null) = JSONObject(send("POST", path, body).ifBlank { "{}" })
    suspend fun put(path: String, body: JSONObject? = null) = JSONObject(send("PUT", path, body).ifBlank { "{}" })
    suspend fun delete(path: String) = JSONObject(send("DELETE", path).ifBlank { "{}" })
}

/** Usuario en sesión y contadores (notificaciones, mensajes). */
object Session {
    var user by mutableStateOf<JSONObject?>(null)
    var notifications by mutableStateOf(0)
    var messages by mutableStateOf(0)
    var expired by mutableStateOf(false)

    val id get() = user?.optInt("id") ?: 0
    val role get() = user?.optString("role").orEmpty()
    val isStaff get() = role == "owner" || role == "admin"
    val isCoach get() = role == "coach"

    fun expire() { user = null; expired = true }

    suspend fun refresh() {
        val j = Net.obj("auth/me")
        user = j.optJSONObject("user")
        j.optJSONObject("counters")?.let { notifications = it.optInt("notifications"); messages = it.optInt("messages") }
    }

    suspend fun counters() {
        val j = Net.obj("counters"); notifications = j.optInt("notifications"); messages = j.optInt("messages")
    }

    suspend fun logout() {
        runCatching { Net.post("auth/logout") }
        Net.forgetSession(); user = null
    }
}

// ---------- ayudas de JSON ----------
fun JSONObject.s(k: String, d: String = ""): String = if (isNull(k)) d else optString(k, d)
fun JSONObject.i(k: String, d: Int = 0): Int = if (isNull(k)) d else optInt(k, d)
fun JSONObject.l(k: String): Long = if (isNull(k)) 0L else optLong(k, 0L)
fun JSONObject.d(k: String, def: Double = 0.0): Double = if (isNull(k)) def else optDouble(k, def)
fun JSONObject.b(k: String): Boolean = if (isNull(k)) false else when (val v = opt(k)) { is Boolean -> v; is Number -> v.toInt() != 0; is String -> v == "1" || v == "true"; else -> false }
fun JSONObject.o(k: String): JSONObject? = optJSONObject(k)
fun JSONObject.a(k: String): JSONArray = optJSONArray(k) ?: JSONArray()
fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray.strs(): List<String> = (0 until length()).map { optString(it) }
fun JSONObject.hasVal(k: String) = has(k) && !isNull(k)

/** `/uploads/x.jpg` → URL absoluta. */
fun media(p: String?): String? = when {
    p.isNullOrBlank() -> null
    p.startsWith("http") -> p
    else -> BASE + (if (p.startsWith("/")) p else "/$p")
}

fun jsonOf(vararg pairs: Pair<String, Any?>): JSONObject {
    val o = JSONObject()
    pairs.forEach { (k, v) -> o.put(k, v ?: JSONObject.NULL) }
    return o
}

// ---------- fechas ----------
private val srvFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

fun parseSrv(s: String?): Date? = runCatching { srvFmt.parse(s ?: "") }.getOrNull()

fun ago(s: String?): String {
    val d = parseSrv(s) ?: return ""
    val sec = (System.currentTimeMillis() - d.time) / 1000
    return when {
        sec < 60 -> "ahora"
        sec < 3600 -> "${sec / 60} min"
        sec < 86400 -> "${sec / 3600} h"
        sec < 86400 * 7 -> "${sec / 86400} d"
        else -> SimpleDateFormat("d MMM", Locale("es")).format(d)
    }
}

fun dayLabel(s: String?): String {
    val d = parseSrv(s) ?: runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(s ?: "") }.getOrNull() ?: return s.orEmpty()
    return SimpleDateFormat("d MMM yyyy", Locale("es")).format(d)
}

fun endsIn(s: String?): String {
    val d = parseSrv(s) ?: return ""
    val sec = (d.time - System.currentTimeMillis()) / 1000
    return when {
        sec <= 0 -> "Terminó"
        sec < 3600 -> "Termina en ${sec / 60} min"
        sec < 86400 -> "Termina en ${sec / 3600} h"
        else -> "Termina en ${sec / 86400} d"
    }
}

fun money(cents: Int) = "$" + String.format(Locale.US, "%.2f", cents / 100.0)
fun money(v: Double) = "$" + (if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.2f", v))
fun num(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
