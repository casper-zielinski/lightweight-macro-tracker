package at.casperzielinski.macrotracker.sync

import android.content.SharedPreferences
import at.casperzielinski.macrotracker.domain.LogSource
import java.io.IOException
import java.net.URLEncoder
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class User(val id: String, val email: String)

/** Ein Item, das online liegt, noch ohne Inhalt. [version] ändert sich mit jedem Hochladen. */
@Serializable
data class OnlineItem(val id: String, val date: String, @SerialName("updated_at") val version: String)

/** Der Server hat abgelehnt. [code] ist der Fehlercode von Supabase, z. B. `otp_expired`. */
class SupabaseException(val status: Int, val code: String?) : IOException("Supabase $status $code")

/** Optionaler Account, Anmeldung per Code aus der E-Mail. */
interface Account {
    val user: StateFlow<User?>

    suspend fun sendCode(email: String)
    suspend fun signIn(email: String, code: String)

    /** Klappt auch offline. Lokale Daten bleiben. */
    suspend fun signOut()
}

/** Die Online-Seite des Syncs, nur Zeilen des angemeldeten Nutzers. */
interface RemoteLogs {
    suspend fun list(): List<OnlineItem>
    suspend fun get(ids: List<String>): List<SharedLog>

    /** Legt an oder überschreibt. */
    suspend fun put(items: List<SharedLog>)
    suspend fun delete(ids: List<String>)
}

/**
 * Spricht direkt mit den HTTP-Schnittstellen von Supabase (Auth und PostgREST).
 * Ohne Anmeldung gibt es keine einzige Anfrage.
 */
