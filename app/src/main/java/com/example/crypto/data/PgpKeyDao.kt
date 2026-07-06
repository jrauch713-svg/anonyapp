package com.example.crypto.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PgpKeyDao {
    @Query("SELECT * FROM pgp_keys ORDER BY createdAt DESC")
    fun getAllKeys(): Flow<List<PgpKeyEntity>>

    @Query("SELECT * FROM pgp_keys WHERE isActive = 1 LIMIT 1")
    fun getActiveKeyFlow(): Flow<PgpKeyEntity?>

    @Query("SELECT * FROM pgp_keys WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveKey(): PgpKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKey(key: PgpKeyEntity)

    @Query("DELETE FROM pgp_keys WHERE id = :id")
    suspend fun deleteKeyById(id: Int)

    @Query("UPDATE pgp_keys SET isActive = 0")
    suspend fun clearActiveKeys()

    @Query("UPDATE pgp_keys SET isActive = 1 WHERE id = :id")
    suspend fun setActiveKeyOnly(id: Int)

    @Transaction
    suspend fun makeKeyActive(id: Int) {
        clearActiveKeys()
        setActiveKeyOnly(id)
    }
}
