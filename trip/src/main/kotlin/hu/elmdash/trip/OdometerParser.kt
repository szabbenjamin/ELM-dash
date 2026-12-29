package hu.elmdash.trip

/** Conservative suggestions only. Ignore dial markings, trip meters and ambiguous photographs. */
object OdometerParser {
    private val digits = Regex("""(?<![\d.,:])(?:\d{1,3}[ \u00a0.]\d{3}|\d{4,6})(?![\d.,:])""")
    private val other = Regex("""(?i)\b(?:trip|mph|miles|rpm|km\s*/\s*h)\b""")
    private val total = Regex("""(?i)\b(?:odo|total|odometer)\b""")

    fun suggest(text: String): Int? {
        val values = mutableSetOf<Int>()
        val labelled = mutableSetOf<Int>()
        for (line in text.take(30_000).lineSequence()) {
            if (other.containsMatchIn(line)) continue
            for (match in digits.findAll(line)) {
                val value = match.value.filter(Char::isDigit).toIntOrNull() ?: continue
                if (total.containsMatchIn(line)) labelled += value
                if (match.value.count(Char::isDigit) >= 5) values += value
            }
        }
        return (if (labelled.isEmpty()) values else labelled).singleOrNull()
    }
}