class Supabase(
    private val prefs: SharedPreferences,
    private val http: Http = UrlConnectionHttp,
    private val clock: Clock = Clock.systemUTC(),
) : Account, RemoteLogs, RemoteStreaks {
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionLock = Mutex()
    private var session: Session? = prefs.getString(SESSION, null)?.let { saved ->
        runCatching { json.decodeFromString<Session>(saved) }.getOrNull()
    }
    private val userState = MutableStateFlow(session?.user)
    override val user: StateFlow<User?> = userState.asStateFlow()

    override suspend fun sendCode(email: String) {
        auth("otp", buildJsonObject { put("email", email); put("create_user", true) })
    }

    override suspend fun signIn(email: String, code: String) {
        val body = buildJsonObject { put("type", "email"); put("email", email); put("token", code) }
        val new = decode<SessionResponse>(auth("verify", body)).toSession()
        sessionLock.withLock { save(new) }
    }

    override suspend fun signOut() {
        val token = sessionLock.withLock { session?.accessToken.also { save(null) } }
        // Ohne Verbindung läuft die Sitzung auf dem Server von selbst ab.
        if (token != null) {
            try {
                auth("logout?scope=local", body = null, token)
            } catch (_: IOException) {
            }
        }
    }

    override suspend fun list(): List<OnlineItem> = buildList {
        do {
            val after = lastOrNull()?.let { "&id=gt.${it.id}" }.orEmpty()
            val page = decode<List<OnlineItem>>(rest(LOGS, "GET", "select=id,date,updated_at&order=id&limit=$PAGE$after"))
            addAll(page)
        } while (page.size == PAGE)
    }

    override suspend fun get(ids: List<String>): List<SharedLog> = ids.chunked(IDS_PER_REQUEST).flatMap { part ->
        decode<List<Row>>(rest(LOGS, "GET", "select=id,date,logged_at,source,section,name,portions&id=${inList(part)}")).map { it.toShared() }
    }

    override suspend fun put(items: List<SharedLog>) {
        val userId = user.value?.id ?: throw signedOut()
        items.chunked(ROWS_PER_REQUEST).forEach { part ->
            val rows = part.map { Row(userId, it.id, it.date, Instant.ofEpochMilli(it.loggedAtMillis).toString(), it.source, it.section, it.name, it.portions) }
            rest(LOGS, "POST", "on_conflict=user_id,id", json.encodeToString(rows))
        }
    }

    override suspend fun delete(ids: List<String>) {
        ids.chunked(IDS_PER_REQUEST).forEach { rest(LOGS, "DELETE", "id=${inList(it)}") }
    }

    override suspend fun streaks(): List<DeviceStreak> =
        decode<List<StreakRow>>(rest(STREAKS, "GET", "select=device_id,days,reset_at")).map { it.toStreak() }

    override suspend fun putStreak(streak: DeviceStreak) {
        val userId = user.value?.id ?: throw signedOut()
        val row = StreakRow(userId, streak.deviceId, streak.days, streak.resetAtMillis?.let { Instant.ofEpochMilli(it).toString() })
        rest(STREAKS, "POST", "on_conflict=user_id,device_id", json.encodeToString(row))
    }

    private fun inList(ids: List<String>) = "in." + URLEncoder.encode(ids.joinToString(",", "(", ")"), "UTF-8")

    private suspend fun rest(table: String, method: String, query: String, body: String? = null): String {
        val headers = buildMap {
            put("Authorization", "Bearer ${accessToken()}")
            if (body != null) put("Prefer", "resolution=merge-duplicates,return=minimal")
        }
        return send(method, "$URL/rest/v1/$table?$query", headers, body)
    }

    private suspend fun auth(path: String, body: JsonObject?, token: String? = null): String =
        send("POST", "$URL/auth/v1/$path", token?.let { mapOf("Authorization" to "Bearer $it") }.orEmpty(), body?.toString().orEmpty())

    private suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): String {
        val all = mapOf(
            "apikey" to PUBLISHABLE_KEY,
            "Content-Type" to "application/json",
            "X-Supabase-Api-Version" to "2024-01-01",
        ) + headers
        val response = http.send(HttpRequest(method, url, all, body))
        if (!response.isSuccess) throw SupabaseException(response.status, errorCode(response.body))
        return response.body
    }

    /** Erneuert die Sitzung kurz vor Ablauf. Lehnt der Server das ab, ist man abgemeldet. */
    private suspend fun accessToken(): String = sessionLock.withLock {
        val current = session ?: throw signedOut()
        if (clock.instant().epochSecond < current.expiresAt - REFRESH_MARGIN_SECONDS) return@withLock current.accessToken
        try {
            val body = buildJsonObject { put("refresh_token", current.refreshToken) }
            val renewed = decode<SessionResponse>(auth("token?grant_type=refresh_token", body)).toSession()
            save(renewed)
            renewed.accessToken
        } catch (e: SupabaseException) {
            if (e.status !in 400..403) throw e
            save(null)
            throw signedOut()
        }
    }

    private fun save(new: Session?) {
        session = new
        prefs.edit().apply { if (new == null) remove(SESSION) else putString(SESSION, json.encodeToString(new)) }.apply()
        userState.value = new?.user
    }

    private fun signedOut() = SupabaseException(401, SIGNED_OUT)

    /** Eine Antwort, die kein passendes JSON ist, kommt nicht von Supabase, sondern z. B. von einem Hotel-WLAN. */
    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: IllegalArgumentException) {
        throw IOException("Unexpected response", e)
    }

    private fun errorCode(body: String): String? = try {
        json.decodeFromString<JsonObject>(body).let { it["error_code"] ?: it["code"] }?.jsonPrimitive?.contentOrNull
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun SessionResponse.toSession() =
        Session(accessToken, refreshToken, clock.instant().epochSecond + expiresIn, user.id, user.email.orEmpty())

    @Serializable
    private data class Session(
        val accessToken: String,
        val refreshToken: String,
        val expiresAt: Long,
        val userId: String,
        val email: String,
    ) {
        val user get() = User(userId, email)
    }

    @Serializable
    private data class SessionResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        @SerialName("expires_in") val expiresIn: Long,
        val user: UserResponse,
    )

    @Serializable
    private data class UserResponse(val id: String, val email: String? = null)

    @Serializable
    private data class Row(
        @SerialName("user_id") val userId: String? = null,
        val id: String,
        val date: String,
        @SerialName("logged_at") val loggedAt: String,
        val source: LogSource,
        val section: String?,
        val name: String?,
        val portions: List<SharedPortion>,
    ) {
        fun toShared() =
            SharedLog(id, date, OffsetDateTime.parse(loggedAt).toInstant().toEpochMilli(), source, section, name, portions)
    }

    @Serializable
    private data class StreakRow(
        @SerialName("user_id") val userId: String? = null,
        @SerialName("device_id") val deviceId: String,
        val days: Map<String, Long>,
        @SerialName("reset_at") val resetAt: String?,
    ) {
        fun toStreak() = DeviceStreak(deviceId, days, resetAt?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() })
    }

    companion object {
        const val SIGNED_OUT = "signed_out"

        // Beides ist öffentlich. Was ein Nutzer sehen und ändern darf, regelt die Datenbank.
        private const val URL = "https://lvkpnncqoeliwwrdvcsg.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_LG_l1ozEXqb-Nx5tstAgWA_o8G1Zd4U"

        private const val LOGS = "log_items"
        private const val STREAKS = "streaks"
        private const val SESSION = "session"
        private const val REFRESH_MARGIN_SECONDS = 60
        private const val PAGE = 1000
        private const val IDS_PER_REQUEST = 100
        private const val ROWS_PER_REQUEST = 200
    }
}
