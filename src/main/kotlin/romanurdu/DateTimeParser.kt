package romanurdu

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

/** How often something happens. */
public enum class Repeat { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }

/**
 * What a sentence says about time.
 *
 * @property date the day, or null if the sentence names none
 * @property time the time of day, or null if the sentence names none
 * @property duration how long it lasts ("2 ghante ke liye", "3 se 5 baje"), zero if not said
 * @property repeat how often it happens; [date] is then the first time
 * @property rest the sentence without the words that were understood
 */
public data class DateTimeResult(
    val date: LocalDate?,
    val time: LocalTime?,
    val duration: Duration,
    val repeat: Repeat,
    val rest: String
) {
    /** True if nothing about time was found. */
    val isEmpty: Boolean
        get() = date == null && time == null && repeat == Repeat.NONE && duration.isZero
}

/**
 * Finds dates, times, lengths and repeats in Roman Urdu and English: "kal shaam 5 baje",
 * "dhai ghante baad", "har mahine ki 5 ko", "tomorrow at 5pm", "every monday".
 *
 * It works offline, keeps no state and is safe to use from several threads.
 */
public object DateTimeParser {

    private val weekdays: Map<String, DayOfWeek> = mapOf(
        "monday" to DayOfWeek.MONDAY, "peer" to DayOfWeek.MONDAY, "pir" to DayOfWeek.MONDAY, "somwar" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "mangal" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "budh" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "jumerat" to DayOfWeek.THURSDAY, "jumeraat" to DayOfWeek.THURSDAY,
        "jummerat" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "juma" to DayOfWeek.FRIDAY, "jumma" to DayOfWeek.FRIDAY,
        "jume" to DayOfWeek.FRIDAY, "jumme" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sanichar" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "itwar" to DayOfWeek.SUNDAY, "itwaar" to DayOfWeek.SUNDAY
    )
    private val weekdayWords = Words.alternatives(weekdays.keys)

    private val months = Month.values().associateBy { it.name.lowercase().take(3) }
    private const val MONTH_WORDS =
        "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"

    private const val MORNING = "subah|subha|morning"
    private const val NOON = "dopahar|dopeher|dopehar|afternoon"
    private const val EVENING = "shaam|sham|evening"
    private const val NIGHT = "raat|night"
    private const val PART = "$MORNING|$NOON|$EVENING|$NIGHT"
    private const val BAJE = "baje|bajay|bajey|bje|bjy"

    private const val NEXT = "next|agle|aglay|agli"
    private const val LAST = "last|pichle|pichlay|pichhle|pichli|guzishta"
    private const val MINUTE_UR = "minutes?|mint|mins?"
    private const val HOUR_UR = "ghante|ghanta|ghantay|ghanton"
    private const val WEEK_UR = "hafte|hafta|haftay"
    private const val MONTH_UR = "mahine|mahina|mahinay|maheene"

    // Not "[:.]": Android's regex engine reads "[:" as the start of a character class and crashes.
    private const val CLOCK = """(\d{1,2})(?:[.:]([0-5]\d))?"""

    private val small = Words.SMALL
    private val halves = Words.HALVES

    /** The sentence, minus the parts already understood. */
    private class Text(var value: String) {
        /** If [pattern] is found, removes it and returns its groups in lower case. */
        fun take(pattern: String): List<String>? {
            val m = Regex("""(?<![\w/:.-])(?:$pattern)(?![\w/:]|[.-]\d)""", RegexOption.IGNORE_CASE).find(value) ?: return null
            value = value.substring(0, m.range.first) + " " + value.substring(m.range.last + 1)
            return m.groupValues.map { it.lowercase() }
        }
    }

