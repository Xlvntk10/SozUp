package kz.sozup.app.presentation.components

import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.InputError
import kz.sozup.app.domain.usecase.WordValidator

data class ErrorMessage(val title: String, val text: String)

fun AppError.toMessage(): ErrorMessage = when (this) {
    AppError.NO_INTERNET -> ErrorMessage(
        "Нет подключения к интернету",
        "Словарь и тренировки работают без сети. Слово можно добавить вручную.",
    )
    AppError.TIMEOUT -> ErrorMessage(
        "Сервер долго не отвечает",
        "Проверьте скорость соединения и повторите запрос.",
    )
    AppError.RATE_LIMITED -> ErrorMessage(
        "Лимит бесплатных запросов исчерпан",
        "Подождите немного или введите перевод вручную.",
    )
    AppError.SERVER -> ErrorMessage(
        "Сервис временно недоступен",
        "Ошибка на стороне сервера. Попробуйте позже.",
    )
    AppError.MALFORMED_RESPONSE -> ErrorMessage(
        "Не удалось прочитать ответ сервера",
        "Повторите запрос или добавьте слово вручную.",
    )
    AppError.NOT_FOUND -> ErrorMessage(
        "Слово не найдено",
        "Проверьте написание или добавьте слово вручную.",
    )
    AppError.EMPTY_RESPONSE -> ErrorMessage(
        "Сервис прислал пустой ответ",
        "Повторите запрос или добавьте слово вручную.",
    )
    AppError.STORAGE -> ErrorMessage(
        "Не удалось прочитать или сохранить данные",
        "Проверьте свободное место на устройстве и повторите.",
    )
    AppError.UNKNOWN -> ErrorMessage(
        "Что-то пошло не так",
        "Повторите попытку.",
    )
}

fun InputError.toMessage(): String = when (this) {
    InputError.EMPTY_WORD -> "Введите английское слово"
    InputError.WORD_TOO_LONG -> "Не больше ${WordValidator.MAX_WORD_LENGTH} символов"
    InputError.WORD_NOT_ENGLISH -> "Используйте только английские буквы, дефис и апостроф"
    InputError.EMPTY_TRANSLATION -> "Введите перевод"
    InputError.TRANSLATION_TOO_LONG -> "Не больше ${WordValidator.MAX_TRANSLATION_LENGTH} символов"
}
