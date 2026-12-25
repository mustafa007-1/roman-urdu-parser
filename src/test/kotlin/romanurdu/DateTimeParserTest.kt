package romanurdu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Now is Thursday, 17 December 2026, 10:00. */
class DateTimeParserTest {

    private val now = LocalDateTime.of(2026, 12, 17, 10, 0)

    private fun check(
        text: String, date: String?, time: String? = null, past: Boolean = false,
        repeat: Repeat = Repeat.NONE, minutes: Long = 0, rest: String? = null
    ) {
        val r = DateTimeParser.parse(text, now, past)
        assertEquals("date of: $text", date, r.date?.toString())
        assertEquals("time of: $text", time, r.time?.toString())
        assertEquals("repeat of: $text", repeat, r.repeat)
        assertEquals("duration of: $text", minutes, r.duration.toMinutes())
        if (rest != null) assertEquals("rest of: $text", rest, r.rest)
    }

    @Test
    fun romanUrduDates() {
        check("kal bank jana hai", "2026-12-18", rest = "bank jana hai")
        check("parson bank jana hai", "2026-12-19")
        check("aaj bank", "2026-12-17")
        check("juma ko bank", "2026-12-18", rest = "bank")
        check("jumme ko bank", "2026-12-18")
        check("pir ko bank", "2026-12-21")
        check("agle jumme ko bank", "2026-12-18")
        check("itwar ko safai", "2026-12-20")
        check("3 din baad bank", "2026-12-20")
        check("teen din baad bank", "2026-12-20", rest = "bank")
        check("do hafte baad", "2026-12-31")
        check("agle hafte", "2026-12-24")
        check("agle mahine", "2027-01-17")
        check("agle mahine ki 5 ko kiraya", "2027-01-05", rest = "kiraya")
        check("is mahine ki 25 tareekh ko", "2026-12-25", rest = "")
        check("agle mahine 5 baje", "2027-01-17", "17:00")
        check("25 tareekh ko fees", "2026-12-25")
        check("bees tareekh ko fees", "2026-12-20", rest = "fees")
    }

    @Test
    fun kalAndParsonGoBothWays() {
        check("kal petrol", "2026-12-16", past = true)
        check("parson petrol", "2026-12-15", past = true)
        check("friday petrol", "2026-12-11", past = true)
        check("on 20 dec", "2025-12-20", past = true)
        check("25 tareekh ko", "2026-11-25", past = true)
        check("8 baje", null, "08:00", past = true)
    }

    @Test
    fun wordsForLastAndAgoArePastEvenWithoutTheFlag() {
        check("pichle jumme ko", "2026-12-11")
        check("last monday", "2026-12-14")
        check("last thursday", "2026-12-10")
        check("pichle hafte", "2026-12-10")
        check("pichle mahine", "2026-11-17")
        check("do din pehle", "2026-12-15")
        check("3 days ago", "2026-12-14")
        check("2 ghante pehle", "2026-12-17", "08:00")
    }

    @Test
    fun romanUrduTimes() {
        check("kal shaam 5 baje", "2026-12-18", "17:00", rest = "")
        check("kal subah 9 baje", "2026-12-18", "09:00")
        check("aaj raat 9 baje", "2026-12-17", "21:00")
        check("kal raat ko 10 baje", "2026-12-18", "22:00")
        check("kal raat 12 baje", "2026-12-19", "00:00")
        check("kal raat barah baje", "2026-12-19", "00:00")
        check("kal 5 baje", "2026-12-18", "17:00")
        check("kal paanch baje", "2026-12-18", "17:00", rest = "")
        check("kal subah saat baje", "2026-12-18", "07:00")
        check("kal aath baje raat ko", "2026-12-18", "20:00")
        check("kal dopahar 2 baje", "2026-12-18", "14:00")
        check("kal subah ke 5 baje", "2026-12-18", "05:00", rest = "")
        check("jumerat ki shaam 4 baje", "2026-12-24", "16:00")
        check("kal shaam", "2026-12-18", "18:00")
        check("kal 7:30 baje shaam", "2026-12-18", "19:30")
    }

    @Test
    fun halvesAndQuarters() {
        check("kal sadhe 4 baje", "2026-12-18", "16:30")
        check("kal sadhe paanch baje", "2026-12-18", "17:30", rest = "")
        check("kal sawa 4 baje", "2026-12-18", "16:15")
        check("kal subah paune 9 baje", "2026-12-18", "08:45")
        check("kal dairh baje", "2026-12-18", "13:30")
        check("kal dhai baje", "2026-12-18", "14:30")
        check("dhai ghante baad", "2026-12-17", "12:30")
        check("aadhe ghante mein", "2026-12-17", "10:30")
        check("meeting kal 3 baje dairh ghante ke liye", "2026-12-18", "15:00", minutes = 90, rest = "meeting")
    }