    /**
     * Reads [sentence] as said at [now].
     *
     * "Kal" is both yesterday and tomorrow, and "parson" is two days either way. Set [past] to true
     * for something that already happened, such as money spent, and leave it false for plans.
     */
    @JvmStatic
    @JvmOverloads
    public fun parse(sentence: String, now: LocalDateTime = LocalDateTime.now(), past: Boolean = false): DateTimeResult {
        val text = Text(sentence)
        val today = now.toLocalDate()

        offset(text)?.let { minutes ->
            val at = now.plusMinutes(minutes)
            return result(at.toLocalDate(), at.hour * 60 + at.minute, 0, Repeat.NONE, text)
        }

        var minute: Int? = null
        var duration = takeLength(text)
        var (date, repeat) = takeRepeat(text, today)

        val tonight = text.take("tonight|aaj raat(?: ko)?") != null
        if (tonight) date = today
        if (date == null) date = takeDate(text, today, past)

        val range = takeRange(text, tonight)
        if (range != null) {
            minute = range.first
            duration = range.second
        } else {
            val t = takeTime(text, tonight)
            if (t != null) {
                minute = t.minute
                // "at 8" said at 10 in the morning means tonight
                val over = t.minute <= now.hour * 60 + now.minute
                if (t.guessed && !past && t.minute < 12 * 60 && over && repeat == Repeat.NONE && (date == null || date == today)) {
                    minute = t.minute + 12 * 60
                }
                if (t.nextDay) date = (date ?: today).plusDays(1)
            } else if (tonight) {
                minute = 20 * 60
            }
        }

        if (minute != null && date == null && !past) {
            date = if (minute > now.hour * 60 + now.minute) today else today.plusDays(1)
        }
        if (date == null && repeat != Repeat.NONE) date = today
        return result(date, minute, duration, repeat, text)
    }

    private fun result(date: LocalDate?, minute: Int?, duration: Int, repeat: Repeat, text: Text) = DateTimeResult(
        date, minute?.let { LocalTime.of(it / 60, it % 60) }, Duration.ofMinutes(duration.toLong()), repeat, Words.tidy(text.value)
    )

    // ---------- "in 20 minutes", "2 ghante baad", "10 minute pehle" ----------

    private fun offset(text: Text): Long? {
        val count = """\d{1,3}|$small|$halves|${Words.HALF}"""
        (text.take("""(?:in|after) (\d{1,3}|an?|half an) (minutes?|mins?|hours?|hrs?)""")
            ?: text.take("""($count) ($MINUTE_UR|$HOUR_UR) (?:baad|bad|mein|main|me)"""))
            ?.let { return minutes(it[1], it[2]) }
        // "meeting se 10 minute pehle" is before the meeting, not before now
        (text.take("""(\d{1,3}|an?|half an) (minutes?|mins?|hours?|hrs?) ago""")
            ?: text.take("""(?<!\bse )($count) ($MINUTE_UR|$HOUR_UR) (?:pehle|pehlay|pahle)"""))
            ?.let { return -minutes(it[1], it[2]) }
        return null
    }

    private fun minutes(count: String, unit: String): Long {
        val each = if (unit.startsWith("m")) 1.0 else 60.0
        val n = when {
            count == "a" || count == "an" -> 1.0
            count == "half an" || Regex(Words.HALF).matches(count) -> 0.5
            else -> Words.number(count) ?: 0.0
        }
        return (n * each).toLong()
    }

    private fun takeLength(text: Text): Int {
        val length = text.take("""for (\d{1,3}(?:\.5)?|an?|half an) (hours?|hrs?|minutes?|mins?)""")
            ?: text.take("""(\d{1,3}(?:\.5)?|$small|$halves|${Words.HALF}) ($HOUR_UR|$MINUTE_UR) (?:ke|k) (?:liye|lye|liay)""")
            ?: return 0
        return minutes(length[1], length[2]).toInt()
    }

    // ---------- Repeats ----------

    private fun takeRepeat(text: Text, today: LocalDate): Pair<LocalDate?, Repeat> {
        text.take("""(?:every|har) ($weekdayWords)(?: ko)?""")?.let {
            return today.with(TemporalAdjusters.nextOrSame(weekdays.getValue(it[1]))) to Repeat.WEEKLY
        }
        val monthly = text.take("""(?:on )?(?:the )?(\d{1,2})(?:st|nd|rd|th)? (?:of )?(?:every|each) month""")
            ?: text.take("""har (?:$MONTH_UR|month) (?:ki |ko )?(\d{1,2})(?: (?:tareekh|tarikh|tareek))?(?: ko)?(?! (?:$BAJE))""")
        monthly?.get(1)?.toInt()?.takeIf { it in 1..31 }?.let { return nextDayOfMonth(today, it) to Repeat.MONTHLY }

        val repeat = when {
            text.take("every ?day|daily|har roz|rozana|roz|har din") != null -> Repeat.DAILY
            text.take("every week|weekly|har (?:$WEEK_UR)") != null -> Repeat.WEEKLY
            text.take("every month|monthly|har (?:$MONTH_UR)") != null -> Repeat.MONTHLY
            text.take("every year|yearly|har saal") != null -> Repeat.YEARLY
            // "har subah 7 baje": the part of the day stays, because it says which 7
            text.take("(?:har|every)(?= (?:$PART)(?:\\W|$))") != null -> Repeat.DAILY
            else -> Repeat.NONE
        }
        return null to repeat
    }

