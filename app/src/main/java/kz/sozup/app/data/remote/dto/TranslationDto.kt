package kz.sozup.app.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/** Ответ MyMemory. responseStatus приходит то числом, то строкой. */
@Serializable
data class TranslationResponseDto(
    val responseData: TranslationDataDto? = null,
    val responseStatus: JsonPrimitive? = null,
    val responseDetails: String? = null,
    val quotaFinished: Boolean? = null,
    val matches: List<TranslationMatchDto>? = null,
)

@Serializable
data class TranslationDataDto(
    val translatedText: String? = null,
)

@Serializable
data class TranslationMatchDto(
    val segment: String? = null,
    val translation: String? = null,
)
