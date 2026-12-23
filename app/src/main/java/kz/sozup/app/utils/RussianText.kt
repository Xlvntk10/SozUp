package kz.sozup.app.utils

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private val RUSSIAN: Locale = Locale.forLanguageTag("ru")
private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM, HH:mm", RUSSIAN)

/** Выбирает форму слова: 1 слово, 2 слова, 5 слов. */
fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val lastTwo = count % 100
    val last = count % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}

fun countRu(count: Int, one: String, few: String, many: String): String =
    "$count ${pluralRu(count, one, few, many)}"

/** Короткая подпись интервала: «10 мин», «3 дн». */
fun formatInterval(millis: Long): String {
    val days = TimeUnit.MILLISECONDS.toDays(millis)
    if (days > 0) return "$days дн"
    val hours = TimeUnit.MILLISECONDS.toHours(millis)
    if (hours > 0) return "$hours ч"
    return "${TimeUnit.MILLISECONDS.toMinutes(millis)} мин"
}

fun formatDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(zone))

fun partOfSpeechRu(partOfSpeech: String): String = when (partOfSpeech.lowercase(Locale.ROOT)) {
    "noun" -> "существительное"
    "verb" -> "глагол"
    "adjective" -> "прилагательное"
    "adverb" -> "наречие"
    "pronoun" -> "местоимение"
    "preposition" -> "предлог"
    "conjunction" -> "союз"
    "interjection" -> "междометие"
    "numeral" -> "числительное"
    "determiner", "article" -> "определитель"
    "proper noun" -> "имя собственное"
    else -> partOfSpeech
}