    // ---------- Dates ----------

    private fun takeDate(text: Text, today: LocalDate, past: Boolean): LocalDate? {
        val direction = if (past) -1L else 1L
        if (text.take("day after tomorrow") != null) return today.plusDays(2)
        if (text.take("day before yesterday") != null) return today.minusDays(2)
        if (text.take("parson|parso|parsoon|parsun") != null) return today.plusDays(2 * direction)
        if (text.take("tomorrow|tmrw|tmr") != null) return today.plusDays(1)
        if (text.take("yesterday") != null) return today.minusDays(1)
        if (text.take("kal") != null) return today.plusDays(direction)
        if (text.take("today|aaj|aj") != null) return today

        (text.take("""(?:in|after) (\d{1,3}|a) (days?|weeks?|months?)""")
            ?: text.take("""(\d{1,3}|$small) (din|$WEEK_UR|$MONTH_UR) (?:baad|bad)"""))
            ?.let { return shift(today, count(it[1]), it[2]) }
        (text.take("""(\d{1,3}|a) (days?|weeks?|months?) ago""")
            ?: text.take("""(?<!\bse )(\d{1,3}|$small) (din|$WEEK_UR|$MONTH_UR) (?:pehle|pehlay|pahle)"""))
            ?.let { return shift(today, -count(it[1]), it[2]) }
        text.take("""(is|this|$NEXT|$LAST) (?:month|$MONTH_UR) (?:ki |ko )?(\d{1,2})(?: (?:tareekh|tarikh|tareek))?(?: ko)?(?! (?:$BAJE))""")?.let {
            val n = if (Regex(NEXT).matches(it[1])) 1L else if (Regex(LAST).matches(it[1])) -1L else 0L
            val month = today.plusMonths(n)
            return date(month.year, month.monthValue, it[2].toInt())
        }
        text.take("""(?:$NEXT) (week|month|$WEEK_UR|$MONTH_UR)""")?.let { return shift(today, 1, it[1]) }
        text.take("""(?:$LAST) (week|month|$WEEK_UR|$MONTH_UR)""")?.let { return shift(today, -1, it[1]) }

        text.take("""(\d{4})-(\d{1,2})-(\d{1,2})""")?.let { return date(it[1].toInt(), it[2].toInt(), it[3].toInt()) }
        text.take("""(\d{1,2})[/-](\d{1,2})(?:[/-](\d{4}))?""")?.let {
            return nearest(it[3].toIntOrNull(), it[2].toInt(), it[1].toInt(), today, past)
        }
        val named = text.take("""(?:on )?(?:the )?(\d{1,2})(?:st|nd|rd|th)?(?: of)? ($MONTH_WORDS)(?:,? (\d{4}))?(?: ko)?""")
            ?: text.take("""(?:on )?($MONTH_WORDS) (\d{1,2})(?:st|nd|rd|th)?(?:,? (\d{4}))?""")?.let { listOf(it[0], it[2], it[1], it[3]) }
        if (named != null) {
            return nearest(named[3].toIntOrNull(), months.getValue(named[2].take(3)).value, named[1].toInt(), today, past)
        }
        (text.take("""(?:on )?the (\d{1,2})(?:st|nd|rd|th)""")
            ?: text.take("""(\d{1,2}|$small|${Words.LARGE}) (?:tareekh|tarikh|tareek)(?: ko)?"""))?.let {
            val day = Words.number(it[1])?.toInt() ?: return null
            if (day !in 1..31) return null
            return if (past) lastDayOfMonth(today, day) else nextDayOfMonth(today, day)
        }

        val weekday = text.take("""(?:(on|this|is|coming|$NEXT|$LAST) )?($weekdayWords)(?: ko| ke din)?""")
        val (word, day) = if (weekday != null) weekday[1] to weekdays.getValue(weekday[2]) else {
            val short = text.take("""(on|this|next|last) (mon|tue|tues|wed|thu|thurs|fri|sat|sun)""") ?: return null
            short[1] to DayOfWeek.values().first { it.name.lowercase().startsWith(short[2].take(3)) }
        }
        return today.with(
            when {
                Regex(LAST).matches(word) -> TemporalAdjusters.previous(day)
                Regex(NEXT).matches(word) || !past -> TemporalAdjusters.next(day)
                else -> TemporalAdjusters.previousOrSame(day)
            }
        )
    }