    @Test
    fun ranges() {
        check("kal 3 se 5 baje class", "2026-12-18", "15:00", minutes = 120, rest = "class")
        check("kal shaam 5 se 7 baje class", "2026-12-18", "17:00", minutes = 120, rest = "class")
        check("kal shaam paanch se saat baje tak class", "2026-12-18", "17:00", minutes = 120, rest = "class")
        check("kal subah 9 se 11 baje", "2026-12-18", "09:00", minutes = 120)
        check("kal 9 se 5 baje", "2026-12-18", "09:00", minutes = 480)
        check("kal raat 10 se 2 baje", "2026-12-18", "22:00", minutes = 240)
        check("meeting tomorrow from 3 to 5pm", "2026-12-18", "15:00", minutes = 120)
        check("meeting tomorrow 11am to 1pm", "2026-12-18", "11:00", minutes = 120)
        check("meeting tomorrow 11 to 1pm", "2026-12-18", "11:00", minutes = 120)
        check("meeting tomorrow at 3pm for 2 hours", "2026-12-18", "15:00", minutes = 120)
    }

    @Test
    fun repeats() {
        check("har juma ko", "2026-12-18", repeat = Repeat.WEEKLY)
        check("har mahine ki 5 ko", "2027-01-05", repeat = Repeat.MONTHLY)
        check("roz raat 9 baje", "2026-12-17", "21:00", repeat = Repeat.DAILY)
        check("har subah 7 baje dawai", "2026-12-18", "07:00", repeat = Repeat.DAILY, rest = "dawai")
        check("har raat", "2026-12-17", "21:00", repeat = Repeat.DAILY, rest = "")
        check("har saal", "2026-12-17", repeat = Repeat.YEARLY)
        check("gym every day at 6am", "2026-12-18", "06:00", repeat = Repeat.DAILY)
        check("class every monday at 10am", "2026-12-21", "10:00", repeat = Repeat.WEEKLY)
        check("on the 1st of every month", "2027-01-01", repeat = Repeat.MONTHLY)
    }

    @Test
    fun englishDates() {
        check("call Ali today", "2026-12-17")
        check("call Ali tomorrow", "2026-12-18", rest = "call Ali")
        check("call the day after tomorrow", "2026-12-19")
        check("trip in 2 weeks", "2026-12-31")
        check("exam on 20 dec", "2026-12-20")
        check("exam on December 20th", "2026-12-20")
        check("exam on the 5th", "2027-01-05")
        check("trip 5/1", "2027-01-05")
        check("trip 2027-02-03", "2027-02-03")
        check("meeting on mon", "2026-12-21")
        check("meeting thursday", "2026-12-24") // today is Thursday, so the next one
    }

    @Test
    fun englishTimes() {
        check("call at 5:30 pm", "2026-12-17", "17:30")
        check("call at 9am", "2026-12-18", "09:00") // 9:00 is over today
        check("call tomorrow at 14:15", "2026-12-18", "14:15")
        check("call at 4", "2026-12-17", "16:00")
        check("call at 8", "2026-12-17", "20:00") // 8:00 is over, so tonight
        check("call tomorrow at 8", "2026-12-18", "08:00")
        check("dinner tonight", "2026-12-17", "20:00")
        check("check the oven in 20 minutes", "2026-12-17", "10:20")
        check("in 15 hours", "2026-12-18", "01:00")
    }

    @Test
    fun textWithoutTimeIsLeftAlone() {
        for (text in listOf("", "yaad dila do", "mujhe paani do", "sat sri akal", "no problem", "kaam karna hai", "meeting se 10 minute pehle")) {
            val r = DateTimeParser.parse(text, now)
            assertTrue(text, r.isEmpty)
            assertEquals(text, r.rest)
        }
        check("kal mujhe do kitab do", "2026-12-18", rest = "mujhe do kitab do")
    }

    @Test
    fun impossibleDatesAreNotInvented() {
        check("31 feb", null)
        check("2027-02-30", null)
        check("99/99", null)
        check("99 baje", null)
    }

    @Test
    fun noSentenceCrashes() {
        val words = listOf("kal", "5", "baje", "12:60", "99/99", "every", "1,2,3", "for", "31", "feb", "0", "am", "paune", "sadhe", "dhai", "har",
            "month", "99999999999999999999", "in", "to", "se", "-", "😀", "اردو", "13 pm", "the", "0th", "half an", "00:00", "do", "ghante", "baad",
            "pehle", "raat", "subah", "barah", "ke liye", "tareekh", "pichle", "jumme", "999", "mahine", "2027-13-40", "[", "(", "\\", "$1")
        val random = java.util.Random(1)
        repeat(20_000) {
            val text = (0..random.nextInt(8)).joinToString(" ") { words[random.nextInt(words.size)] }
            val r = try {
                DateTimeParser.parse(text, now, random.nextBoolean()).also { AmountParser.parseAll(text) }
            } catch (e: Exception) {
                throw AssertionError("Crash for: $text", e)
            }
            assertTrue(text, !r.duration.isNegative)
        }
    }
}
