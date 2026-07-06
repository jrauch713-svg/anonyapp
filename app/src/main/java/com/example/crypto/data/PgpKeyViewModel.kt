package com.example.crypto.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.CryptoHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PgpKeyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: PgpKeyRepository

    val allKeys: StateFlow<List<PgpKeyEntity>>
    val activeKey: StateFlow<PgpKeyEntity?>

    init {
        val db = PgpKeyDatabase.getDatabase(application)
        repository = PgpKeyRepository(db.pgpKeyDao())
        
        allKeys = repository.allKeys.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
        
        activeKey = repository.activeKeyFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )
    }

    fun generateAndSaveKeyPair(
        alias: String,
        userName: String,
        email: String,
        keySize: Int,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    val kp = CryptoHelper.generateKeyPair(keySize)
                    val pubArmored = CryptoHelper.publicKeyToArmoredString(kp.public)
                    val privArmored = CryptoHelper.privateKeyToArmoredString(kp.private)
                    PgpKeyEntity(
                        alias = alias,
                        userName = userName,
                        email = email,
                        keySize = keySize,
                        publicKeyArmored = pubArmored,
                        privateKeyArmored = privArmored,
                        isActive = allKeys.value.isEmpty() // Automatically make active if it is the first key
                    )
                }
                repository.insertKey(result)
                onComplete(true, "Successfully generated $alias key pair!")
            } catch (e: Exception) {
                onComplete(false, "Failed to generate: ${e.message}")
            }
        }
    }

    fun importPublicKey(alias: String, userName: String, email: String, armoredPublicKey: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    // Dry run validation
                    CryptoHelper.parsePublicKey(armoredPublicKey)
                }
                val entity = PgpKeyEntity(
                    alias = alias,
                    userName = userName,
                    email = email,
                    keySize = 0, // Imported key size not easily extracted from naked X509 public key specs here
                    publicKeyArmored = armoredPublicKey,
                    privateKeyArmored = "", // No private key for pure imported public key
                    isActive = allKeys.value.isEmpty()
                )
                repository.insertKey(entity)
                onComplete(true, "Successfully imported public key for $alias!")
            } catch (e: Exception) {
                onComplete(false, "Import failed: Ensure it's a valid RSA public key block.")
            }
        }
    }

    fun deleteKey(id: Int) {
        viewModelScope.launch {
            repository.deleteKeyById(id)
        }
    }

    fun selectActiveKey(id: Int) {
        viewModelScope.launch {
            repository.makeKeyActive(id)
        }
    }
}
