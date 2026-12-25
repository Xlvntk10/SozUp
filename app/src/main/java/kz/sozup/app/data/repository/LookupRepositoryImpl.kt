package kz.sozup.app.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kz.sozup.app.data.local.dao.LookupCacheDao
import kz.sozup.app.data.mapper.DictionaryData
import kz.sozup.app.data.mapper.LookupCacheMapper
import kz.sozup.app.data.mapper.toDictionaryData
import kz.sozup.app.data.mapper.toTranslations
import kz.sozup.app.data.remote.api.DictionaryApi
import kz.sozup.app.data.remote.api.TranslationApi
import kz.sozup.app.data.remote.safeApiCall
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.domain.repository.LookupRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Опрашивает два API параллельно и объединяет ответы.
 * Полный результат кэшируется, поэтому повторный поиск не тратит лимит и работает без сети.
 */
@Singleton
class LookupRepositoryImpl @Inject constructor(
    private val dictionaryApi: DictionaryApi,
    private val translationApi: TranslationApi,
    private val cacheDao: LookupCacheDao,
    private val cacheMapper: LookupCacheMapper,
    private val clock: Clock,
) : LookupRepository {

    override suspend fun lookup(normalizedWord: String): DataResult<WordLookup> {
        val cached = cacheDao.get(normalizedWord)?.let(cacheMapper::toDomain)
        if (cached?.isComplete == true) return DataResult.Success(cached)

        val (dictionary, translation) = coroutineScope {
            val dictionary = async {
                safeApiCall { dictionaryApi.getEntries(normalizedWord).toDictionaryData() }
            }
            val translation = async {
                safeApiCall { translationApi.translate(normalizedWord).toTranslations(normalizedWord) }
            }
            dictionary.await() to translation.await()
        }

        if (dictionary is DataResult.Failure && translation is DataResult.Failure) {
            return if (cached?.hasData == true) {
                DataResult.Success(cached.copy(
                    dictionaryError = dictionary.error.takeIf { cached.meanings.isEmpty() },
                    translationError = translation.error.takeIf { cached.translations.isEmpty() },
                ))
            } else {
                DataResult.Failure(mainError(dictionary.error, translation.error))
            }
        }

        val lookup = merge(normalizedWord, dictionary, translation, cached)
        cacheDao.save(cacheMapper.toEntity(lookup, clock.millis()))
        return DataResult.Success(lookup)
    }

    private fun merge(
        word: String,
        dictionary: DataResult<DictionaryData>,
        translation: DataResult<List<String>>,
        cached: WordLookup?,
    ): WordLookup {
        val dictionaryData = (dictionary as? DataResult.Success)?.data
        val meanings = dictionaryData?.meanings ?: cached?.meanings.orEmpty()
        val translations = (translation as? DataResult.Success)?.data ?: cached?.translations.orEmpty()
        return WordLookup(
            word = word,
            transcription = dictionaryData?.transcription ?: cached?.transcription,
            audioUrl = dictionaryData?.audioUrl ?: cached?.audioUrl,
            meanings = meanings,
            translations = translations,
            dictionaryError = (dictionary as? DataResult.Failure)?.error?.takeIf { meanings.isEmpty() },
            translationError = (translation as? DataResult.Failure)?.error?.takeIf { translations.isEmpty() },
        )
    }

    /** Из двух причин показываем ту, что лучше объясняет, что делать пользователю. */
    private fun mainError(first: AppError, second: AppError): AppError =
        ERROR_PRIORITY.firstOrNull { it == first || it == second } ?: AppError.UNKNOWN

    private companion object {
        val ERROR_PRIORITY = listOf(
            AppError.NO_INTERNET,
            AppError.TIMEOUT,
            AppError.RATE_LIMITED,
            AppError.SERVER,
            AppError.MALFORMED_RESPONSE,
            AppError.NOT_FOUND,
            AppError.EMPTY_RESPONSE,
        )
    }
}
