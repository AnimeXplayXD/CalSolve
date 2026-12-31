package com.cal.solve.units

/**
 * Bundled baseline snapshot so currency conversion works even on very first launch
 * with zero internet connection. Users always see the visible "Rates as of" date
 * and can refresh live via Frankfurter (primary) or fawazahmed0 CDN (fallback).
 */
object CurrencySnapshot {
    val bundledBaseline = CurrencyRateTable(
        base = "USD",
        asOfDate = "2026-12-29",
        source = "bundled-offline-snapshot",
        rates = mapOf(
            "USD" to "1",
            "INR" to "84.50",
            "EUR" to "0.92",
            "GBP" to "0.79",
            "JPY" to "154.00",
            "AUD" to "1.52",
            "CAD" to "1.39",
            "CHF" to "0.88",
            "CNY" to "7.24",
            "SGD" to "1.34",
            "AED" to "3.6725",
            "SAR" to "3.75",
            "KRW" to "1395.00",
            "BRL" to "5.80",
            "MXN" to "20.10",
            "ZAR" to "18.10",
            "NZD" to "1.68",
            "HKD" to "7.78",
            "THB" to "34.40",
            "IDR" to "15850.00",
        ),
    )

    val displayNames: Map<String, String> = mapOf(
        "USD" to "US Dollar",
        "INR" to "Indian Rupee",
        "EUR" to "Euro",
        "GBP" to "British Pound",
        "JPY" to "Japanese Yen",
        "AUD" to "Australian Dollar",
        "CAD" to "Canadian Dollar",
        "CHF" to "Swiss Franc",
        "CNY" to "Chinese Yuan",
        "SGD" to "Singapore Dollar",
        "AED" to "UAE Dirham",
        "SAR" to "Saudi Riyal",
        "KRW" to "South Korean Won",
        "BRL" to "Brazilian Real",
        "MXN" to "Mexican Peso",
        "ZAR" to "South African Rand",
        "NZD" to "New Zealand Dollar",
        "HKD" to "Hong Kong Dollar",
        "THB" to "Thai Baht",
        "IDR" to "Indonesian Rupiah",
    )
}
