package com.example.recipefinder.data

data class ParsedRecipe(
    val title: String = "",
    val description: String = "",
    val preparationTime: Int = 0,
    val ingredients: List<Ingredient> = emptyList(),
    val steps: List<Step> = emptyList(),
    val sourceUrl: String = "",
    val scrapedImageUrls: List<String> = emptyList(),
)

private val NUMBERED_LINE = Regex("""^(?:step\s*)?(\d+)[.)]\s*(.*)$""", RegexOption.IGNORE_CASE)
private val TIME_PATTERN = Regex("""(\d+)\s*(hours?|hrs?|minutes?|mins?)""", RegexOption.IGNORE_CASE)
private val BULLET_PREFIX = Regex("""^[•*\-]\s*""")

// Range patterns like "1/4 to 1/2", "1-2", "1 or 2" — capture first value
private val RANGE_PATTERN = Regex("""^(.+?)\s*(?:to|-|or)\s*(.+)$""", RegexOption.IGNORE_CASE)


fun parseRecipeText(text: String): ParsedRecipe {
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) return ParsedRecipe()

    val stepIndices = findStepRun(lines)
    val steps = stepIndices.mapIndexedNotNull { position, lineIndex ->
        val match = NUMBERED_LINE.matchEntire(lines[lineIndex]) ?: return@mapIndexedNotNull null
        val content = match.groupValues[2].trim()
        if (content.isEmpty()) return@mapIndexedNotNull null
        val (stepTitle, stepDescription) = splitStepContent(content)
        Step(index = position + 1, title = stepTitle, description = stepDescription)
    }

    val remainingIndices = lines.indices.filterNot { it in stepIndices }
    val ingredients = mutableListOf<Ingredient>()
    val ingredientIndices = mutableSetOf<Int>()
    for (i in remainingIndices) {
        val ingredient = parseIngredientLine(lines[i]) ?: continue
        ingredients.add(ingredient)
        ingredientIndices.add(i)
    }

    val titleIndex = lines.indices.firstOrNull { it !in stepIndices && it !in ingredientIndices }
    val title = titleIndex?.let { lines[it] }.orEmpty().take(80)

    val descriptionLines = lines.indices
        .filter { it !in stepIndices && it !in ingredientIndices && it != titleIndex }
        .takeWhile { it < (stepIndices.minOrNull() ?: Int.MAX_VALUE) && it < (ingredientIndices.minOrNull() ?: Int.MAX_VALUE) }
        .map { lines[it] }
    val description = descriptionLines.joinToString(" ").trim()

    val preparationTime = TIME_PATTERN.findAll(text).sumOf { match ->
        val amount = match.groupValues[1].toIntOrNull() ?: 0
        val unitWord = match.groupValues[2].lowercase()
        if (unitWord.startsWith("h")) amount * 60 else amount
    }

    return ParsedRecipe(
        title = title,
        description = description,
        preparationTime = preparationTime,
        ingredients = ingredients,
        steps = steps,
    )
}

private fun findStepRun(lines: List<String>): Set<Int> {
    var bestRun = emptyList<Int>()
    var i = 0
    while (i < lines.size) {
        val firstMatch = NUMBERED_LINE.matchEntire(lines[i])
        if (firstMatch == null) {
            i++
            continue
        }
        var expectedNumber = firstMatch.groupValues[1].toIntOrNull() ?: 1
        val run = mutableListOf(i)
        var j = i + 1
        while (j < lines.size) {
            val match = NUMBERED_LINE.matchEntire(lines[j])
            if (match != null) {
                val number = match.groupValues[1].toIntOrNull()
                if (number == expectedNumber + 1) {
                    expectedNumber = number
                    run.add(j)
                    j++
                    continue
                } else {
                    break
                }
            }
            j++
        }
        if (run.size > bestRun.size) bestRun = run
        i = j
    }
    return bestRun.toSet()
}

private fun splitStepContent(content: String): Pair<String, String> {
    val sentenceEnd = content.indexOf('.')
    val words = content.split(Regex("\\s+"))
    val title = when {
        sentenceEnd in 1 until content.length - 1 -> content.substring(0, sentenceEnd)
        words.size > 6 -> words.take(6).joinToString(" ")
        else -> content
    }
    return title to content
}

