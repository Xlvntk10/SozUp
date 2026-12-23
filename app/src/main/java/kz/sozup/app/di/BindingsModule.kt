package kz.sozup.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kz.sozup.app.data.repository.LookupRepositoryImpl
import kz.sozup.app.data.repository.SettingsRepositoryImpl
import kz.sozup.app.data.repository.TrainingRepositoryImpl
import kz.sozup.app.data.repository.WordRepositoryImpl
import kz.sozup.app.domain.repository.LookupRepository
import kz.sozup.app.domain.repository.ReminderScheduler
import kz.sozup.app.domain.repository.SettingsRepository
import kz.sozup.app.domain.repository.TrainingRepository
import kz.sozup.app.domain.repository.WordRepository
import kz.sozup.app.notification.ReviewNotifier
import kz.sozup.app.notification.SystemReviewNotifier
import kz.sozup.app.utils.AndroidPronunciationPlayer
import kz.sozup.app.utils.DefaultTimeTicker
import kz.sozup.app.utils.PronunciationPlayer
import kz.sozup.app.utils.TimeTicker
import kz.sozup.app.worker.WorkManagerReminderScheduler

@Module
@InstallIn(SingletonComponent::class)
interface BindingsModule {

    @Binds
    fun bindWordRepository(impl: WordRepositoryImpl): WordRepository

    @Binds
    fun bindTrainingRepository(impl: TrainingRepositoryImpl): TrainingRepository

    @Binds
    fun bindLookupRepository(impl: LookupRepositoryImpl): LookupRepository

    @Binds
    fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    fun bindReminderScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler

    @Binds
    fun bindReviewNotifier(impl: SystemReviewNotifier): ReviewNotifier

    /** Без области видимости: у каждой ViewModel свой плеер, который она освобождает. */
    @Binds
    fun bindPronunciationPlayer(impl: AndroidPronunciationPlayer): PronunciationPlayer

    @Binds
    fun bindTimeTicker(impl: DefaultTimeTicker): TimeTicker
}
