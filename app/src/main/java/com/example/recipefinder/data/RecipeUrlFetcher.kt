package com.example.recipefinder.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

/**
 * Fetches and parses recipe data from URLs using schema.org Recipe markup
 */
class RecipeUrlFetcher {

    suspend fun fetchRecipe(url: String): Result<ParsedRecipe> = withContext(Dispatchers.IO) {
        try {
            val html = URL(url).readText()
            val recipe = parseRecipeFromHtml(html, url)

            if (recipe != null) {
                Result.success(recipe)
            } else {
                Result.failure(Exception("No recipe data found on this page"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun unescapeHtml(text: String): String {
        // Decode numeric entities first (&#NNN; and &#xHHH;), then named ones
        val numericDecoded = text
            .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
                m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
            }
            .replace(Regex("&#([0-9]+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
        return numericDecoded
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&rsquo;", "'")
            .replace("&lsquo;", "'")
            .replace("&rdquo;", "\"")
            .replace("&ldquo;", "\"")
    }

    private fun parseRecipeFromHtml(html: String, sourceUrl: String): ParsedRecipe? {
        // Look for JSON-LD schema.org Recipe markup
        val jsonLdPattern = """<script[^>]+type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""".toRegex(RegexOption.DOT_MATCHES_ALL)

        for (match in jsonLdPattern.findAll(html)) {
            val jsonText = match.groupValues[1].trim()
            try {
                val json = JSONObject(jsonText)
                val recipe = parseJsonLdRecipe(json, sourceUrl)
                if (recipe != null) return recipe

                // Check if it's a graph with multiple items
                if (json.has("@graph")) {
                    val graph = json.getJSONArray("@graph")
                    for (i in 0 until graph.length()) {
                        val item = graph.getJSONObject(i)
                        val recipeFromGraph = parseJsonLdRecipe(item, sourceUrl)
                        if (recipeFromGraph != null) return recipeFromGraph
                    }
                }
            } catch (e: Exception) {
                // Try parsing as array
                try {
                    val jsonArray = JSONArray(jsonText)
                    for (i in 0 until jsonArray.length()) {
                        val item = jsonArray.getJSONObject(i)
                        val recipe = parseJsonLdRecipe(item, sourceUrl)
                        if (recipe != null) return recipe
                    }
                } catch (e2: Exception) {
                    continue
                }
            }
        }

        return null
    }

    private fun extractImageUrls(json: JSONObject): List<String> {
        val urls = mutableListOf<String>()
        val imageField = json.opt("image") ?: return urls
        when (imageField) {
            is String -> if (imageField.startsWith("http")) urls.add(imageField)
            is JSONArray -> {
                for (i in 0 until imageField.length()) {
                    when (val item = imageField.opt(i)) {
                        is String -> if (item.startsWith("http")) urls.add(item)
                        is JSONObject -> {
                            val url = item.optString("url", "")
                            if (url.startsWith("http")) urls.add(url)
                        }
                    }
                }
            }
            is JSONObject -> {
                val url = imageField.optString("url", "")
                if (url.startsWith("http")) urls.add(url)
            }
        }
        return urls
    }

    private fun parseJsonLdRecipe(json: JSONObject, sourceUrl: String): ParsedRecipe? {
        val type = json.optString("@type", "")
        if (type != "Recipe") return null

        val title = unescapeHtml(json.optString("name", "")).ifEmpty { return null }
        val description = unescapeHtml(json.optString("description", ""))
        val imageUrls = extractImageUrls(json)

        // Parse prep time (ISO 8601 duration format like PT30M)
        val prepTimeStr = json.optString("prepTime", "") + json.optString("totalTime", "")
        val prepTime = parseDuration(prepTimeStr)

        // Parse ingredients
        val ingredientsJson = json.optJSONArray("recipeIngredient") ?: JSONArray()
        val ingredients = mutableListOf<Ingredient>()
        for (i in 0 until ingredientsJson.length()) {
            val ingredientText = unescapeHtml(ingredientsJson.optString(i, ""))
            if (ingredientText.isNotBlank()) {
                val parsed = parseIngredientFromText(ingredientText)
                ingredients.add(parsed)
            }
        }

        // Parse steps
        val stepsJson = json.optJSONArray("recipeInstructions") ?: JSONArray()
        val steps = mutableListOf<Step>()
        for (i in 0 until stepsJson.length()) {
            val stepItem = stepsJson.opt(i)
            val stepText = when (stepItem) {
                is JSONObject -> unescapeHtml(stepItem.optString("text", ""))
                is String -> unescapeHtml(stepItem)
                else -> ""
            }
            if (stepText.isNotBlank()) {
                steps.add(Step(
                    index = i + 1,
                    title = "Step ${i + 1}",
                    description = stepText
                ))
            }
        }

        if (ingredients.isEmpty() && steps.isEmpty()) return null

        return ParsedRecipe(
            title = title,
            description = description,
            preparationTime = prepTime,
            ingredients = ingredients,
            steps = steps,
            sourceUrl = sourceUrl,
            scrapedImageUrls = imageUrls,
        )
    }

    private fun parseDuration(duration: String): Int {
        // Parse ISO 8601 duration (e.g., PT30M, PT1H30M)
        if (duration.isEmpty()) return 0

        var totalMinutes = 0
        val hourMatch = """(\d+)H""".toRegex().find(duration)
        val minuteMatch = """(\d+)M""".toRegex().find(duration)

        hourMatch?.groupValues?.get(1)?.toIntOrNull()?.let { totalMinutes += it * 60 }
        minuteMatch?.groupValues?.get(1)?.toIntOrNull()?.let { totalMinutes += it }

        return totalMinutes
    }

    private fun parseIngredientFromText(text: String): Ingredient {
        val tokens = text.trim().split(Regex("\\s+"))
        if (tokens.isEmpty()) return Ingredient(id = 0, name = text, quantity = 1.0, unit = Unit.PIECE)

        var qty: Double? = null
        var unitObj: Unit? = null
        var nameStartIndex = 1
        var rangeNote: String? = null

        // Check for attached unit on first token ("1/4tsp")
        val attached = splitAttachedUnit(tokens[0])
        if (attached != null) {
            qty = attached.first
            unitObj = attached.second
            // Detect range: "1/4tsp to 1/2tsp"
            if (tokens.size >= 3 && tokens[1].lowercase() in listOf("to", "-", "or")) {
                rangeNote = text
                nameStartIndex = if (splitAttachedUnit(tokens[2]) != null) 3 else 2
            } else {
                nameStartIndex = 1
            }
        } else {
            // Try to parse quantity; handle mixed numbers ("1 1/3")
            val whole = parseBareDouble(tokens[0])
            if (whole != null) {
                if (tokens.size >= 2 && tokens[1].contains('/') && !tokens[1].any { it.isLetter() }) {
                    val frac = parseBareDouble(tokens[1])
                    if (frac != null) {
                        qty = whole + frac
                        nameStartIndex = 2
                    }
                }
                if (qty == null) {
                    qty = whole
                    nameStartIndex = 1
                }

                // Check for range before unit ("1 to 2 cups")
                if (nameStartIndex < tokens.size && tokens[nameStartIndex].lowercase() in listOf("to", "-", "or")) {
                    rangeNote = text
                    // Skip past "to <value>" and look for the unit
                    val afterTo = tokens.drop(nameStartIndex + 1)
                    var skip = 0
                    if (afterTo.isNotEmpty() && parseBareDouble(afterTo[0]) != null) skip = 1
                    val unitToken = afterTo.getOrNull(skip)?.lowercase()
                    unitObj = unitToken?.let { UNIT_LOOKUP[it] }
                    nameStartIndex += 1 + skip + (if (unitObj != null) 1 else 0)
                }

                // Look for unit in next token
                if (unitObj == null && nameStartIndex < tokens.size) {
                    val candidate = tokens[nameStartIndex].lowercase()
                    unitObj = UNIT_LOOKUP[candidate]
                    if (unitObj != null) nameStartIndex++
                }
            }
        }

        val name = tokens.drop(nameStartIndex).joinToString(" ").ifBlank { text }
        return Ingredient(
            id = 0,
            name = name,
            quantity = qty ?: 1.0,
            unit = unitObj ?: Unit.PIECE,
            note = rangeNote ?: "",
        )
    }
}