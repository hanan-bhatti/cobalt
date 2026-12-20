/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.util

import com.hanan_bhatti.cobalt.data.model.SavedItem
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Unified on-device algorithmic search engine inspired by Elasticsearch / Lucene.
 * Features:
 * - Dynamic BM25-style field scoring across title, content, OCR/transcription, metadata, and folders.
 * - Accent/diacritic folding, CamelCase + letter/digit boundary splitting, and lightweight stemming.
 * - Abbreviation/subsequence matching (e.g. "lb 03" -> "lab 03", "msg" -> "message").
 * - Numeric normalization ("03" <-> "3") and symbol query fallback ("C++", "C#").
 * - Typo-tolerant Damerau-Levenshtein & bigram Dice-Sorensen similarity.
 * - Soft multi-term partial matching with strong full-match conjunction boost.
 */
object ElasticFuzzySearchEngine {

    private const val TITLE_WEIGHT = 3.5
    private const val FOLDER_WEIGHT = 2.5
    private const val OCR_WEIGHT = 2.2
    private const val METADATA_WEIGHT = 2.0
    private const val CONTENT_WEIGHT = 1.5
    private const val TYPE_WEIGHT = 1.0

    private val WORD_SPLIT_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
    private val CAMEL_SPLIT_REGEX = Regex("(?<=[\\p{Ll}\\p{Nd}])(?=[\\p{Lu}])|(?<=[\\p{Lu}])(?=[\\p{Lu}][\\p{Ll}])")
    private val LETTER_DIGIT_SPLIT_REGEX = Regex("(?<=\\p{L})(?=\\p{Nd})|(?<=\\p{Nd})(?=\\p{L})")
    private val COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]")

    /**
     * Searches and ranks a list of items against a query string.
     * Returns items with score > 0 sorted in descending order of relevance.
     */
    fun search(items: List<SavedItem>, query: String): List<SavedItem> {
        val parsed = SearchQueryParser.parse(query)
        return searchWithScores(items, parsed).map { it.first }
    }

    /**
     * Searches and ranks [items] against a [ParsedSearchQuery], returning `(item, score)` pairs
     * with IDF term weighting, exact phrase enforcement, and exclusion filtering.
     */
    fun searchWithScores(
        items: List<SavedItem>,
        parsed: ParsedSearchQuery
    ): List<Pair<SavedItem, Double>> {
        if (!parsed.hasAnyCriteria) return items.map { it to 0.0 }

        val textQuery = parsed.textQuery
        val queryTerms = tokenize(textQuery)
        val symbolTerms = extractSymbolTerms(textQuery)
        val hasTextTerms = queryTerms.isNotEmpty() || symbolTerms.isNotEmpty() || parsed.requiredPhrases.isNotEmpty()

        val idfByTerm = if (queryTerms.size > 1 && items.size > 2) {
            computeIdfWeights(items, queryTerms)
        } else {
            emptyMap()
        }

        return items.mapNotNull { item ->
            if (!matchesExcluded(item, parsed.excludedTerms)) return@mapNotNull null
            if (!matchesRequiredPhrases(item, parsed.requiredPhrases)) return@mapNotNull null

            val score = if (!hasTextTerms) {
                1.0
            } else {
                calculateRelevanceScore(item, queryTerms, textQuery, idfByTerm, symbolTerms)
            }
            if (score > 0.0) item to score else null
        }.sortedWith(compareByDescending<Pair<SavedItem, Double>> { it.second }.thenByDescending { it.first.timestamp })
    }

    fun computeIdfWeights(items: List<SavedItem>, queryTerms: List<String>): Map<String, Double> {
        val docCount = items.size.toDouble()
        val dfCounts = IntArray(queryTerms.size)
        for (item in items) {
            val combined = foldAccents(
                "${item.title} ${item.content} ${item.preview} ${item.extractedText.orEmpty()} ${item.linkTitle.orEmpty()} ${item.linkDescription.orEmpty()} ${item.folders.joinToString(" ")}"
            ).lowercase()
            for (i in queryTerms.indices) {
                if (combined.contains(queryTerms[i])) dfCounts[i]++
            }
        }
        return queryTerms.indices.associate { i ->
            val df = dfCounts[i].toDouble()
            val idf = ln(1.0 + (docCount - df + 0.5) / (df + 0.5)).coerceAtLeast(1.0)
            queryTerms[i] to idf
        }
    }

    private fun matchesExcluded(item: SavedItem, excludedTerms: List<String>): Boolean {
        if (excludedTerms.isEmpty()) return true
        val haystack = foldAccents(
            "${item.title} ${item.content} ${item.preview} ${item.extractedText.orEmpty()} ${item.linkTitle.orEmpty()} ${item.linkDescription.orEmpty()} ${item.folders.joinToString(" ")}"
        )
        return excludedTerms.none { haystack.contains(foldAccents(it), ignoreCase = true) }
    }

    private fun matchesRequiredPhrases(item: SavedItem, phrases: List<String>): Boolean {
        if (phrases.isEmpty()) return true
        val haystack = foldAccents(
            "${item.title}\n${item.content}\n${item.preview}\n${item.extractedText.orEmpty()}\n${item.linkTitle.orEmpty()}\n${item.linkDescription.orEmpty()}\n${item.folders.joinToString(" ")}"
        )
        return phrases.all { haystack.contains(foldAccents(it), ignoreCase = true) }
    }

    /**
     * Computes the relevance score of an item for the given query terms.
     */
    fun calculateRelevanceScore(
        item: SavedItem,
        queryTerms: List<String>,
        rawQuery: String,
        idfByTerm: Map<String, Double> = emptyMap(),
        symbolTerms: List<String> = extractSymbolTerms(rawQuery)
    ): Double {
        if (queryTerms.isEmpty() && symbolTerms.isEmpty()) return 0.0

        var totalScore = 0.0
        var matchedTermCount = 0

        val foldedTitle = foldAccents(item.title)
        val rawBody = item.content.ifBlank { item.preview }
        val foldedBody = foldAccents(rawBody)
        val foldedOcr = foldAccents(item.extractedText.orEmpty())
        val foldedMeta = foldAccents("${item.linkTitle.orEmpty()} ${item.linkDescription.orEmpty()}")

        val titleTokens = tokenize(foldedTitle)
        val contentTokens = tokenize(foldedBody)
        val ocrTokens = tokenize(foldedOcr)
        val metaTokens = tokenize(foldedMeta)
        val folderTokens = item.folders.flatMap { tokenize(it) }
        val typeTokens = tokenize(item.type.displayName)

        // Exact phrase match bonus in title, body, or OCR
        val foldedRaw = foldAccents(rawQuery).trim()
        if (foldedRaw.length >= 2) {
            if (foldedTitle.contains(foldedRaw, ignoreCase = true)) {
                totalScore += 25.0
            }
            if (foldedBody.contains(foldedRaw, ignoreCase = true)) {
                totalScore += 15.0
            }
            if (foldedOcr.contains(foldedRaw, ignoreCase = true)) {
                totalScore += 12.0
            }
        }

        // Spaceless / concatenated match (e.g. "lab 03" <-> "lab03", "todo list" <-> "todolist")
        if (queryTerms.size >= 2) {
            val joinedQuery = queryTerms.joinToString("")
            if (joinedQuery.length >= 3) {
                val compactTitle = NON_ALNUM_REGEX.replace(foldedTitle.lowercase(), "")
                if (compactTitle.contains(joinedQuery)) {
                    totalScore += 18.0
                }
            }
        }

        // Symbol-bearing query terms (e.g. "C++", "C#", ".gitignore")
        for (sym in symbolTerms) {
            var symMatched = false
            if (item.title.contains(sym, ignoreCase = true)) {
                totalScore += 30.0
                symMatched = true
            }
            if (rawBody.contains(sym, ignoreCase = true)) {
                totalScore += 18.0
                symMatched = true
            }
            if (item.extractedText?.contains(sym, ignoreCase = true) == true) {
                totalScore += 18.0
                symMatched = true
            }
            if (symMatched) matchedTermCount++
        }

        for (qTerm in queryTerms) {
            var bestTermScore = 0.0

            val titleScore = scoreField(titleTokens, qTerm) * TITLE_WEIGHT
            if (titleScore > bestTermScore) bestTermScore = titleScore

            val folderScore = scoreField(folderTokens, qTerm) * FOLDER_WEIGHT
            if (folderScore > bestTermScore) bestTermScore = folderScore

            val ocrScore = scoreField(ocrTokens, qTerm) * OCR_WEIGHT
            if (ocrScore > bestTermScore) bestTermScore = ocrScore

            val metaScore = scoreField(metaTokens, qTerm) * METADATA_WEIGHT
            if (metaScore > bestTermScore) bestTermScore = metaScore

            val contentScore = scoreField(contentTokens, qTerm) * CONTENT_WEIGHT
            if (contentScore > bestTermScore) bestTermScore = contentScore

            val typeScore = scoreField(typeTokens, qTerm) * TYPE_WEIGHT
            if (typeScore > bestTermScore) bestTermScore = typeScore

            if (bestTermScore > 0.0) {
                val idf = idfByTerm[qTerm] ?: 1.0
                totalScore += bestTermScore * idf
                matchedTermCount++
            }
        }

        val totalCriteriaCount = queryTerms.size + symbolTerms.size
        if (matchedTermCount == 0 && totalScore <= 0.0) return 0.0

        if (totalCriteriaCount > 1) {
            if (matchedTermCount >= totalCriteriaCount) {
                totalScore *= 1.5
            } else {
                // Keep partial matches (e.g. 2 of 3 words) below full matches rather than dropping them
                val coverage = matchedTermCount.toDouble() / totalCriteriaCount.toDouble()
                totalScore *= (0.35 + 0.45 * coverage)
            }
        }

        return totalScore
    }

    /**
     * Scores a full note body against [parsed] using the exact same fuzzy, stemming, subsequence,
     * numeric, and symbol rules as metadata search, and extracts a contextual snippet if matched.
     */
    fun scoreBodyAndExtractSnippet(
        body: String,
        parsed: ParsedSearchQuery,
        idfByTerm: Map<String, Double> = emptyMap()
    ): Pair<Double, String?> {
        if (body.isBlank() || !parsed.hasTextCriteria) return 0.0 to null

        val foldedBody = foldAccents(body)
        for (ex in parsed.excludedTerms) {
            if (foldedBody.contains(foldAccents(ex), ignoreCase = true)) {
                return 0.0 to null
            }
        }
        for (phrase in parsed.requiredPhrases) {
            if (!foldedBody.contains(foldAccents(phrase), ignoreCase = true)) {
                return 0.0 to null
            }
        }

        val textQuery = parsed.textQuery
        val queryTerms = tokenize(textQuery)
        val symbolTerms = extractSymbolTerms(textQuery)
        if (queryTerms.isEmpty() && symbolTerms.isEmpty() && parsed.requiredPhrases.isEmpty()) {
            return 0.0 to null
        }

        var score = 0.0
        var matchedTermCount = 0
        var bestSnippetAnchor: String? = null

        val foldedRaw = foldAccents(textQuery).trim()
        if (foldedRaw.length >= 2) {
            val idx = foldedBody.indexOf(foldedRaw, ignoreCase = true)
            if (idx >= 0) {
                score += 22.0
                bestSnippetAnchor = foldedRaw
            }
        }

        // Symbol fallback (e.g. "C++")
        for (sym in symbolTerms) {
            val idx = body.indexOf(sym, ignoreCase = true)
            if (idx >= 0) {
                score += 20.0
                matchedTermCount++
                if (bestSnippetAnchor == null) bestSnippetAnchor = sym
            }
        }

        // Spaceless check for multi-term queries (e.g. "lab 03" vs "lab03")
        if (queryTerms.size >= 2) {
            val joined = queryTerms.joinToString("")
            if (joined.length >= 3) {
                val compactBody = NON_ALNUM_REGEX.replace(foldedBody.lowercase(), "")
                if (compactBody.contains(joined)) {
                    score += 14.0
                }
            }
        }

        if (queryTerms.isNotEmpty()) {
            val bodyTokenCounts = HashMap<String, Int>(64)
            for (tok in tokenize(foldedBody)) {
                bodyTokenCounts[tok] = (bodyTokenCounts[tok] ?: 0) + 1
            }
            var bestMatchedDocToken: String? = null
            var bestSingleTermWeight = 0.0

            for (qTerm in queryTerms) {
                val qStem = if (qTerm.length >= 3) lightStem(qTerm) else qTerm
                var bestSim = 0.0
                var tf = 0
                var matchedTokenForTerm: String? = null
                for ((tok, count) in bodyTokenCounts) {
                    val sim = computeTokenSimilarity(tok, qTerm, qStem)
                    if (sim > bestSim) {
                        bestSim = sim
                        matchedTokenForTerm = tok
                    }
                    if (sim >= 0.72) tf += count
                }
                if (bestSim > 0.0) {
                    val tfSat = if (tf > 0) (tf * 2.2) / (tf + 1.2) else 1.0
                    val idf = idfByTerm[qTerm] ?: 1.0
                    val termScore = bestSim * 10.0 * tfSat * CONTENT_WEIGHT * idf
                    score += termScore
                    matchedTermCount++
                    if (termScore > bestSingleTermWeight && matchedTokenForTerm != null) {
                        bestSingleTermWeight = termScore
                        bestMatchedDocToken = matchedTokenForTerm
                    }
                }
            }
            if (bestSnippetAnchor == null) {
                bestSnippetAnchor = bestMatchedDocToken
            }
        }

        val totalCriteria = queryTerms.size + symbolTerms.size
        if (matchedTermCount == 0 && score <= 0.0) return 0.0 to null

        if (totalCriteria > 1) {
            if (matchedTermCount >= totalCriteria) {
                score *= 1.5
            } else {
                val coverage = matchedTermCount.toDouble() / totalCriteria.toDouble()
                score *= (0.35 + 0.45 * coverage)
            }
        }

        val anchor = bestSnippetAnchor ?: parsed.requiredPhrases.firstOrNull() ?: queryTerms.firstOrNull()
        val snippet = if (anchor != null) extractWindowAroundTerm(body, anchor) else null
        return score to snippet
    }

    private fun extractWindowAroundTerm(body: String, anchor: String, maxChars: Int = 140): String? {
        val foldedBody = foldAccents(body)
        val foldedAnchor = foldAccents(anchor)
        var hit = foldedBody.indexOf(foldedAnchor, ignoreCase = true)
        if (hit < 0) hit = 0
        val clean = body.replace('\n', ' ')
        if (clean.length <= maxChars) return clean.trim()
        val start = (hit - 36).coerceAtLeast(0)
        val end = (start + maxChars).coerceAtMost(clean.length)
        val adjustedStart = if (end == clean.length) (end - maxChars).coerceAtLeast(0) else start
        val prefix = if (adjustedStart > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(adjustedStart, end).trim() + suffix
    }

    private fun scoreField(docTokens: List<String>, qTerm: String): Double {
        if (docTokens.isEmpty()) return 0.0

        val qStem = if (qTerm.length >= 3) lightStem(qTerm) else qTerm
        var bestMatch = 0.0
        var termFrequency = 0

        for (token in docTokens) {
            val similarity = computeTokenSimilarity(token, qTerm, qStem)
            if (similarity > bestMatch) {
                bestMatch = similarity
            }
            if (similarity >= 0.72) {
                termFrequency++
            }
        }

        if (bestMatch <= 0.0) return 0.0

        val tfSaturation = if (termFrequency > 0) {
            val tf = termFrequency.toDouble()
            (tf * 2.2) / (tf + 1.2)
        } else {
            1.0
        }

        return bestMatch * 10.0 * tfSaturation
    }

    /**
     * Determines the similarity between a document token and query term (0.0 to 1.0).
     */
    internal fun computeTokenSimilarity(token: String, queryTerm: String, precomputedQueryStem: String? = null): Double {
        if (token == queryTerm) return 1.0
        if (queryTerm.isEmpty() || token.isEmpty()) return 0.0

        // Single-character query terms require exact token match so "a" or "3" don't fuzzily match everything
        if (queryTerm.length == 1) {
            // Still allow numeric zero-padding match: "3" <-> "03"
            if (queryTerm[0].isDigit() && token.all { it.isDigit() }) {
                val qNum = queryTerm.toLongOrNull()
                val tNum = token.toLongOrNull()
                if (qNum != null && qNum == tNum) return 0.95
            }
            return 0.0
        }

        // Numeric equivalence ("03" <-> "3", "007" <-> "7")
        if (queryTerm.all { it.isDigit() } && token.all { it.isDigit() }) {
            val qNum = queryTerm.toLongOrNull()
            val tNum = token.toLongOrNull()
            if (qNum != null && qNum == tNum) return 0.95
        }

        // Prefix match (e.g. "mob" matches "mobile", "js" matches "json")
        if (token.startsWith(queryTerm)) {
            val ratio = queryTerm.length.toDouble() / token.length.toDouble()
            return 0.80 + (ratio * 0.15)
        }

        // Lightweight morphological stem match (e.g. "notes" <-> "note", "running" <-> "run")
        if (queryTerm.length >= 3 && token.length >= 3) {
            val qStem = precomputedQueryStem ?: lightStem(queryTerm)
            val tStem = lightStem(token)
            if (qStem.isNotEmpty() && qStem == tStem) {
                return 0.90
            }
        }

        // Substring match (e.g. "auth" matches "oauth2", "nav" matches "navbar")
        if (queryTerm.length >= 3 && token.contains(queryTerm)) {
            return 0.72
        }

        // Abbreviation / consonant-skip subsequence match (e.g. "lb" -> "lab", "msg" -> "message")
        if (queryTerm.length in 2..6 &&
            token.length > queryTerm.length &&
            token.length <= queryTerm.length * 4 &&
            token[0] == queryTerm[0] &&
            isSubsequence(queryTerm, token)
        ) {
            val ratio = queryTerm.length.toDouble() / token.length.toDouble()
            return 0.68 + (ratio * 0.12)
        }

        // Damerau-Levenshtein Edit Distance (Handles typos & 2-char abbreviations like "lb" -> "lab")
        val maxAllowedDistance = when {
            queryTerm.length == 2 -> if (token.length in 2..3 && token[0] == queryTerm[0]) 1 else 0
            queryTerm.length <= 5 -> 1
            else -> 2
        }

        if (maxAllowedDistance > 0 && abs(token.length - queryTerm.length) <= maxAllowedDistance) {
            val dist = damerauLevenshteinDistance(token, queryTerm, maxAllowedDistance)
            if (dist <= maxAllowedDistance) {
                val maxLen = max(token.length, queryTerm.length).toDouble()
                return (1.0 - (dist.toDouble() / maxLen)) * 0.80
            }
        }

        // Bigram Dice coefficient for longer words
        if (token.length >= 4 && queryTerm.length >= 4) {
            val dice = diceCoefficient(token, queryTerm)
            if (dice >= 0.70) {
                return dice * 0.75
            }
        }

        return 0.0
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var ni = 0
        var hi = 0
        while (ni < needle.length && hi < haystack.length) {
            if (needle[ni] == haystack[hi]) ni++
            hi++
        }
        return ni == needle.length
    }

    internal fun lightStem(word: String): String {
        if (word.length < 4) return word
        return when {
            word.endsWith("ies") && word.length > 4 -> word.dropLast(3) + "y"
            word.endsWith("ing") && word.length > 5 -> {
                val base = word.dropLast(3)
                if (base.length >= 2 && base[base.length - 1] == base[base.length - 2]) base.dropLast(1) else base
            }
            word.endsWith("ied") && word.length > 4 -> word.dropLast(3) + "y"
            word.endsWith("ed") && word.length > 4 -> {
                val base = word.dropLast(2)
                if (base.length >= 2 && base[base.length - 1] == base[base.length - 2]) base.dropLast(1) else base
            }
            word.endsWith("es") && word.length > 4 -> word.dropLast(2)
            word.endsWith("ly") && word.length > 4 -> word.dropLast(2)
            word.endsWith("s") && !word.endsWith("ss") && word.length > 3 -> word.dropLast(1)
            else -> word
        }
    }

    internal fun foldAccents(text: String): String {
        if (text.isEmpty()) return text
        var isAscii = true
        for (ch in text) {
            if (ch.code >= 128) {
                isAscii = false
                break
            }
        }
        if (isAscii) return text
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
        return COMBINING_MARKS_REGEX.replace(normalized, "")
    }

    private val bufferMatrix = ThreadLocal.withInitial { Array(64) { IntArray(64) } }

    /**
     * Fast bounded Damerau-Levenshtein distance calculation with adjacent transposition support
     * and zero object allocation using a reusable thread-local matrix.
     */
    fun damerauLevenshteinDistance(s1: String, s2: String, maxLimit: Int = 4): Int {
        val len1 = s1.length
        val len2 = s2.length

        if (abs(len1 - len2) > maxLimit) return maxLimit + 1

        val d = if (len1 < 63 && len2 < 63) {
            bufferMatrix.get()
        } else {
            Array(len1 + 1) { IntArray(len2 + 1) }
        }

        for (i in 0..len1) d[i][0] = i
        for (j in 0..len2) d[0][j] = j

        for (i in 1..len1) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..len2) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                var minVal = min(d[i - 1][j] + 1, min(d[i][j - 1] + 1, d[i - 1][j - 1] + cost))

                if (i > 1 && j > 1 && s1[i - 1] == s2[j - 2] && s1[i - 2] == s2[j - 1]) {
                    minVal = min(minVal, d[i - 2][j - 2] + cost)
                }

                d[i][j] = minVal
                if (minVal < rowMin) rowMin = minVal
            }
            if (rowMin > maxLimit) return maxLimit + 1
        }

        return d[len1][len2]
    }

    private fun diceCoefficient(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.length < 2 || s2.length < 2) return 0.0

        val n1 = s1.length - 1
        val n2 = s2.length - 1

        val bigrams1 = mutableMapOf<Int, Int>()
        for (i in 0 until n1) {
            val code = (s1[i].code shl 16) or s1[i + 1].code
            bigrams1[code] = (bigrams1[code] ?: 0) + 1
        }

        var matches = 0
        for (j in 0 until n2) {
            val code = (s2[j].code shl 16) or s2[j + 1].code
            val count = bigrams1[code] ?: 0
            if (count > 0) {
                matches++
                bigrams1[code] = count - 1
            }
        }

        return (2.0 * matches) / (n1 + n2).toDouble()
    }

    fun tokenize(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val folded = foldAccents(text)
        val result = ArrayList<String>()
        for (raw in folded.split(WORD_SPLIT_REGEX)) {
            if (raw.isEmpty()) continue
            val lower = raw.lowercase()
            result.add(lower)

            // Split CamelCase sub-parts (e.g. "getUserProfile" -> "get", "user", "profile")
            val camelParts = raw.split(CAMEL_SPLIT_REGEX)
            if (camelParts.size > 1) {
                for (part in camelParts) {
                    if (part.isNotEmpty()) result.add(part.lowercase())
                }
            }

            // Split letter/digit boundaries (e.g. "lab03" -> "lab", "03")
            val ldParts = raw.split(LETTER_DIGIT_SPLIT_REGEX)
            if (ldParts.size > 1) {
                for (part in ldParts) {
                    if (part.isNotEmpty()) result.add(part.lowercase())
                }
            }
        }
        return result
    }

    internal fun extractSymbolTerms(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text.trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.length >= 2 && token.any { !it.isLetterOrDigit() }
            }
    }

    /**
     * Checks whether all query terms match inside [text] using the same fuzzy/prefix/stem/subsequence
     * similarity rules as full-item ranking (or raw substring for symbol/multi-char queries).
     */
    fun matchesText(text: String?, query: String): Boolean {
        if (text.isNullOrBlank()) return false
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val foldedText = foldAccents(text)
        val foldedQuery = foldAccents(trimmed)
        if (foldedQuery.length >= 2 && foldedText.contains(foldedQuery, ignoreCase = true)) return true
        val symbolTerms = extractSymbolTerms(trimmed)
        if (symbolTerms.isNotEmpty() && symbolTerms.all { text.contains(it, ignoreCase = true) }) {
            return true
        }
        val queryTerms = tokenize(foldedQuery)
        if (queryTerms.isEmpty()) return false
        val tokens = tokenize(foldedText)
        if (tokens.isEmpty()) return false
        return queryTerms.all { qTerm -> scoreField(tokens, qTerm) > 0.0 }
    }
}
