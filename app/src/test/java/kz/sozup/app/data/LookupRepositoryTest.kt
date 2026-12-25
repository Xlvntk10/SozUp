package kz.sozup.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.runBlocking
import kz.sozup.app.data.mapper.LookupCacheMapper
import kz.sozup.app.data.remote.safeApiCall
import kz.sozup.app.data.remote.EmptyBodyInterceptor
import kz.sozup.app.data.remote.api.DictionaryApi
import kz.sozup.app.data.remote.api.TranslationApi
import kz.sozup.app.data.repository.LookupRepositoryImpl
import kz.sozup.app.di.NetworkModule
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import kz.sozup.app.domain.model.WordLookup
import kz.sozup.app.testing.FakeClock
import kz.sozup.app.testing.FakeLookupCacheDao
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Настоящие Retrofit, OkHttp и разбор JSON против локального MockWebServer. */
class LookupRepositoryTest {

    private val server = MockWebServer()
    private val cacheDao = FakeLookupCacheDao()
    private lateinit var repository: LookupRepositoryImpl

    private var dictionaryResponse = json(DICTIONARY_OK)
    private var translationResponse = json(TRANSLATION_OK)

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.path!!.startsWith("/api/v2/entries/en/")) dictionaryResponse else translationResponse
        }
        server.start()
        val json = NetworkModule.provideJson()
        val client = OkHttpClient.Builder()
            .callTimeout(400, TimeUnit.MILLISECONDS)
            .addInterceptor(EmptyBodyInterceptor())
            .build()
        val retrofit = NetworkModule.createRetrofit(server.url("/").toString(), client, json)
        repository = LookupRepositoryImpl(
            retrofit.create(DictionaryApi::class.java),
            retrofit.create(TranslationApi::class.java),
            cacheDao,
            LookupCacheMapper(json),
            FakeClock(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setBody(body).setHeader("Content-Type", "application/json")

    private fun lookup(word: String = "apple") = runBlocking { repository.lookup(word) }

    private fun success(): WordLookup = (lookup() as DataResult.Success).data

    private fun bothFail(response: () -> MockResponse) {
        dictionaryResponse = response()
        translationResponse = response()
    }

    @Test
    fun `answers of two services are combined`() {
        val result = success()

        assertEquals("/ˈæp.əl/", result.transcription)
        assertEquals("https://audio.example/apple.mp3", result.audioUrl)
        assertEquals("A round fruit.", result.meanings.first().definition)
        assertEquals("An apple a day.", result.meanings.first().example)
        assertEquals(listOf("яблоко", "яблочный"), result.translations)
        assertNull(result.dictionaryError)
        assertNull(result.translationError)
    }

    @Test
    fun `request contains word and language pair`() {
        lookup("look up")
        val urls = List(2) { server.takeRequest().requestUrl!! }
        val dictionary = urls.first { "api" in it.pathSegments }
        val translation = urls.first { "get" in it.pathSegments }
        assertEquals("look up", dictionary.pathSegments.last())
        assertEquals("look up", translation.queryParameter("q"))
        assertEquals("en|ru", translation.queryParameter("langpair"))
    }

    @Test
    fun `missing optional fields do not break parsing`() {
        dictionaryResponse = json("""[{"word":"apple","meanings":[{"definitions":[{"definition":"A fruit."},{}]}]}]""")
        val result = success()
        assertNull(result.transcription)
        assertNull(result.audioUrl)
        assertNull(result.meanings.single().partOfSpeech)
        assertNull(result.meanings.single().example)
    }

    @Test
    fun `translation is shown when dictionary fails`() {
        dictionaryResponse = json("{}", 500)
        val result = success()
        assertEquals("яблоко", result.translations.first())
        assertEquals(AppError.SERVER, result.dictionaryError)
        assertTrue(result.meanings.isEmpty())
    }

    @Test
    fun `definition is shown when translation limit is reached`() {
        translationResponse = json("{}", 429)
        val result = success()
        assertEquals(1, result.meanings.size)
        assertEquals(AppError.RATE_LIMITED, result.translationError)
    }

    @Test
    fun `quota warning inside a normal answer is not a translation`() {
        translationResponse = json(TRANSLATION_QUOTA)
        val result = success()
        assertTrue(result.translations.isEmpty())
        assertEquals(AppError.RATE_LIMITED, result.translationError)
    }

    @Test
    fun `untranslated echo is treated as empty answer`() {
        translationResponse = json("""{"responseData":{"translatedText":"apple"},"responseStatus":200}""")
        assertEquals(AppError.EMPTY_RESPONSE, success().translationError)
    }

    @Test
    fun `unknown word gives not found`() {
        dictionaryResponse = json("""{"title":"No Definitions Found"}""", 404)
        translationResponse = json("""{"responseData":{"translatedText":"zzqqx"},"responseStatus":"200"}""")
        assertEquals(DataResult.Failure(AppError.NOT_FOUND), lookup("zzqqx"))
    }

    @Test
    fun `http 429 and 500 are distinguished`() {
        bothFail { json("{}", 429) }
        assertEquals(DataResult.Failure(AppError.RATE_LIMITED), lookup())
        bothFail { json("{}", 500) }
        assertEquals(DataResult.Failure(AppError.SERVER), lookup())
    }

    @Test
    fun `dictionary timeout preserves translations for HTTP 408 and 504`() {
        for (code in listOf(408, 504)) {
            dictionaryResponse = json("{}", code)
            val result = lookup("word$code") as DataResult.Success
            assertEquals(AppError.TIMEOUT, result.data.dictionaryError)
            assertEquals("яблоко", result.data.translations.first())
            assertNull(result.data.translationError)
        }
    }

    @Test
    fun `translation server failure preserves definitions for HTTP 502 and 503`() {
        for (code in listOf(502, 503)) {
            translationResponse = json("{}", code)
            val result = lookup("word$code") as DataResult.Success
            assertEquals(AppError.SERVER, result.data.translationError)
            assertEquals("A round fruit.", result.data.meanings.first().definition)
            assertNull(result.data.dictionaryError)
        }
    }

    @Test
    fun `safeApiCall propagates the original cancellation`() {
        val cancellation = CancellationException("lookup cancelled")
        val thrown = runCatching {
            runBlocking { safeApiCall<Unit> { throw cancellation } }
        }.exceptionOrNull()
        assertSame(cancellation, thrown)
    }

    @Test
    fun `cancelling lookup stops both pending calls before caching`() = runBlocking {
        val dictionaryStarted = CompletableDeferred<Unit>()
        val translationStarted = CompletableDeferred<Unit>()
        val pendingRepository = LookupRepositoryImpl(
            object : DictionaryApi {
                override suspend fun getEntries(word: String): Nothing {
                    dictionaryStarted.complete(Unit)
                    awaitCancellation()
                }
            },
            object : TranslationApi {
                override suspend fun translate(text: String, languagePair: String): Nothing {
                    translationStarted.complete(Unit)
                    awaitCancellation()
                }
            },
            cacheDao,
            LookupCacheMapper(NetworkModule.provideJson()),
            FakeClock(),
        )
        val search = launch { pendingRepository.lookup("apple") }
        withTimeout(5_000) {
            dictionaryStarted.await()
            translationStarted.await()
            search.cancelAndJoin()
        }
        assertTrue(search.isCancelled)
        assertNull(cacheDao.get("apple"))
    }

    @Test
    fun `partial cached translation keeps the current dictionary error`() {
        dictionaryResponse = json("{}", 503)
        success()
        dictionaryResponse = json("{}", 504)
        translationResponse = json("{}", 502)

        val result = success()

        assertTrue(result.isFromCache)
        assertEquals("яблоко", result.translations.first())
        assertEquals(AppError.TIMEOUT, result.dictionaryError)
        assertNull(result.translationError)
    }

    @Test
    fun `empty body gives empty response error`() {
        bothFail { MockResponse().setResponseCode(200) }
        assertEquals(DataResult.Failure(AppError.EMPTY_RESPONSE), lookup())
    }

    @Test
    fun `empty json list gives empty response error`() {
        dictionaryResponse = json("[]")
        assertEquals(AppError.EMPTY_RESPONSE, success().dictionaryError)
    }

    @Test
    fun `malformed json does not crash`() {
        bothFail { json("<html>oops") }
        assertEquals(DataResult.Failure(AppError.MALFORMED_RESPONSE), lookup())
    }

    @Test
    fun `slow server gives timeout`() {
        bothFail { MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE) }
        assertEquals(DataResult.Failure(AppError.TIMEOUT), lookup())
    }

    @Test
    fun `offline without cache gives no internet`() {
        server.shutdown()
        assertEquals(DataResult.Failure(AppError.NO_INTERNET), lookup())
    }

    @Test
    fun `complete result is cached and available offline`() {
        success()
        val requestsBefore = server.requestCount
        server.shutdown()

        val cached = success()

        assertTrue(cached.isFromCache)
        assertEquals("яблоко", cached.translations.first())
        assertEquals("A round fruit.", cached.meanings.first().definition)
        assertEquals(requestsBefore, server.requestCount)
    }

    @Test
    fun `partial cache is completed on the next request`() {
        translationResponse = json("{}", 500)
        success()
        dictionaryResponse = json("{}", 500)
        translationResponse = json(TRANSLATION_OK)

        val result = success()

        assertTrue(result.isComplete)
        assertNull(result.dictionaryError)
    }

    private companion object {
        const val DICTIONARY_OK = """[{"word":"apple","phonetic":"/ˈæp.əl/",
            "phonetics":[{"text":"/ˈæp.əl/","audio":""},{"audio":"https://audio.example/apple.mp3"}],
            "meanings":[{"partOfSpeech":"noun","definitions":[
                {"definition":"A round fruit.","example":"An apple a day.","synonyms":[]}]}],
            "sourceUrls":["https://en.wiktionary.org/wiki/apple"]}]"""
        const val TRANSLATION_OK = """{"responseData":{"translatedText":"яблоко","match":1},
            "quotaFinished":false,"responseStatus":200,
            "matches":[{"segment":"Apple","translation":"Яблоко"},
                {"segment":"apple","translation":"яблочный"},
                {"segment":"apple pie","translation":"яблочный пирог"}]}"""
        const val TRANSLATION_QUOTA = """{"responseData":{"translatedText":
            "MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE TRANSLATIONS FOR TODAY."},"responseStatus":200}"""
    }
}
