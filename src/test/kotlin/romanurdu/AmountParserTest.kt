package romanurdu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountParserTest {

    private fun check(text: String, value: String, currency: Boolean = false, rest: String? = null) {
        val a = AmountParser.parse(text) ?: throw AssertionError("nothing found in: $text")
        assertEquals("value of: $text", value, a.value.toPlainString())
        assertEquals("currency of: $text", currency, a.hasCurrency)
        if (rest != null) assertEquals("rest of: $text", rest, a.rest)
    }

    @Test
    fun digits() {
        check("chai 120", "120", rest = "chai")
        check("Rs 1500 petrol", "1500", currency = true, rest = "petrol")
        check("Rs. 1,50,000", "150000", currency = true)
        check("1,500/-", "1500", currency = true)
        check("99.50 rupay", "99.5", currency = true)
        check("5k", "5000")
        check("2.5k rs", "2500", currency = true)
    }

    @Test
    fun unitsAndWords() {
        check("2 hazar", "2000")
        check("paanch sau rupay", "500", currency = true, rest = "")
        check("sau rupay", "100", currency = true)
        check("do lakh", "200000")
        check("3 crore", "30000000")
        check("bees rupay", "20", currency = true)
        check("pachaas hazar", "50000")
    }

    @Test
    fun halvesAndQuarters() {
        check("dhai hazar", "2500")
        check("dairh lakh", "150000")
        check("sadhe teen hazar", "3500")
        check("sawa lakh", "125000")
        check("paune do lakh", "175000")
        check("aadha lakh", "50000")
    }

    @Test
    fun compounds() {
        check("2 hazar 500", "2500")
        check("do hazar paanch sau rupay", "2500", currency = true)
        check("1 lakh 50 hazar", "150000")
        check("teen sau pachaas", "350")
    }

    @Test
    fun doAlsoMeansGive() {
        check("mujhe paanch sau do", "500", rest = "mujhe do")
        assertNull(AmountParser.parse("mujhe kitab do"))
    }

    @Test
    fun quantitiesAreNotMoney() {
        check("5 kg aata 1200", "1200", rest = "5 kg aata")
        check("petrol 10 litre 2700", "2700")
        check("2 darjan ande 600", "600")
        check("paanch sau das baje", "500")
    }

    @Test
    fun currencyWinsOverABareNumber() = check("room 12 ka kiraya 25000 rupay", "25000", currency = true)

    @Test
    fun findsAll() =
        assertEquals(listOf("120", "3000"), AmountParser.parseAll("chai 120 aur petrol 3 hazar").map { it.value.toPlainString() })

    @Test
    fun nothingToFind() {
        for (text in listOf("", "lakh lakh shukriya", "k", "12:30", "2027-01-05", "0", "sau dafa kaha", "0300 1234567", "03001234567", "0300-1234567")) assertNull(text, AmountParser.parse(text))
    }

    @Test
    fun worksWithTheDateParser() {
        val r = DateTimeParser.parse("kal petrol pe dhai hazar rupay lage", java.time.LocalDateTime.of(2026, 12, 17, 10, 0), past = true)
        assertEquals("2026-12-16", r.date.toString())
        check(r.rest, "2500", currency = true, rest = "petrol pe lage")
    }
}
