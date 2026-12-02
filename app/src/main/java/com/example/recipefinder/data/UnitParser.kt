package com.example.recipefinder.data

/** Maps lowercase unit strings (and common abbreviations/plurals) to Unit enum values. */
val UNIT_LOOKUP: Map<String, Unit> = buildMap {
    fun reg(unit: Unit, vararg words: String) = words.forEach { put(it, unit) }

    reg(Unit.GRAM, "g", "gram", "grams", "gr")
    reg(Unit.KILOGRAM, "kg", "kilogram", "kilograms", "kilo", "kilos")
    reg(Unit.MILLIGRAM, "mg", "milligram", "milligrams")
    reg(Unit.LITER, "l", "liter", "liters", "litre", "litres")
    reg(Unit.MILLILITER, "ml", "milliliter", "milliliters", "millilitre", "millilitres")
    reg(Unit.FLUID_OUNCE, "fl oz", "fl. oz", "fl.oz", "floz", "fluid ounce", "fluid ounces")
    reg(Unit.CUP, "c", "cup", "cups")
    reg(Unit.TABLESPOON, "tbsp", "tbsps", "tbs", "tablespoon", "tablespoons", "T")
    reg(Unit.TEASPOON, "tsp", "tsps", "teaspoon", "teaspoons", "t")
    reg(Unit.OUNCE, "oz", "ounce", "ounces")
    reg(Unit.POUND, "lb", "lbs", "pound", "pounds")
    reg(Unit.INCH, "in", "inch", "inches", "\"")
    reg(Unit.FOOT, "ft", "foot", "feet", "'")
    reg(Unit.PIECE, "piece", "pieces", "pc", "pcs", "count")
    reg(Unit.WHOLE, "whole")
    reg(Unit.DASH, "dash", "dashes")
    reg(Unit.PINCH, "pinch", "pinches")
    reg(Unit.STICK, "stick", "sticks")
    reg(Unit.CLOVE, "clove", "cloves")
    reg(Unit.SPRIG, "sprig", "sprigs")
    reg(Unit.SLICE, "slice", "slices")
    reg(Unit.BUNCH, "bunch", "bunches")
    reg(Unit.HEAD, "head", "heads")
    reg(Unit.CAN, "can", "cans")
    reg(Unit.PACKAGE, "package", "packages", "pkg", "pkgs", "packet", "packets", "bag", "bags", "box", "boxes")
}

/**
 * Try to parse a quantity + unit out of a token that may have no space between them,
 * e.g. "1/4tsp", "2tbsp", "3oz". Returns null if no unit suffix is found.
 */
fun splitAttachedUnit(token: String): Pair<Double, Unit>? {
    // Try longest unit strings first to avoid "t" matching before "tbsp"
    val sorted = UNIT_LOOKUP.keys.sortedByDescending { it.length }
    val lower = token.lowercase()
    for (unitStr in sorted) {
        if (lower.endsWith(unitStr)) {
            val numPart = token.dropLast(unitStr.length)
            val qty = parseMixedNumber(numPart) ?: continue
            return qty to UNIT_LOOKUP[unitStr]!!
        }
    }
    return null
}

/** Parse a string that may be a whole number, a bare fraction, or a mixed number ("1 1/2"). */
fun parseMixedNumber(raw: String): Double? {
    val s = raw.trim()
    if (s.isEmpty()) return null

    // Mixed number with space: "1 1/2"
    val spaceIdx = s.indexOf(' ')
    if (spaceIdx > 0) {
        val whole = s.substring(0, spaceIdx).toDoubleOrNull() ?: return null
        val frac = parseBareDouble(s.substring(spaceIdx + 1).trim()) ?: return null
        return whole + frac
    }

    return parseBareDouble(s)
}

/** Parse a plain number or bare fraction "3/4". */
fun parseBareDouble(s: String): Double? {
    if (s.isEmpty()) return null
    val slashIdx = s.indexOf('/')
    if (slashIdx > 0) {
        val num = s.substring(0, slashIdx).toDoubleOrNull() ?: return null
        val den = s.substring(slashIdx + 1).toDoubleOrNull() ?: return null
        return if (den != 0.0) num / den else null
    }
    return s.toDoubleOrNull()
}
