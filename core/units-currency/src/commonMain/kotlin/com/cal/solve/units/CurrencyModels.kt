package com.cal.solve.units

import kotlinx.serialization.Serializable

/**
 * Exchange-rate table normalized to `base = "USD"`.
 * Every conversion works identically offline via cross-rate `rates[to] / rates[from]`.
 */
@Serializable
data class CurrencyRateTable(
    val base: String = "USD",
    val asOfDate: String,
    val source: String,
    val rates: Map<String, String>,
)

interface ExchangeRateFetcher {
    suspend fun fetchRates(): CurrencyRateTable
}

interface CurrencyRateCache {
    suspend fun load(): CurrencyRateTable?
    suspend fun save(table: CurrencyRateTable)
}
