package com.cal.solve.units

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import kotlin.concurrent.Volatile

/**
 * Offline-first multiplatform currency repository:
 * 1. Always converts offline using cached table or bundled snapshot.
 * 2. On [refresh], tries [primaryFetcher] (Frankfurter), then [fallbackFetcher] (fawazahmed0 CDN),
 *    persisting whichever succeeds — never crashing if offline.
 */
class CurrencyRepository(
    private val primaryFetcher: ExchangeRateFetcher = FrankfurterRateFetcher(),
    private val fallbackFetcher: ExchangeRateFetcher = FawazCdnRateFetcher(),
    private val cache: CurrencyRateCache? = null,
    private val bundledSnapshot: CurrencyRateTable = CurrencySnapshot.bundledBaseline,
) {
    private val dm = UnitConverter.DM

    @Volatile
    private var currentTable: CurrencyRateTable = bundledSnapshot

    suspend fun loadInitial(): CurrencyRateTable {
        val cached = runCatching { cache?.load() }.getOrNull()
        currentTable = cached ?: bundledSnapshot
        return currentTable
    }

    suspend fun refresh(): Result<CurrencyRateTable> {
        val primary = runCatching { primaryFetcher.fetchRates() }
        val table = primary.getOrElse {
            val fallback = runCatching { fallbackFetcher.fetchRates() }
            fallback.getOrElse { err ->
                return Result.failure(err)
            }
        }
        currentTable = table
        runCatching { cache?.save(table) }
        return Result.success(table)
    }

    fun currentRates(): CurrencyRateTable = currentTable

    fun convert(
        amount: String,
        fromCurrency: String,
        toCurrency: String,
        displayScale: Int = 2,
    ): ConversionResult = convert(BigDecimal.parseString(amount.trim()), fromCurrency, toCurrency, displayScale)

    fun convert(
        amount: BigDecimal,
        fromCurrency: String,
        toCurrency: String,
        displayScale: Int = 2,
    ): ConversionResult {
        val table = currentTable
        val from = fromCurrency.trim().uppercase()
        val to = toCurrency.trim().uppercase()
        val fromRate = table.rates[from]?.let { BigDecimal.parseString(it) }
            ?: throw IllegalArgumentException("Unsupported currency code: $from")
        val toRate = table.rates[to]?.let { BigDecimal.parseString(it) }
            ?: throw IllegalArgumentException("Unsupported currency code: $to")

        val inBase = amount.divide(fromRate, dm)
        val out = inBase.multiply(toRate, dm)
        val crossRate = toRate.divide(fromRate, dm)
        val amtStr = UnitConverter.format(amount, maxOf(displayScale, 4))
        val outStr = UnitConverter.format(out, displayScale)

        val steps = listOf(
            ConversionStep(
                index = 1,
                title = "Look up cached cross-rate",
                expressionPlain = "1 $from = ${UnitConverter.format(crossRate, 6)} $to",
                explanation = "Rates from ${table.source} as of ${table.asOfDate} (base ${table.base}).",
            ),
            ConversionStep(
                index = 2,
                title = "Multiply amount by exchange rate",
                expressionPlain = "$amtStr $from × ${UnitConverter.format(crossRate, 6)} = $outStr $to",
                explanation = "Intermediate USD amount: ${UnitConverter.format(inBase, 4)} ${table.base}.",
            ),
        )

        return ConversionResult(
            category = UnitCategory.CURRENCY,
            inputValue = amtStr,
            fromCode = from,
            toCode = to,
            formattedOutput = outStr,
            exactOutput = UnitConverter.stripTrailingZerosPlain(out.toStringExpanded()),
            steps = steps,
            rateAsOfDate = table.asOfDate,
            rateSource = table.source,
        )
    }
}
