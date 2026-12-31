package com.cal.solve.units

/**
 * Exact SI-based physical unit definitions (100% offline, zero network required).
 */
object UnitRegistry {

    val physicalUnits: List<UnitDef> = listOf(
        // LENGTH (base: meter)
        UnitDef("mm", "mm", "Millimeter", UnitCategory.LENGTH, "0.001"),
        UnitDef("cm", "cm", "Centimeter", UnitCategory.LENGTH, "0.01"),
        UnitDef("m", "m", "Meter", UnitCategory.LENGTH, "1"),
        UnitDef("km", "km", "Kilometer", UnitCategory.LENGTH, "1000"),
        UnitDef("in", "in", "Inch", UnitCategory.LENGTH, "0.0254"),
        UnitDef("ft", "ft", "Foot", UnitCategory.LENGTH, "0.3048"),
        UnitDef("yd", "yd", "Yard", UnitCategory.LENGTH, "0.9144"),
        UnitDef("mi", "mi", "Mile", UnitCategory.LENGTH, "1609.344"),

        // AREA (base: square meter)
        UnitDef("mm2", "mm²", "Square millimeter", UnitCategory.AREA, "0.000001"),
        UnitDef("cm2", "cm²", "Square centimeter", UnitCategory.AREA, "0.0001"),
        UnitDef("m2", "m²", "Square meter", UnitCategory.AREA, "1"),
        UnitDef("km2", "km²", "Square kilometer", UnitCategory.AREA, "1000000"),
        UnitDef("ha", "ha", "Hectare", UnitCategory.AREA, "10000"),
        UnitDef("acre", "ac", "Acre", UnitCategory.AREA, "4046.8564224"),
        UnitDef("ft2", "ft²", "Square foot", UnitCategory.AREA, "0.09290304"),
        UnitDef("in2", "in²", "Square inch", UnitCategory.AREA, "0.00064516"),

        // VOLUME (base: liter)
        UnitDef("mL", "mL", "Milliliter", UnitCategory.VOLUME, "0.001"),
        UnitDef("L", "L", "Liter", UnitCategory.VOLUME, "1"),
        UnitDef("m3", "m³", "Cubic meter", UnitCategory.VOLUME, "1000"),
        UnitDef("tsp", "tsp", "Teaspoon (US)", UnitCategory.VOLUME, "0.00492892159375"),
        UnitDef("tbsp", "tbsp", "Tablespoon (US)", UnitCategory.VOLUME, "0.01478676478125"),
        UnitDef("floz", "fl oz", "Fluid ounce (US)", UnitCategory.VOLUME, "0.0295735295625"),
        UnitDef("cup", "cup", "Cup (US)", UnitCategory.VOLUME, "0.2365882365"),
        UnitDef("gal", "gal", "Gallon (US)", UnitCategory.VOLUME, "3.785411784"),

        // TIME (base: second)
        UnitDef("ms", "ms", "Millisecond", UnitCategory.TIME, "0.001"),
        UnitDef("s", "s", "Second", UnitCategory.TIME, "1"),
        UnitDef("min", "min", "Minute", UnitCategory.TIME, "60"),
        UnitDef("h", "h", "Hour", UnitCategory.TIME, "3600"),
        UnitDef("day", "d", "Day", UnitCategory.TIME, "86400"),
        UnitDef("week", "wk", "Week", UnitCategory.TIME, "604800"),
        UnitDef("year", "yr", "Year (365 days)", UnitCategory.TIME, "31536000"),

        // MASS (base: kilogram)
        UnitDef("mg", "mg", "Milligram", UnitCategory.MASS, "0.000001"),
        UnitDef("g", "g", "Gram", UnitCategory.MASS, "0.001"),
        UnitDef("kg", "kg", "Kilogram", UnitCategory.MASS, "1"),
        UnitDef("tonne", "t", "Metric tonne", UnitCategory.MASS, "1000"),
        UnitDef("oz", "oz", "Ounce", UnitCategory.MASS, "0.028349523125"),
        UnitDef("lb", "lb", "Pound", UnitCategory.MASS, "0.45359237"),

        // SPEED (base: m/s)
        UnitDef("m/s", "m/s", "Meters per second", UnitCategory.SPEED, "1"),
        UnitDef("km/h", "km/h", "Kilometers per hour", UnitCategory.SPEED, "0.2777777777777778"),
        UnitDef("mph", "mph", "Miles per hour", UnitCategory.SPEED, "0.44704"),
        UnitDef("knot", "kn", "Knot", UnitCategory.SPEED, "0.5144444444444444"),

        // TEMPERATURE (special affine handling)
        UnitDef("C", "°C", "Celsius", UnitCategory.TEMPERATURE, "1"),
        UnitDef("F", "°F", "Fahrenheit", UnitCategory.TEMPERATURE, "1"),
        UnitDef("K", "K", "Kelvin", UnitCategory.TEMPERATURE, "1"),

        // DATA (base: byte)
        UnitDef("B", "B", "Byte", UnitCategory.DATA, "1"),
        UnitDef("KB", "KB", "Kilobyte (SI 10³)", UnitCategory.DATA, "1000"),
        UnitDef("MB", "MB", "Megabyte (SI 10⁶)", UnitCategory.DATA, "1000000"),
        UnitDef("GB", "GB", "Gigabyte (SI 10⁹)", UnitCategory.DATA, "1000000000"),
        UnitDef("TB", "TB", "Terabyte (SI 10¹²)", UnitCategory.DATA, "1000000000000"),
        UnitDef("KiB", "KiB", "Kibibyte (2¹⁰)", UnitCategory.DATA, "1024"),
        UnitDef("MiB", "MiB", "Mebibyte (2²⁰)", UnitCategory.DATA, "1048576"),
        UnitDef("GiB", "GiB", "Gibibyte (2³⁰)", UnitCategory.DATA, "1073741824"),
    )

    private val byCode: Map<String, UnitDef> = physicalUnits.associateBy { it.code.lowercase() }

    fun find(code: String): UnitDef? = byCode[code.trim().lowercase()]

    fun unitsIn(category: UnitCategory): List<UnitDef> =
        physicalUnits.filter { it.category == category }
}
