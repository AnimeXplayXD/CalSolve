package com.cal.solve.units

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class UnitsAndCurrencyTest {

    @Test
    fun physicalUnitsConvertAccuratelyWithSteps() {
        val kmToM = UnitConverter.convert(BigDecimal("2.5"), "km", "m")
        assertEquals("2500", kmToM.formattedOutput)
        assertEquals(2, kmToM.steps.size)

        val cToF = UnitConverter.convert(BigDecimal("100"), "C", "F")
        assertEquals("212", cToF.formattedOutput)

        val fToC = UnitConverter.convert(BigDecimal("32"), "F", "C")
        assertEquals("0", fToC.formattedOutput)

        val lToMl = UnitConverter.convert(BigDecimal("1.5"), "L", "mL")
        assertEquals("1500", lToMl.formattedOutput)

        val hToS = UnitConverter.convert(BigDecimal("2"), "h", "s")
        assertEquals("7200", hToS.formattedOutput)

        val kibToB = UnitConverter.convert(BigDecimal("1"), "KiB", "B")
        assertEquals("1024", kibToB.formattedOutput)
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompatibleUnitsAreRejected() {
        UnitConverter.convert(BigDecimal("10"), "m", "kg")
    }

    @Test
    fun currencyWorksOfflineAndFallsBackWhenPrimaryFails() = runBlocking {
        var saved: CurrencyRateTable? = null
        val memCache = object : CurrencyRateCache {
            override suspend fun load(): CurrencyRateTable? = saved
            override suspend fun save(table: CurrencyRateTable) {
                saved = table
            }
        }
        val failingPrimary = object : ExchangeRateFetcher {
            override suspend fun fetchRates(): CurrencyRateTable = error("Simulated outage")
        }
        val workingFallback = object : ExchangeRateFetcher {
            override suspend fun fetchRates(): CurrencyRateTable = CurrencyRateTable(
                base = "USD",
                asOfDate = "2026-12-30",
                source = "fawazahmed0-cdn",
                rates = mapOf("USD" to "1", "INR" to "85.00", "EUR" to "0.90"),
            )
        }

        val repo = CurrencyRepository(failingPrimary, workingFallback, memCache)
        // Offline baseline works immediately including INR.
        val offline = repo.loadInitial()
        assertEquals("bundled-offline-snapshot", offline.source)
        val offlineConv = repo.convert(BigDecimal("10"), "USD", "INR")
        assertEquals("845", offlineConv.formattedOutput)

        // Refresh fails over gracefully from primary to CDN fallback and persists cache.
        val refreshed = repo.refresh()
        assertTrue(refreshed.isSuccess)
        assertEquals("fawazahmed0-cdn", saved?.source)

        val liveConv = repo.convert(BigDecimal("10"), "USD", "INR")
        assertEquals("850", liveConv.formattedOutput)
        assertEquals("2026-12-30", liveConv.rateAsOfDate)
    }
}
