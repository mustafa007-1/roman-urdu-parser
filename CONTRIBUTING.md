# Contributing

Roman Urdu has no fixed spelling, so the most useful contribution is a sentence people really type that the library gets wrong.

**To report one,** open an issue with the sentence and what it should mean.

**To fix one:**

1. Add the sentence to `DateTimeParserTest` or `AmountParserTest` and see it fail.
2. Add the spelling. Numbers are in `Words.kt`; days, parts of the day and units are at the top of `DateTimeParser.kt`; money units are in `AmountParser.kt`.
3. Run `./gradlew test` and open a pull request.

Be careful with short words that mean something else: "do" is two and also "give", "no" is nine and also "no", "saath" is sixty and also "with". They should only count next to a unit such as "baje" or "hazar".

The parser runs on Android too, so avoid `[:` inside a regular expression: Android reads it as the start of a character class and crashes.