    private fun count(text: String): Long = Words.number(text)?.toLong() ?: 1L

    private fun shift(today: LocalDate, n: Long, unit: String): LocalDate = when (unit.first()) {
        'd' -> today.plusDays(n)
        'w', 'h' -> today.plusWeeks(n)
        else -> today.plusMonths(n)
    }

    private fun date(year: Int, month: Int, day: Int): LocalDate? =
        try { LocalDate.of(year, month, day) } catch (e: DateTimeException) { null }

    /** Without a year: the next such day, or the last one for `past`. */
    private fun nearest(year: Int?, month: Int, day: Int, today: LocalDate, past: Boolean): LocalDate? {
        if (year != null) return date(year, month, day)
        val years = if (past) (today.year downTo today.year - 8) else (today.year..today.year + 8)
        return years.asSequence().mapNotNull { date(it, month, day) }
            .firstOrNull { if (past) !it.isAfter(today) else !it.isBefore(today) }
    }

    private fun nextDayOfMonth(today: LocalDate, day: Int): LocalDate =
        generateSequence(today.withDayOfMonth(1)) { it.plusMonths(1) }
            .first { day <= it.lengthOfMonth() && !it.withDayOfMonth(day).isBefore(today) }
            .withDayOfMonth(day)

    private fun lastDayOfMonth(today: LocalDate, day: Int): LocalDate =
        generateSequence(today.withDayOfMonth(1)) { it.minusMonths(1) }
            .first { day <= it.lengthOfMonth() && !it.withDayOfMonth(day).isAfter(today) }
            .withDayOfMonth(day)

    // ---------- Times ----------

    /** Start and length in minutes: "3 se 5 baje", "shaam paanch se saat baje tak", "11 to 1pm". */
    private fun takeRange(text: Text, tonight: Boolean): Pair<Int, Int>? {
        val urdu = text.take("""(?:($PART)(?: ko| ke| ki| mein| me)? )?(\d{1,2}|$small)(?::([0-5]\d))? (?:$BAJE )?se (\d{1,2}|$small)(?::([0-5]\d))? (?:$BAJE)(?: tak)?(?: ($PART)(?: ko)?)?""")
        if (urdu != null) {
            val part = urdu[1].ifEmpty { urdu[6] }.ifEmpty { if (tonight) "raat" else "" }
            return between(clock(hour(urdu[2]), urdu[3], null, part), clock(hour(urdu[4]), urdu[5], null, part))
        }
        val english = text.take("""(?:from )?$CLOCK ?(am|pm)? ?(?:to|-|se) ?$CLOCK ?(am|pm)(?: tak)?""") ?: return null
        val half = english[6]
        val end = clock(english[4].toInt(), english[5], half, null)
        val start = clock(english[1].toInt(), english[2], english[3].ifEmpty { half }, null)
        // "11 to 1pm" starts in the morning
        return between(if (start != null && end != null && start > end && start >= 12 * 60 && english[3].isEmpty()) start - 12 * 60 else start, end)
    }

    private fun between(start: Int?, end: Int?): Pair<Int, Int>? {
        if (start == null || end == null) return null
        // "9 se 5 baje" ends in the afternoon, "raat 10 se 2 baje" after midnight
        return start to Math.floorMod(end - start, 24 * 60)
    }

    private class Time(val minute: Int, val guessed: Boolean = false, val nextDay: Boolean = false)

    private fun hour(text: String): Int = Words.number(text)?.toInt() ?: 99

