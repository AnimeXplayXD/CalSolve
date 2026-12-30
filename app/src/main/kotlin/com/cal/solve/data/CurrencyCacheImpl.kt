package com.cal.solve.data

import com.cal.solve.units.CurrencyRateCache
import com.cal.solve.units.CurrencyRateTable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomCurrencyRateCache(
    private val dao: CalSolveDao,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : CurrencyRateCache {

    override suspend fun load(): CurrencyRateTable? {
        val row = dao.loadRates() ?: return null
        val rates: Map<String, String> = runCatching {
            json.decodeFromString<Map<String, String>>(row.ratesJson)
        }.getOrNull() ?: return null
        return CurrencyRateTable(
            base = row.base,
            asOfDate = row.asOfDate,
            source = row.source,
            rates = rates,
        )
    }

    override suspend fun save(table: CurrencyRateTable) {
        dao.saveRates(
            CachedCurrencyRatesEntity(
                id = 1,
                base = table.base,
                asOfDate = table.asOfDate,
                source = table.source,
                ratesJson = json.encodeToString(table.rates),
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }
}
