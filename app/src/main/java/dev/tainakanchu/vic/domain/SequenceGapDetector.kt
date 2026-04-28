package dev.tainakanchu.vic.domain

data class SequenceGroup(
    val prefix: String,
    val extension: String,
    val digits: Int,
    val present: List<Int>,
    val missing: List<Int>,
) {
    val rangeStart: Int get() = present.first()
    val rangeEnd: Int get() = present.last()

    fun formatNumber(n: Int): String = n.toString().padStart(digits, '0')
}

object SequenceGapDetector {

    private val pattern = Regex("^(.*?)(\\d+)$")

    fun detect(names: Iterable<String>): List<SequenceGroup> {
        val buckets = HashMap<Pair<String, String>, MutableMap<Int, Int>>()
        for (raw in names) {
            val nameNoExt = raw.substringBeforeLast('.', missingDelimiterValue = raw)
            val ext = if ('.' in raw) raw.substringAfterLast('.').lowercase() else ""
            val match = pattern.find(nameNoExt) ?: continue
            val prefix = match.groupValues[1]
            val numberStr = match.groupValues[2]
            if (numberStr.isEmpty() || prefix.isEmpty()) continue
            val number = numberStr.toIntOrNull() ?: continue
            val key = prefix to ext
            val widths = buckets.getOrPut(key) { HashMap() }
            widths.merge(number, numberStr.length) { a, b -> maxOf(a, b) }
        }
        return buckets.entries.mapNotNull { (key, numbers) ->
            if (numbers.size < 2) return@mapNotNull null
            val (prefix, ext) = key
            val sorted = numbers.keys.sorted()
            val digits = numbers.values.max()
            val expected = (sorted.first()..sorted.last()).toSet()
            val missing = (expected - numbers.keys).sorted()
            if (missing.isEmpty()) return@mapNotNull null
            SequenceGroup(
                prefix = prefix,
                extension = ext,
                digits = digits,
                present = sorted,
                missing = missing,
            )
        }.sortedBy { it.prefix }
    }
}