    private fun takeTime(text: Text, tonight: Boolean): Time? {
        // "sadhe 4 baje" = 4:30, "sawa 4" = 4:15, "paune 4" = 3:45
        val before = "(?:($PART)(?: ko| ke| ki| mein| me)? )?"
        val after = "(?: ($PART)(?: ko)?)?"
        val fraction = text.take("""$before(${Words.PLUS_HALF}|${Words.PLUS_QUARTER}|${Words.MINUS_QUARTER}) (\d{1,2}|(?:$small)(?= (?:$BAJE)))(?: (?:$BAJE))?$after""")
        if (fraction != null) {
            val part = fraction[1].ifEmpty { fraction[4] }.ifEmpty { if (tonight) "raat" else "" }
            val add = when {
                Regex(Words.PLUS_QUARTER).matches(fraction[2]) -> 15
                Regex(Words.MINUS_QUARTER).matches(fraction[2]) -> -15
                else -> 30
            }
            return clock(hour(fraction[3]), "", null, part)?.let { Time(Math.floorMod(it + add, 24 * 60), guessed = part.isEmpty()) }
        }
        // "dairh baje" = 1:30, "dhai baje" = 2:30, "paanch baje" = 5:00
        val word = text.take("""$before($small|$halves) (?:$BAJE)$after""")
        if (word != null) {
            val part = word[1].ifEmpty { word[3] }.ifEmpty { if (tonight) "raat" else "" }
            val number = Words.number(word[2]) ?: return null
            val minuteText = if (number % 1 == 0.0) "" else "30"
            val midnight = number == 12.0 && Regex(NIGHT).matches(part)
            return clock(number.toInt(), minuteText, null, part)?.let { Time(it, guessed = part.isEmpty(), nextDay = midnight) }
        }
        (text.take("""(?:at |by |around )?$CLOCK ?(am|pm|a\.m\.|p\.m\.)""") ?: text.take("""(?:at |by |around )?$CLOCK ?(am|pm)"""))?.let { g ->
            return clock(g[1].toInt(), g[2], g[3].replace(".", ""), null)?.let { Time(it) }
        }
        val withPart = text.take("""(?:at |in the )?($PART)(?: ko| ke| ki| mein| me)?(?: at)? $CLOCK(?: (?:$BAJE))?""")
            ?: text.take("""(?:at )?$CLOCK(?: (?:$BAJE))?(?: (?:in the|at))? ($PART)(?: ko)?""")?.let { listOf(it[0], it[3], it[1], it[2]) }
        if (withPart != null) {
            val midnight = withPart[2] == "12" && Regex(NIGHT).matches(withPart[1])
            return clock(withPart[2].toInt(), withPart[3], null, withPart[1])?.let { Time(it, nextDay = midnight) }
        }
        val plain = text.take("""(?:at |by |around )?$CLOCK (?:$BAJE|o'?clock)""")
            ?: text.take("""(?:at|by|around) $CLOCK""")
            ?: text.take("""(\d{1,2}):([0-5]\d)""")
        if (plain != null) {
            val part = if (tonight) "raat" else null
            return clock(plain[1].toInt(), plain[2], null, part)?.let { Time(it, guessed = part == null && plain[1].toInt() <= 12) }
        }
        if (text.take("(?:at )?noon") != null) return Time(12 * 60)
        if (text.take("(?:at )?midnight") != null) return Time(0, nextDay = true)
        val part = text.take("(?:in the |at )?($PART)(?: ko)?")?.get(1) ?: return null
        return Time(
            when {
                Regex(MORNING).matches(part) -> 9 * 60
                Regex(NOON).matches(part) -> 14 * 60
                Regex(EVENING).matches(part) -> 18 * 60
                else -> 21 * 60
            }
        )
    }

    /** Minutes after midnight. Without am, pm or a part of the day, 1 to 6 means the afternoon. */
    private fun clock(hour: Int, minuteText: String, half: String?, part: String?): Int? {
        val minute = minuteText.toIntOrNull() ?: 0
        if (hour > 23 || (!half.isNullOrEmpty() && hour !in 1..12)) return null
        val h = when {
            half == "am" -> hour % 12
            half == "pm" -> hour % 12 + 12
            hour > 12 || hour == 0 -> hour
            part.isNullOrEmpty() -> if (hour in 1..6) hour + 12 else hour
            Regex(MORNING).matches(part) -> hour % 12
            Regex(NOON).matches(part) -> if (hour in 10..12) hour else hour + 12
            Regex(EVENING).matches(part) -> hour % 12 + 12
            else -> if (hour == 12) 0 else if (hour >= 6) hour + 12 else hour // night: 1 to 5 is after midnight
        }
        return h * 60 + minute
    }
}
