package kz.sozup.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kz.sozup.app.data.local.SozUpDatabase
import kz.sozup.app.data.local.dao.LookupCacheDao
import kz.sozup.app.data.local.dao.TrainingDao
import kz.sozup.app.data.local.dao.WordDao
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SozUpDatabase =
        Room.databaseBuilder(context, SozUpDatabase::class.java, SozUpDatabase.NAME).build()

    @Provides
    fun provideWordDao(database: SozUpDatabase): WordDao = database.wordDao()

    @Provides
    fun provideTrainingDao(database: SozUpDatabase): TrainingDao = database.trainingDao()

    @Provides
    fun provideLookupCacheDao(database: SozUpDatabase): LookupCacheDao = database.lookupCacheDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()
}
