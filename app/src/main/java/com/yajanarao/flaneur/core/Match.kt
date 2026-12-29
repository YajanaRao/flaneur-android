package com.yajanarao.flaneur.core

import java.text.Normalizer

data class Mark(
    val start: Int,
    val length: Int,
)

enum class FieldRole {
    TITLE,
    SUBTITLE,
    BADGE,
    EXTRA,
}

data class SearchField(
    val role: FieldRole,
    val text: String,
) {
    internal val prepared = Match.Prepared(text)
}

data class Ranking<T>(
    val item: T,
    val score: Double = 0.0,
    val titleMarks: List<Mark> = emptyList(),
    val subtitleMarks: List<Mark> = emptyList(),
    val badgeMarks: List<Mark> = emptyList(),
)

/**
 * Port of macOS Flaneur's deterministic contiguous/prefix fuzzy matcher.
 * Prefers exact contiguous substrings (`start == 0` > word boundary > mid-word)
 * before falling back to ordered subsequence matching.
 */
object Match {
    const val LIMIT: Int = 100
    private const val TITLE_BONUS: Int = 12
    private const val PREFIX_BONUS: Int = 20
    private const val CONTIGUOUS_BOUNDARY_BONUS: Int = 14
    private const val CONTIGUOUS_BONUS: Int = 8
    private const val CONSECUTIVE_BONUS: Int = 5
    private const val BOUNDARY_BONUS: Int = 8

    fun <T> rank(
        query: String,
        items: List<T>,
        fieldsOf: (T) -> List<SearchField>,
        recent: (T) -> Int? = { null },
        behavior: (T) -> Double = { 0.0 },
        limit: Int = LIMIT,
    ): List<Ranking<T>> {
        val terms = split(query).map { Prepared(it, keepChars = true) }
        if (terms.isEmpty()) {
            return items.take(limit).map { Ranking(item = it) }
        }

        val scored = ArrayList<ScoredEntry<T>>(items.size)
        for ((index, item) in items.withIndex()) {
            val result = scoreItem(terms, item, fieldsOf(item)) ?: continue
            val clampedBehavior = behavior(item).coerceIn(0.0, 2.0)
            val totalScore = result.score.toDouble() + clampedBehavior * 8.0
            scored.add(
                ScoredEntry(
                    score = totalScore,
                    recent = recent(item),
                    behavior = clampedBehavior,
                    index = index,
                    ranking = result.ranking.copy(score = totalScore),
                )
            )
        }

        scored.sortWith { lhs, rhs ->
            when {
                lhs.score != rhs.score -> rhs.score.compareTo(lhs.score)
                lhs.behavior != rhs.behavior -> rhs.behavior.compareTo(lhs.behavior)
                lhs.recent != rhs.recent -> compareRecent(lhs.recent, rhs.recent)
                else -> lhs.index.compareTo(rhs.index)
            }
        }

        return scored.take(limit).map { it.ranking }
    }

    /** Convenience helper for scoring & highlighting a single text field. */
    fun scoreText(query: String, text: String): Pair<Int, List<Mark>>? {
        val terms = split(query).map { Prepared(it, keepChars = true) }
        if (terms.isEmpty()) return 0 to emptyList()
        val preparedField = Prepared(text)
        var total = 0
        val positions = ArrayList<Int>()
        for (term in terms) {
            val hit = scorePrepared(term, preparedField) ?: return null
            total += hit.score
            positions.addAll(hit.positions)
        }
        return total to marks(positions)
    }

    private fun compareRecent(lhs: Int?, rhs: Int?): Int = when {
        lhs != null && rhs != null -> lhs.compareTo(rhs)
        lhs != null -> -1
        rhs != null -> 1
        else -> 0
    }

    private data class ScoredEntry<T>(
        val score: Double,
        val recent: Int?,
        val behavior: Double,
        val index: Int,
        val ranking: Ranking<T>,
    )

    private data class ScoredItem<T>(
        val score: Int,
        val ranking: Ranking<T>,
    )

    private data class FieldHit(
        val score: Int,
        val positions: List<Int>,
    )

    private fun <T> scoreItem(
        terms: List<Prepared>,
        item: T,
        fields: List<SearchField>,
    ): ScoredItem<T>? {
        var total = 0
        val titlePositions = ArrayList<Int>()
        val subtitlePositions = ArrayList<Int>()
        val badgePositions = ArrayList<Int>()

        for (term in terms) {
            var bestScore = Int.MIN_VALUE
            var bestRole: FieldRole? = null
            var bestPositions: List<Int>? = null

            for (field in fields) {
                val role = field.role
                val found = scorePrepared(term, field.prepared) ?: continue
                val weight = found.score + if (role == FieldRole.TITLE) TITLE_BONUS else 0
                if (bestRole == null || weight > bestScore) {
                    bestScore = weight
                    bestRole = role
                    bestPositions = found.positions
                }
            }

            if (bestRole == null || bestPositions == null) return null
            total += bestScore
            when (bestRole) {
                FieldRole.TITLE -> titlePositions.addAll(bestPositions)
                FieldRole.SUBTITLE -> subtitlePositions.addAll(bestPositions)
                FieldRole.BADGE -> badgePositions.addAll(bestPositions)
                FieldRole.EXTRA -> Unit
            }
        }

        return ScoredItem(
            score = total,
            ranking = Ranking(
                item = item,
                score = total.toDouble(),
                titleMarks = marks(titlePositions),
                subtitleMarks = marks(subtitlePositions),
                badgeMarks = marks(badgePositions),
            ),
        )
    }

