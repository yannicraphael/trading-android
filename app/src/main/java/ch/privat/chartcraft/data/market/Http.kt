package ch.privat.chartcraft.data.market

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TIMEOUT_MS = 15_000

/** Liest eine Adresse als Text. Wirft bei einem Fehler [MarketException]. */
typealias HttpGet = suspend (url: String, headers: Map<String, String>) -> String

/** Folgt keinen Weiterleitungen, damit der Schlüssel nie an eine andere Adresse geht. */
val httpGet: HttpGet = { url, headers ->
    withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "ChartCraft")
            headers.forEach(connection::setRequestProperty)
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw MarketException(problemOf(status), IOException("HTTP $status"))
            connection.inputStream.use { it.readBytes().decodeToString() }
        } catch (e: IOException) {
            throw MarketException(MarketProblem.OFFLINE, e)
        } finally {
            connection.disconnect()
        }
    }
}

internal fun problemOf(status: Int): MarketProblem = when (status) {
    401 -> MarketProblem.KEY_REJECTED
    403 -> MarketProblem.RIGHT_MISSING
    404 -> MarketProblem.PAIR_MISSING
    429 -> MarketProblem.TOO_MANY_REQUESTS
    else -> MarketProblem.UNREADABLE
}