private fun parseIngredientLine(rawLine: String): Ingredient? {
    val line = rawLine.replace(BULLET_PREFIX, "").trim()
    if (line.isEmpty()) return null

    // Check for a range like "1/4tsp to 1/2tsp sugar" or "1 to 2 cups flour"
    // Split off the name portion first by finding where the numeric+unit prefix ends
    var originalRange: String? = null

    // Tokenize: split on whitespace but keep tokens together
    val tokens = line.split(Regex("\\s+"))
    if (tokens.isEmpty()) return null

    // Try to parse quantity from the first one or two tokens (handles mixed numbers like "1 1/2")
    var qty: Double? = null
    var unitObj: Unit? = null
    var nameStartIndex: Int = 1

    // Check if first token has an attached unit ("1/4tsp")
    val attachedResult = splitAttachedUnit(tokens[0])
    if (attachedResult != null) {
        qty = attachedResult.first
        unitObj = attachedResult.second

        // Check if this is actually a range: "1/4tsp to 1/2tsp"
        val rest = tokens.drop(1)
        if (rest.isNotEmpty() && rest[0].lowercase() in listOf("to", "-", "or")) {
            originalRange = line
            // Use the first value/unit we parsed; skip over "to X..." tokens
            // Find where the name starts (after the second quantity+unit)
            val rangeEnd = if (rest.size >= 2) splitAttachedUnit(rest[1]) else null
            nameStartIndex = if (rangeEnd != null) 3 else 2
        } else {
            nameStartIndex = 1
        }
    } else {
        // Try mixed number: whole part in token[0], fraction in token[1] if it looks like "x/y"
        val whole = parseBareDouble(tokens[0])
        if (whole != null && tokens.size >= 2 && tokens[1].contains('/') && !tokens[1].any { it.isLetter() }) {
            val frac = parseBareDouble(tokens[1])
            if (frac != null) {
                qty = whole + frac
                nameStartIndex = 2
            }
        }
        if (qty == null) {
            qty = parseBareDouble(tokens[0]) ?: return null
            nameStartIndex = 1
        }

        // Check for range before looking for unit: "1/4 to 1/2 tsp sugar"
        if (nameStartIndex < tokens.size && tokens[nameStartIndex].lowercase() in listOf("to", "-", "or")) {
            originalRange = line
            // Skip "to X [unit]" and find unit token after the range
            val afterTo = tokens.drop(nameStartIndex + 1)
            val rangeQtyResult = if (afterTo.isNotEmpty()) parseBareDouble(afterTo[0]) else null
            val unitTokenIndex = if (rangeQtyResult != null) nameStartIndex + 2 else nameStartIndex + 1
            unitObj = if (unitTokenIndex < tokens.size) {
                val t = tokens[unitTokenIndex].lowercase()
                UNIT_LOOKUP[t] ?: UNIT_LOOKUP[t.trimEnd('s')]
            } else null
            nameStartIndex = (if (unitObj != null) unitTokenIndex + 1 else unitTokenIndex)
        }

        // Look for unit in the next token if not already found
        if (unitObj == null && nameStartIndex < tokens.size) {
            val candidate = tokens[nameStartIndex].lowercase()
            val attached = splitAttachedUnit(tokens[nameStartIndex])
            if (attached != null && parseBareDouble(tokens[nameStartIndex]) == null) {
                // token like "2tbsp" after a space — unlikely but handle
                unitObj = attached.second
                nameStartIndex++
            } else {
                unitObj = UNIT_LOOKUP[candidate]
                if (unitObj != null) nameStartIndex++
            }
        }
    }

    if (unitObj == null) return null
    val name = tokens.drop(nameStartIndex).joinToString(" ").trim()
    if (name.isEmpty()) return null

    return Ingredient(
        id = 0,
        name = name.lowercase().replaceFirstChar(Char::titlecase),
        quantity = qty,
        unit = unitObj,
        note = originalRange ?: "",
    )
}
