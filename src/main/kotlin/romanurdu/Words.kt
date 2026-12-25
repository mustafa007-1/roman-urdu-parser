package romanurdu

/** Spellings shared by the parsers. To add a spelling, add it here and add a test sentence for it. */
internal object Words {

    /** Hours and small counts. "Do" (two) is also "give" and "do", so it only counts right before a unit. */
    val small: Map<String, Int> = mapOf(
        "aik" to 1, "ek" to 1, "do" to 2, "teen" to 3, "tin" to 3, "char" to 4, "chaar" to 4,
        "paanch" to 5, "panch" to 5, "chay" to 6, "chhay" to 6, "chhe" to 6, "che" to 6, "saat" to 7, "sat" to 7,
        "aath" to 8, "ath" to 8, "nau" to 9, "no" to 9, "das" to 10, "dus" to 10,
        "gyarah" to 11, "gyara" to 11, "giyarah" to 11, "barah" to 12, "bara" to 12, "baarah" to 12
    )

    /** Larger counts, used for money. */
    val large: Map<String, Int> = mapOf(
        "pandrah" to 15, "pandra" to 15, "bees" to 20, "pachees" to 25, "pachis" to 25, "tees" to 30,
        "chalees" to 40, "chalis" to 40, "pachaas" to 50, "pachas" to 50, "saath" to 60, "sattar" to 70,
        "assi" to 80, "navvay" to 90, "nabbe" to 90
    )

    /** One and a half, and two and a half, have their own words. */
    val halves: Map<String, Double> = mapOf(
        "dairh" to 1.5, "derh" to 1.5, "dedh" to 1.5, "dhai" to 2.5, "dhaai" to 2.5, "adhai" to 2.5
    )

    const val PLUS_HALF: String = "sadhe|saadhe|sarhe|saarhe"
    const val PLUS_QUARTER: String = "sawa"
    const val MINUS_QUARTER: String = "paune|pone|ponay"
    const val HALF: String = "adhe|aadhe|adha|aadha"

    val SMALL: String = alternatives(small.keys)
    val LARGE: String = alternatives(large.keys)
    val HALVES: String = alternatives(halves.keys)

    /** Longest first, so that "chaar" is not read as "cha". */
    fun alternatives(words: Collection<String>): String = words.sortedByDescending { it.length }.joinToString("|")

    /** The number written as digits or as a word, or null. */
    fun number(text: String): Double? =
        text.toDoubleOrNull() ?: small[text]?.toDouble() ?: halves[text] ?: large[text]?.toDouble()

    fun tidy(text: String): String =
        text.replace(Regex("""\s+"""), " ").replace(Regex(""" ([,.?!])"""), "$1").trim(' ', ',', '.', '-')
}
