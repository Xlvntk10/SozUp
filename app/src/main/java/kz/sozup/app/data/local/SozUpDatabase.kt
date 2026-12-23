package kz.sozup.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import kz.sozup.app.data.local.dao.LookupCacheDao
import kz.sozup.app.data.local.dao.TrainingDao
import kz.sozup.app.data.local.dao.WordDao
import kz.sozup.app.data.local.entity.LookupCacheEntity
import kz.sozup.app.data.local.entity.ReviewHistoryEntity
import kz.sozup.app.data.local.entity.TrainingSessionEntity
import kz.sozup.app.data.local.entity.WordEntity

@Database(
    entities = [
        WordEntity::class,
        TrainingSessionEntity::class,
        ReviewHistoryEntity::class,
        LookupCacheEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SozUpDatabase : RoomDatabase() {
    abstract fun wordDao(): WordDao
    abstract fun trainingDao(): TrainingDao
    abstract fun lookupCacheDao(): LookupCacheDao

    companion object {
        const val NAME = "sozup.db"
    }
}
