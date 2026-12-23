package kz.sozup.app.data.mapper

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kz.sozup.app.data.local.entity.LookupCacheEntity
import kz.sozup.app.domain.model.Meaning
import kz.sozup.app.domain.model.WordLookup
import javax.inject.Inject

/** Хранит списки значений и переводов в кэше в виде JSON. */
class LookupCacheMapper @Inject constructor(private val json: Json) {

    fun toEntity(lookup: WordLookup, fetchedAt: Long) = LookupCacheEntity(
        normalizedWord = lookup.word,
        transcription = lookup.transcription,
        audioUrl = lookup.audioUrl,
        meaningsJson = json.encodeToString(lookup.meanings.map { it.toCached() }),
        translationsJson = json.encodeToString(lookup.translations),
        fetchedAt = fetchedAt,
    )

    /** Повреждённая запись кэша равносильна её отсутствию. */
    fun toDomain(entity: LookupCacheEntity): WordLookup? = try {
        WordLookup(
            word = entity.normalizedWord,
            transcription = entity.transcription,
            audioUrl = entity.audioUrl,
            meanings = json.decodeFromString<List<CachedMeaning>>(entity.meaningsJson)
                .map { Meaning(it.partOfSpeech, it.definition, it.example) },
            translations = json.decodeFromString<List<String>>(entity.translationsJson),
            isFromCache = true,
        )
    } catch (_: SerializationException) {
        null
    }

    private fun Meaning.toCached() = CachedMeaning(partOfSpeech, definition, example)

    @Serializable
    private data class CachedMeaning(
        val partOfSpeech: String?,
        val definition: String,
        val example: String?,
    )
}
