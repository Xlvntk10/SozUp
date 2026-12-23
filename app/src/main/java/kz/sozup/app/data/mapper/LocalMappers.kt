package kz.sozup.app.data.mapper

import kz.sozup.app.data.local.entity.ReviewHistoryEntity
import kz.sozup.app.data.local.entity.WordEntity
import kz.sozup.app.domain.model.ReviewGrade
import kz.sozup.app.domain.model.ReviewRecord
import kz.sozup.app.domain.model.Word

fun WordEntity.toDomain() = Word(
    id = id,
    word = word,
    normalizedWord = normalizedWord,
    translation = translation,
    transcription = transcription,
    definition = definition,
    example = example,
    audioUrl = audioUrl,
    partOfSpeech = partOfSpeech,
    createdAt = createdAt,
    lastReviewedAt = lastReviewedAt,
    nextReviewAt = nextReviewAt,
    reviewCount = reviewCount,
    interval = interval,
    learningStage = learningStage,
    isFavorite = isFavorite,
)

fun Word.toEntity() = WordEntity(
    id = id,
    word = word,
    normalizedWord = normalizedWord,
    translation = translation,
    transcription = transcription,
    definition = definition,
    example = example,
    audioUrl = audioUrl,
    partOfSpeech = partOfSpeech,
    createdAt = createdAt,
    lastReviewedAt = lastReviewedAt,
    nextReviewAt = nextReviewAt,
    reviewCount = reviewCount,
    interval = interval,
    learningStage = learningStage,
    isFavorite = isFavorite,
)

fun ReviewHistoryEntity.toDomain() = ReviewRecord(
    id = id,
    wordId = wordId,
    sessionId = sessionId,
    grade = ReviewGrade.valueOf(grade),
    reviewedAt = reviewedAt,
)
