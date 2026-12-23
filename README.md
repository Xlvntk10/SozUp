# SozUp

Android-приложение для изучения английских слов: поиск с переводом, личный словарь и карточки с интервальными повторениями. Учебный проект по предмету Kotlin, тема «Трекер изучения иностранных слов».

## Возможности

- Поиск слова сразу в двух бесплатных API: определение, транскрипция, пример и аудио из Free Dictionary API, перевод на русский из MyMemory.
- Личный словарь в Room: добавление, ручной ввод, редактирование, удаление, избранное, фильтры и сортировка.
- Карточки с 3D-переворотом и четырьмя оценками. Интервалы: 10 минут, 1, 3, 7, 14 и 30 дней.
- Напоминания через WorkManager с переходом из уведомления в тренировку.
- Статистика по истории ответов: активность за 7 дней, серия дней, процент успеха, распределение по этапам.
- Светлая, тёмная и системная темы. На широком экране вместо нижней панели боковая.

Без интернета работает всё, кроме поиска новых слов и загрузки аудиозаписей. Слово без записи читает синтезатор речи телефона, если он установлен.

## Технологии

Kotlin 2.2, Jetpack Compose и Material 3, MVVM, Hilt, Room, Retrofit 3 и OkHttp 5, kotlinx.serialization, Coroutines и Flow, WorkManager, DataStore, Navigation Compose, LeakCanary (только debug). Версии перечислены в [gradle/libs.versions.toml](gradle/libs.versions.toml).

## Запуск

Нужны Android Studio с поддержкой AGP 8.13 или новее и Android SDK Platform 36. Минимальная версия Android: 8.0 (API 26).

1. Откройте папку проекта в Android Studio и дождитесь синхронизации Gradle.
2. Выберите эмулятор или телефон и нажмите Run.

Из командной строки Windows:

```bat
gradlew.bat assembleDebug
gradlew.bat testDebugUnitTest
gradlew.bat lintDebug
gradlew.bat connectedDebugAndroidTest
```

Последней команде нужен запущенный эмулятор или телефон. Готовый APK появляется в `app/build/outputs/apk/debug/app-debug.apk`.

Ключи API не нужны.

## Документация

- [Архитектура](docs/ARCHITECTURE.md)
- [Тестирование](docs/TESTING.md)
- [Подготовка к защите](docs/DEFENSE.md)
- [Декларация об использовании ИИ](docs/AI_DECLARATION.md)

## Источники данных и лицензии

- [Free Dictionary API](https://dictionaryapi.dev), данные Wiktionary, CC BY-SA 3.0
- [MyMemory](https://mymemory.translated.net), бесплатный перевод с суточным лимитом
- Шрифт [Inter](https://rsms.me/inter/), SIL Open Font License 1.1

## Команда

Кусымбаев Алан, Қазымов Елдос, Кәкеше Ақерке, Қазымбек Диана. Темы выступлений описаны в [DEFENSE.md](docs/DEFENSE.md).
