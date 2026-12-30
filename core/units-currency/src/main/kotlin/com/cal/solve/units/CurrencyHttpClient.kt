package com.cal.solve.units

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI

/**
 * Zero-cost, no-API-key HTTP fetchers using standard JDK HttpURLConnection:
 * - Primary: Frankfurter API (https://api.frankfurter.dev) — 219 currencies incl. INR, official central bank rates.
 * - Fallback: fawazahmed0/exchange-api CDN JSON (https://cdn.jsdelivr.net) — daily updated, no key.
 */
class FrankfurterRateFetcher(
    private val endpoint: String = "https://api.frankfurter.dev/v1/latest?base=USD",
    private val json: Json = Json { ignoreUnknownKeys = true },
) : ExchangeRateFetcher {

    override suspend fun fetchRates(): CurrencyRateTable {
        val body = httpGet(endpoint)
        val root = json.parseToJsonElement(body).jsonObject
        val base = root["base"]?.jsonPrimitive?.content ?: "USD"
        val date = root["date"]?.jsonPrimitive?.content ?: "unknown"
        val ratesObj = root["rates"]?.jsonObject ?: error("Missing 'rates' in Frankfurter response")
        val map = linkedMapOf(base to "1")
        for ((k, v) in ratesObj) {
            map[k.uppercase()] = v.jsonPrimitive.content
        }
        return CurrencyRateTable(
            base = base.uppercase(),
            asOfDate = date,
            source = "frankfurter.dev",
            rates = map,
        )
    }
}

class FawazCdnRateFetcher(
    private val endpoint: String = "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.min.json",
    private val json: Json = Json { ignoreUnknownKeys = true },
) : ExchangeRateFetcher {

    override suspend fun fetchRates(): CurrencyRateTable {
        val body = httpGet(endpoint)
        val root = json.parseToJsonElement(body).jsonObject
        val date = root["date"]?.jsonPrimitive?.content ?: "unknown"
        val usdObj = root["usd"]?.jsonObject ?: error("Missing 'usd' rates in CDN response")
        val map = linkedMapOf("USD" to "1")
        for ((k, v) in usdObj) {
            map[k.uppercase()] = v.jsonPrimitive.content
        }
        return CurrencyRateTable(
            base = "USD",
            asOfDate = date,
            source = "fawazahmed0-cdn",
            rates = map,
        )
    }
}

internal fun httpGet(urlStr: String, timeoutMs: Int = 8_000): String {
    val conn = (URI(urlStr).toURL().openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = conn.responseCode
        if (code !in 200..299) {
            error("HTTP $code from $urlStr")
        }
        return BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
    } finally {
        conn.disconnect()
    }
}
