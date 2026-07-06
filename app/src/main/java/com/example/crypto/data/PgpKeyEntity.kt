package com.example.crypto.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pgp_keys")
data class PgpKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val alias: String,
    val userName: String,
    val email: String,
    val keySize: Int, // 1024, 2048, or 4096 bits
    val publicKeyArmored: String,
    val privateKeyArmored: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = false
)
