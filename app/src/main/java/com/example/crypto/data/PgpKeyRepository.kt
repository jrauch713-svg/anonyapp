package com.example.crypto.data

import kotlinx.coroutines.flow.Flow

class PgpKeyRepository(private val pgpKeyDao: PgpKeyDao) {
    val allKeys: Flow<List<PgpKeyEntity>> = pgpKeyDao.getAllKeys()
    val activeKeyFlow: Flow<PgpKeyEntity?> = pgpKeyDao.getActiveKeyFlow()

    suspend fun getActiveKey(): PgpKeyEntity? = pgpKeyDao.getActiveKey()

    suspend fun insertKey(key: PgpKeyEntity) {
        pgpKeyDao.insertKey(key)
    }

    suspend fun deleteKeyById(id: Int) {
        pgpKeyDao.deleteKeyById(id)
    }

    suspend fun makeKeyActive(id: Int) {
        pgpKeyDao.makeKeyActive(id)
    }
}
