package kz.sozup.app.data.remote.api

import kz.sozup.app.data.remote.dto.DictionaryEntryDto
import kz.sozup.app.data.remote.dto.TranslationResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Free Dictionary API: транскрипция, аудио, определения и примеры на английском. */
interface DictionaryApi {
    @GET("api/v2/entries/en/{word}")
    suspend fun getEntries(@Path("word") word: String): List<DictionaryEntryDto>

    companion object {
        const val BASE_URL = "https://api.dictionaryapi.dev/"
    }
}

/** MyMemory: перевод с английского на русский. */
interface TranslationApi {
    @GET("get")
    suspend fun translate(
        @Query("q") text: String,
        @Query("langpair") languagePair: String = "en|ru",
    ): TranslationResponseDto

    companion object {
        const val BASE_URL = "https://api.mymemory.translated.net/"
    }
}
