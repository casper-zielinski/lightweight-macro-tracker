package at.casperzielinski.macrotracker.sync

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HttpRequest(val method: String, val url: String, val headers: Map<String, String>, val body: String? = null)

data class HttpResponse(val status: Int, val body: String) {
    val isSuccess get() = status in 200..299
}

/** Im Test durch einen nachgebauten Server ersetzt. Wirft IOException, wenn keine Verbindung zustande kommt. */
fun interface Http {
    suspend fun send(request: HttpRequest): HttpResponse
}

/** Reicht für die paar Anfragen, deshalb keine eigene HTTP-Bibliothek. */
object UrlConnectionHttp : Http {
    private const val TIMEOUT_MILLIS = 15_000

    override suspend fun send(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val connection = URL(request.url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = request.method
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.useCaches = false
            request.headers.forEach(connection::setRequestProperty)
            if (request.body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(request.body.toByteArray()) }
            }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            HttpResponse(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    }
}