    private fun scorePrepared(needle: Prepared, field: Prepared): FieldHit? {
        val needleAscii = needle.ascii
        val fieldAscii = field.ascii
        if (needleAscii != null && fieldAscii != null) {
            return scoreBytes(needleAscii, fieldAscii, field.boundary)
        }
        val needleChars = needle.folded
        val fieldChars = if (field.folded.isEmpty() && fieldAscii != null) {
            CharArray(fieldAscii.size) { fieldAscii[it].toInt().toChar() }
        } else {
            field.folded
        }
        return scoreChars(needleChars, fieldChars, field.boundary)
    }

    private fun scoreBytes(needle: ByteArray, field: ByteArray, boundary: BooleanArray): FieldHit? {
        val needleCount = needle.size
        val fieldCount = field.size
        if (needleCount == 0 || fieldCount < needleCount) return null

        val contiguousStart = bestContiguousStartBytes(needle, field, boundary)
        if (contiguousStart != null) {
            var total = 0
            for (offset in 0 until needleCount) {
                val index = contiguousStart + offset
                total += 1
                if (offset > 0) total += CONSECUTIVE_BONUS
                if (boundary[index]) total += BOUNDARY_BONUS
            }
            total += when {
                contiguousStart == 0 -> PREFIX_BONUS
                boundary[contiguousStart] -> CONTIGUOUS_BOUNDARY_BONUS
                else -> CONTIGUOUS_BONUS
            }
            val span = needleCount - 1
            val positions = List(needleCount) { contiguousStart + it }
            return FieldHit(total - span / 4, positions)
        }

        var queryIndex = 0
        var target = needle[0]
        var total = 0
        var previous = -2
        var first = -1
        val positions = ArrayList<Int>(needleCount)

        for (index in 0 until fieldCount) {
            if (field[index] != target) continue
            var weight = 1
            if (index == previous + 1) weight += CONSECUTIVE_BONUS
            if (boundary[index]) weight += BOUNDARY_BONUS
            total += weight
            if (first < 0) first = index
            previous = index
            positions.add(index)
            queryIndex += 1
            if (queryIndex == needleCount) {
                return FieldHit(total - (index - first) / 4, positions)
            }
            target = needle[queryIndex]
        }
        return null
    }

    private fun bestContiguousStartBytes(
        needle: ByteArray,
        field: ByteArray,
        boundary: BooleanArray,
    ): Int? {
        val needleCount = needle.size
        val maxStart = field.size - needleCount
        if (needleCount == 0 || maxStart < 0) return null
        val first = needle[0]
        var fallback: Int? = null
        for (start in 0..maxStart) {
            if (field[start] != first) continue
            var matched = true
            for (offset in 1 until needleCount) {
                if (field[start + offset] != needle[offset]) {
                    matched = false
                    break
                }
            }
            if (!matched) continue
            if (start == 0) return 0
            if (boundary[start]) return start
            if (fallback == null) fallback = start
        }
        return fallback
    }

    private fun scoreChars(needle: CharArray, field: CharArray, boundary: BooleanArray): FieldHit? {
        val needleCount = needle.size
        val fieldCount = field.size
        if (needleCount == 0 || fieldCount < needleCount) return null

        val contiguousStart = bestContiguousStartChars(needle, field, boundary)
        if (contiguousStart != null) {
            var total = 0
            for (offset in 0 until needleCount) {
                val index = contiguousStart + offset
                total += 1
                if (offset > 0) total += CONSECUTIVE_BONUS
                if (boundary[index]) total += BOUNDARY_BONUS
            }
            total += when {
                contiguousStart == 0 -> PREFIX_BONUS
                boundary[contiguousStart] -> CONTIGUOUS_BOUNDARY_BONUS
                else -> CONTIGUOUS_BONUS
            }
            val span = needleCount - 1
            val positions = List(needleCount) { contiguousStart + it }
            return FieldHit(total - span / 4, positions)
        }

        var queryIndex = 0
        var target = needle[0]
        var total = 0
        var previous = -2
        var first = -1
        val positions = ArrayList<Int>(needleCount)

        for (index in 0 until fieldCount) {
            if (field[index] != target) continue
            var weight = 1
            if (index == previous + 1) weight += CONSECUTIVE_BONUS
            if (boundary[index]) weight += BOUNDARY_BONUS
            total += weight
            if (first < 0) first = index
            previous = index
            positions.add(index)
            queryIndex += 1
            if (queryIndex == needleCount) {
                return FieldHit(total - (index - first) / 4, positions)
            }
            target = needle[queryIndex]
        }
        return null
    }

