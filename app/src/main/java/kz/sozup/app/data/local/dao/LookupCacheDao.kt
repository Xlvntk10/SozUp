package kz.sozup.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kz.sozup.app.data.local.entity.LookupCacheEntity

@Dao
interface LookupCacheDao {

    @Query("SELECT * FROM lookup_cache WHERE normalizedWord = :normalizedWord")
    suspend fun get(normalizedWord: String): LookupCacheEntity?

    @Upsert
    suspend fun save(entry: LookupCacheEntity)
}
