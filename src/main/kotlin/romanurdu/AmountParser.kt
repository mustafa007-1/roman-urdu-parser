package romanurdu

import java.math.BigDecimal

/**
 * An amount of money found in a sentence.
 *
 * @property value the amount in rupees
 * @property hasCurrency true if the sentence said "rs", "rupay" or similar, so it is surely money
 * @property rest the sentence without the amount
 */
public data class Amount(val value: BigDecimal, val hasCurrency: Boolean, val rest: String)

/**
 * Finds amounts of money as people type them in Pakistan: "Rs 1,50,000", "5k", "dhai hazar",
 * "sadhe teen lakh", "2 hazar 500", "paanch sau rupay".
 *
 * Take dates and times out first with [DateTimeParser] and pass its `rest`, or "25 tareekh"
 * can be read as 25 rupees.
 */
public object AmountParser {

    private const val CURRENCY_BEFORE = """rs\.?|pkr|₨"""
    private const val CURRENCY_AFTER = """rs\.?|pkr|rupees|rupee|rupay|rupaye|rupaiye|rupe|rupiya|₨|/-"""

    private val units: Map<String, Long> = mapOf(
        "sau" to 100L, "sou" to 100L, "k" to 1_000L, "hazar" to 1_000L, "hazaar" to 1_000L,
        "lakh" to 100_000L, "lac" to 100_000L, "crore" to 10_000_000L, "karor" to 10_000_000L
    )
    private const val UNIT = "sau|sou|hazaar|hazar|lakh|lac|crore|karor"

    /** "5 kg aata 1200" costs 1200, not 5. */
    private const val MEASURE =
        "kg|kgs|kilo|gram|grams|g|gm|litre|litres|liter|liters|ltr|l|km|darjan|dozen|pcs|piece|packet|packets|percent|%"

    /** After "paanch sau", these belong to a time or date and not to the amount. */
    private const val NOT_MONEY = "baje|bajay|bajey|bje|bjy|din|ghante|ghanta|ghantay|minutes?|mint|hafte|mahine|tareekh|tarikh|am|pm"

    private const val DIGITS = """\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d{1,12}(?:\.\d{1,2})?"""
    private val word = "${Words.SMALL}|${Words.LARGE}|${Words.HALVES}"
    private const val FRACTION = "${Words.PLUS_HALF}|${Words.PLUS_QUARTER}|${Words.MINUS_QUARTER}|${Words.HALF}"

    /** One step, such as "sadhe teen hazar". */
    private val step = """(?:(?:(?:$FRACTION) )?(?:$DIGITS|$word) ?(?:$UNIT)|(?:$FRACTION) (?:$UNIT))"""
    /** The end of "2 hazar 500". Not single words: in "paanch sau do" the last word means "give". */
    private val tail = """(?: (?:\d{2,3}|${Words.LARGE})(?! ?(?:$NOT_MONEY|$MEASURE|$UNIT)\b))"""

    private val pattern = Regex(
        """(?<![\w.:/-])(?<!\b0\d{3} )(?!0\d{2,3}[ -]?\d{6,8}\b)(?:($CURRENCY_BEFORE) ?)?(?:($step(?: $step)*$tail?)|($DIGITS) ?(k)|($DIGITS)|($word|$UNIT)(?= (?:$CURRENCY_AFTER)))""" +
            """(?: ?($CURRENCY_AFTER))?(?![\w:]|/\d|-\d|,\d|\.\d| ?(?:$MEASURE)(?![\w]))""",
        RegexOption.IGNORE_CASE
    )
    private val stepParts = Regex("""(?:($FRACTION) )?(?:($DIGITS|$word) ?)?($UNIT)""", RegexOption.IGNORE_CASE)

    /** The most likely amount in [sentence], or null. One written with a currency wins over a bare number. */
    @JvmStatic
    public fun parse(sentence: String): Amount? {
        val all = parseAll(sentence)
        return all.firstOrNull { it.hasCurrency } ?: all.firstOrNull()
    }

    /** Every amount in [sentence], in order. */
    @JvmStatic
    public fun parseAll(sentence: String): List<Amount> = pattern.findAll(sentence).mapNotNull { m ->
        val g = m.groupValues.map { it.lowercase() }
        val value = when {
            g[2].isNotEmpty() -> steps(g[2])
            g[3].isNotEmpty() -> digits(g[3]) * BigDecimal(1_000)
            g[5].isNotEmpty() -> digits(g[5])
            else -> units[g[6]]?.let(::BigDecimal) ?: BigDecimal(Words.number(g[6]) ?: return@mapNotNull null)
        }
        if (value.signum() <= 0) return@mapNotNull null
        val rest = sentence.substring(0, m.range.first) + " " + sentence.substring(m.range.last + 1)
        Amount(plain(value), g[1].isNotEmpty() || g[7].isNotEmpty(), Words.tidy(rest))
    }.toList()

    private fun digits(text: String) = BigDecimal(text.replace(",", ""))

    private fun steps(text: String): BigDecimal {
        var sum = BigDecimal.ZERO
        var end = 0
        for (m in stepParts.findAll(text)) {
            val (fraction, number, unit) = m.destructured
            val count = if (number.isEmpty()) null else Words.number(number)?.let { BigDecimal(it.toString()) } ?: digits(number)
            val n = when {
                fraction.isEmpty() -> count ?: BigDecimal.ONE
                Regex(Words.PLUS_HALF).matches(fraction) -> (count ?: BigDecimal.ONE) + BigDecimal("0.5")
                Regex(Words.PLUS_QUARTER).matches(fraction) -> (count ?: BigDecimal.ONE) + BigDecimal("0.25")
                Regex(Words.MINUS_QUARTER).matches(fraction) -> (count ?: BigDecimal.ONE) - BigDecimal("0.25")
                else -> BigDecimal("0.5") // "aadha lakh"
            }
            sum += n * BigDecimal(units.getValue(unit))
            end = m.range.last + 1
        }
        val last = text.substring(end).trim()
        return if (last.isEmpty()) sum else sum + BigDecimal((Words.number(last) ?: 0.0).toString())
    }

    /** 1500 and not 1500.00 or 1.5E+3, so that equal amounts are equal. */
    private fun plain(value: BigDecimal): BigDecimal =
        value.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
}
