package at.casperzielinski.macrotracker.sync

import java.io.IOException
import java.net.URLDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Antwortet so wie Supabase, mit einer Tabelle im Speicher. */
class FakeSupabaseServer : Http {
    val rows = sortedMapOf<String, JsonObject>()
    val streaks = mutableMapOf<String, JsonObject>()
    val requests = mutableListOf<HttpRequest>()
    var isOffline = false
    var acceptsRefresh = true
    private var tokens = 0
    private var uploads = 0

    override suspend fun send(request: HttpRequest): HttpResponse {
        if (isOffline) throw IOException("offline")
        requests += request
        check(request.headers["apikey"].orEmpty().startsWith("sb_publishable_"))
        val path = request.url.substringAfter(".supabase.co").substringBefore("?")
        val query = request.url.substringAfter("?", "").split("&").associate {
            it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8")
        }
        return when (path) {
            "/auth/v1/otp" -> HttpResponse(200, "{}")
            "/auth/v1/logout" -> HttpResponse(204, "")
            "/auth/v1/verify" ->
                if (request.json()["token"]?.jsonPrimitive?.content == CODE) session() else error(403, "otp_expired")
            "/auth/v1/token" -> if (acceptsRefresh) session() else error(400, "refresh_token_not_found")
            "/rest/v1/log_items" -> table(request, query)
            "/rest/v1/streaks" -> streakTable(request, query)
            else -> error(404, "not_found")
        }
    }

    private fun streakTable(request: HttpRequest, query: Map<String, String>): HttpResponse {
        // Mehrere Geräte sind gleichzeitig angemeldet.
        if (!request.headers["Authorization"].orEmpty().startsWith("Bearer token")) return error(401, "PGRST301")
        if (request.method == "GET") {
            val columns = query.getValue("select").split(",")
            return HttpResponse(200, JsonArray(streaks.values.map { row -> JsonObject(columns.associateWith(row::getValue)) }).toString())
        }
        check(request.method == "POST" && query["on_conflict"] == "user_id,device_id")
        check("merge-duplicates" in request.headers.getValue("Prefer"))
        val row = request.json()
        check(row.getValue("user_id").jsonPrimitive.content == USER_ID)
        streaks[row.getValue("device_id").jsonPrimitive.content] = row
        return HttpResponse(201, "")
    }

    private fun table(request: HttpRequest, query: Map<String, String>): HttpResponse {
        if (request.headers["Authorization"] != "Bearer token$tokens") return error(401, "PGRST301")
        val id = query["id"].orEmpty()
        val ids = if (id.startsWith("in.")) id.removeSurrounding("in.(", ")").split(",").toSet() else null
        val matching = rows.filterKeys { (ids == null || it in ids) && (!id.startsWith("gt.") || it > id.drop(3)) }
        return when (request.method) {
            "GET" -> {
                val columns = query.getValue("select").split(",")
                val limit = query["limit"]?.toInt() ?: 1000
                val result = matching.values.take(limit).map { row -> JsonObject(columns.associateWith(row::getValue)) }
                HttpResponse(200, JsonArray(result).toString())
            }
            "POST" -> {
                check(query["on_conflict"] == "user_id,id" && "merge-duplicates" in request.headers.getValue("Prefer"))
                Json.parseToJsonElement(request.body!!).jsonArray.map { it.jsonObject }.forEach { row ->
                    check(row.getValue("user_id").jsonPrimitive.content == USER_ID)
                    // Wie der Trigger in der Datenbank.
                    rows[row.getValue("id").jsonPrimitive.content] = JsonObject(row + ("updated_at" to JsonPrimitive("v${++uploads}")))
                }
                HttpResponse(201, "")
            }
            "DELETE" -> {
                checkNotNull(ids)
                rows.keys.removeAll(ids)
                HttpResponse(204, "")
            }
            else -> error(405, "method")
        }
    }

    private fun session(): HttpResponse {
        tokens++
        return HttpResponse(
            200,
            """{"access_token":"token$tokens","token_type":"bearer","expires_in":3600,"refresh_token":"refresh$tokens",
                "user":{"id":"$USER_ID","email":"casper@example.com","aud":"authenticated"}}""",
        )
    }

    private fun error(status: Int, code: String) = HttpResponse(status, """{"code":"$code","message":"$code"}""")
    private fun HttpRequest.json() = Json.parseToJsonElement(body!!).jsonObject

    companion object {
        const val CODE = "123456"
        const val USER_ID = "11111111-1111-4111-8111-111111111111"
    }
}