    private fun bestContiguousStartChars(
        needle: CharArray,
        field: CharArray,
        boundary: BooleanArray,
    ): Int? {
        val needleCount = needle.size
        val maxStart = field.size - needleCount
        if (needleCount == 0 || maxStart < 0) return null
        val first = needle[0]
        var fallback: Int? = null
        for (start in 0..maxStart) {
            if (field[start] != first) continue
            var matched = true
            for (offset in 1 until needleCount) {
                if (field[start + offset] != needle[offset]) {
                    matched = false
                    break
                }
            }
            if (!matched) continue
            if (start == 0) return 0
            if (boundary[start]) return start
            if (fallback == null) fallback = start
        }
        return fallback
    }

    internal class Prepared(text: String, keepChars: Boolean = false) {
        val ascii: ByteArray?
        val folded: CharArray
        val boundary: BooleanArray

        init {
            val pureBytes = pureAscii(text)
            if (pureBytes != null) {
                val count = pureBytes.size
                val lower = ByteArray(count)
                val bounds = BooleanArray(count)
                if (count > 0) {
                    bounds[0] = true
                    lower[0] = foldAscii(pureBytes[0])
                    var previous = pureBytes[0]
                    for (index in 1 until count) {
                        val current = pureBytes[index]
                        lower[index] = foldAscii(current)
                        if (isAsciiSeparator(previous) || isAsciiCamelBoundary(previous, current)) {
                            bounds[index] = true
                        }
                        previous = current
                    }
                }
                ascii = lower
                folded = if (keepChars) CharArray(count) { lower[it].toInt().toChar() } else CharArray(0)
                boundary = bounds
            } else {
                ascii = null
                val count = text.length
                val chars = CharArray(count) { foldChar(text[it]) }
                val bounds = BooleanArray(count)
                if (count > 0) {
                    bounds[0] = true
                    for (index in 1 until count) {
                        val previous = text[index - 1]
                        val current = text[index]
                        if (isSeparator(previous) || isCamelBoundary(previous, current)) {
                            bounds[index] = true
                        }
                    }
                }
                folded = chars
                boundary = bounds
            }
        }
    }

    internal fun split(query: String): List<String> {
        val terms = ArrayList<String>()
        val current = StringBuilder()
        var quote: Char? = null
        for (ch in query) {
            val active = quote
            if (active != null) {
                if (ch == active) {
                    quote = null
                } else {
                    current.append(ch)
                }
                continue
            }
            if (ch == '\'' || ch == '"') {
                quote = ch
                continue
            }
            if (ch.isWhitespace()) {
                if (current.isNotEmpty()) {
                    terms.add(current.toString())
                    current.setLength(0)
                }
                continue
            }
            current.append(ch)
        }
        if (current.isNotEmpty()) {
            terms.add(current.toString())
        }
        return terms
    }

    private fun marks(positions: List<Int>): List<Mark> {
        if (positions.isEmpty()) return emptyList()
        val sorted = positions.distinct().sorted()
        val result = ArrayList<Mark>()
        for (index in sorted) {
            val last = result.lastOrNull()
            if (last != null && last.start + last.length == index) {
                result[result.lastIndex] = last.copy(length = last.length + 1)
            } else {
                result.add(Mark(start = index, length = 1))
            }
        }
        return result
    }

    private fun pureAscii(text: String): ByteArray? {
        val len = text.length
        val bytes = ByteArray(len)
        for (i in 0 until len) {
            val code = text[i].code
            if (code >= 0x80 || code == 13) return null
            bytes[i] = code.toByte()
        }
        return bytes
    }

    private fun foldAscii(byte: Byte): Byte {
        val c = byte.toInt()
        return if (c in 65..90) (c + 32).toByte() else byte
    }

    private fun isAsciiSeparator(byte: Byte): Boolean = when (byte.toInt()) {
        32, 45, 95, 46, 47, 124, 58, 35, 64 -> true // ' ' '-' '_' '.' '/' '|' ':' '#' '@'
        else -> false
    }

    private fun isAsciiCamelBoundary(previous: Byte, current: Byte): Boolean =
        previous.toInt() in 97..122 && current.toInt() in 65..90

    private fun foldChar(ch: Char): Char {
        val code = ch.code
        if (code < 0x80) {
            return if (code in 65..90) (code + 32).toChar() else ch
        }
        if (!ch.isLetter()) return ch
        val normalized = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
        for (c in normalized) {
            if (Character.getType(c) != Character.NON_SPACING_MARK.toInt()) {
                return c.lowercaseChar()
            }
        }
        return ch.lowercaseChar()
    }

    private fun isSeparator(ch: Char): Boolean =
        ch == ' ' || ch == '-' || ch == '_' || ch == '.' ||
            ch == '/' || ch == '·' || ch == '|' || ch == ':' ||
            ch == '#' || ch == '@'

    private fun isCamelBoundary(previous: Char, current: Char): Boolean =
        previous.isLowerCase() && current.isLetter() && current.isUpperCase()
}
