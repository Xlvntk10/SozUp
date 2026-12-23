package kz.sozup.app.data.mapper

import kz.sozup.app.data.remote.EmptyBodyException
import kz.sozup.app.data.remote.QuotaExceededException
import kz.sozup.app.data.remote.dto.DictionaryEntryDto
import kz.sozup.app.data.remote.dto.TranslationResponseDto
import kz.sozup.app.domain.model.Meaning

private const val MAX_MEANINGS = 6
private const val MAX_DEFINITIONS_PER_PART = 2
private const val MAX_TRANSLATIONS = 4
private const val MAX_TRANSLATION_LENGTH = 60
private const val STATUS_OK = "200"
private const val STATUS_LIMIT = "429"
private const val QUOTA_WARNING = "MYMEMORY WARNING"
private val CYRILLIC = Regex("[А-Яа-яЁё]")

/** Часть [kz.sozup.app.domain.model.WordLookup], полученная из словаря. */
data class DictionaryData(
    val transcription: String?,
    val audioUrl: String?,
    val meanings: List<Meaning>,
)

fun List<DictionaryEntryDto>.toDictionaryData(): DictionaryData {
    val phonetics = flatMap { it.phonetics.orEmpty() }
    val transcription = firstNotNullOfOrNull { it.phonetic.clean() }
        ?: phonetics.firstNotNullOfOrNull { it.text.clean() }
    val audioUrl = phonetics.firstNotNullOfOrNull { it.audio.clean() }?.toHttps()
    val meanings = flatMap { it.meanings.orEmpty() }
        .flatMap { meaning ->
            meaning.definitions.orEmpty()
                .mapNotNull { dto ->
                    dto.definition.clean()?.let { definition ->
                        Meaning(meaning.partOfSpeech.clean(), definition, dto.example.clean())
                    }
                }
                .take(MAX_DEFINITIONS_PER_PART)
        }
        .take(MAX_MEANINGS)

    if (transcription == null && audioUrl == null && meanings.isEmpty()) throw EmptyBodyException()
    return DictionaryData(transcription, audioUrl, meanings)
}

/**
 * Варианты перевода, первый самый вероятный. При исчерпанном лимите MyMemory присылает
 * предупреждение в поле перевода, поэтому такой ответ считается ошибкой, а не переводом.
 */
fun TranslationResponseDto.toTranslations(source: String): List<String> {
    val mainText = responseData?.translatedText.orEmpty()
    val status = responseStatus?.content
    if (
        quotaFinished == true ||
        status == STATUS_LIMIT ||
        mainText.contains(QUOTA_WARNING, ignoreCase = true)
    ) {
        throw QuotaExceededException()
    }
    if (status != null && status != STATUS_OK) throw EmptyBodyException()

    val alternatives = matches.orEmpty()
        .filter { it.segment?.trim().equals(source, ignoreCase = true) }
        .map { it.translation }
    val translations = (listOf(mainText) + alternatives)
        .mapNotNull { it.clean()?.trimEnd('.', ',', ';', '!') }
        .filter { it.length <= MAX_TRANSLATION_LENGTH && CYRILLIC.containsMatchIn(it) }
        .distinctBy { it.lowercase() }
        .take(MAX_TRANSLATIONS)
    if (translations.isEmpty()) throw EmptyBodyException()
    return translations
}

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** Старые записи словаря приходят в виде «//ssl.gstatic.com/...». */
private fun String.toHttps(): String = when {
    startsWith("//") -> "https:$this"
    startsWith("http://") -> "https://" + removePrefix("http://")
    else -> this
}
