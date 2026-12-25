# Roman Urdu Parser

[![Tests](https://github.com/mustafa007-1/roman-urdu-parser/actions/workflows/test.yml/badge.svg)](https://github.com/mustafa007-1/roman-urdu-parser/actions/workflows/test.yml)

A small Kotlin library that finds **dates, times and amounts of money** in Roman Urdu and English text. It works offline and needs nothing but the Kotlin standard library.

```kotlin
val r = DateTimeParser.parse("kal shaam sadhe 5 baje Ali se milna hai")
r.date   // tomorrow
r.time   // 17:30
r.rest   // "Ali se milna hai"

AmountParser.parse("petrol dhai hazar rupay")?.value   // 2500
```

It began as the parser inside [Tracker](https://github.com/mustafa007-1/tracker-app), an Android app for reminders and expenses.

## What it understands

Examples are read on Thursday, 17 December 2026, at 10:00.

| Text | Result |
|---|---|
| `kal shaam 5 baje` | 18 Dec, 17:00 |
| `kal dhai baje` | 18 Dec, 14:30 |
| `kal subah paune 9 baje` | 18 Dec, 08:45 |
| `kal shaam paanch se saat baje tak` | 18 Dec, 17:00, for 2 hours |
| `dhai ghante baad` | 17 Dec, 12:30 |
| `teen din baad` | 20 Dec |
| `pichle jumme ko` | 11 Dec |
| `agle mahine ki 5 ko` | 5 Jan |
| `har subah 7 baje` | every day at 07:00, from 18 Dec |
| `har mahine ki 5 ko` | every month, from 5 Jan |
| `every monday at 10am` | every week, from 21 Dec, 10:00 |

| Text | Amount |
|---|---|
| `Rs 1,50,000` | 150000 |
| `sadhe teen hazar` | 3500 |
| `dairh lakh` | 150000 |
| `do hazar paanch sau rupay` | 2500 |
| `5 kg aata 1200` | 1200 |

## Kal: yesterday or tomorrow?

"Kal" is both, and "parson" is two days either way. Only you know whether your user is planning something or writing down something that happened, so you say which:

```kotlin
DateTimeParser.parse("kal bank jana hai", now)               // tomorrow
DateTimeParser.parse("kal petrol 500", now, past = true)     // yesterday
```

## Dates and money together

Take the date out first, then look for the amount in what is left. Otherwise "25 tareekh" can look like 25 rupees.

```kotlin
val found = DateTimeParser.parse("kal petrol pe dhai hazar rupay lage", now, past = true)
val amount = AmountParser.parse(found.rest)
found.date      // yesterday
amount?.value   // 2500
amount?.rest    // "petrol pe lage"
```

## Install

With [JitPack](https://jitpack.io):

```kotlin
repositories { maven("https://jitpack.io") }
dependencies { implementation("com.github.mustafa007-1:roman-urdu-parser:0.1.0") }
```

It needs Java 11 or newer. On Android it uses `java.time`, so set `minSdk` to 26 or turn on core library desugaring.

## Limits

- It uses rules, not a language model, so a spelling it has not seen is ignored. Please [report it](CONTRIBUTING.md).
- It reads Roman Urdu and English, not Urdu script.
- One sentence gives one date and one time.
- Without "subah" or "shaam", 1 to 6 is taken as the afternoon: "kal 5 baje" is 17:00.
- "Hafte ko" can mean Saturday or "in the week", so it is not guessed. "Sanichar" works.
- A name can be a time word: "Sham" is read as evening and "Peer" as Monday.
- `rest` is the sentence without the words that were understood. Small words such as "ki" or "tak" can remain.

## Develop

```
./gradlew test
```

## License

[MIT](LICENSE)
