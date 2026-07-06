package com.example.crypto

import android.util.Base64
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import javax.crypto.Cipher

object CryptoHelper {
    fun generateKeyPair(keySize: Int = 1024): KeyPair {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(keySize) // Customizable key size for educational study
        return kpg.generateKeyPair()
    }

    fun parsePublicKey(armored: String): PublicKey {
        val cleanBase64 = textFromArmoredKey(armored)
        val keyBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
        val keySpec = java.security.spec.X509EncodedKeySpec(keyBytes)
        return java.security.KeyFactory.getInstance("RSA").generatePublic(keySpec)
    }

    fun parsePrivateKey(armored: String): PrivateKey {
        val cleanBase64 = textFromArmoredKey(armored)
        val keyBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
        val keySpec = java.security.spec.PKCS8EncodedKeySpec(keyBytes)
        return java.security.KeyFactory.getInstance("RSA").generatePrivate(keySpec)
    }

    fun encrypt(plainText: String, publicKey: PublicKey): String {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encryptedBytes, Base64.DEFAULT).trim()
    }

    fun decrypt(encryptedBase64: String, privateKey: PrivateKey): String {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.DECRYPT_MODE, privateKey)
        val decodedBytes = Base64.decode(encryptedBase64, Base64.DEFAULT)
        val decryptedBytes = cipher.doFinal(decodedBytes)
        return String(decryptedBytes, Charsets.UTF_8)
    }

    fun sign(plainText: String, privateKey: PrivateKey): String {
        val privateSignature = java.security.Signature.getInstance("SHA256withRSA")
        privateSignature.initSign(privateKey)
        privateSignature.update(plainText.toByteArray(Charsets.UTF_8))
        val signatureBytes = privateSignature.sign()
        return Base64.encodeToString(signatureBytes, Base64.DEFAULT).trim()
    }

    fun verify(plainText: String, signatureBase64: String, publicKey: PublicKey): Boolean {
        val publicSignature = java.security.Signature.getInstance("SHA256withRSA")
        publicSignature.initVerify(publicKey)
        publicSignature.update(plainText.toByteArray(Charsets.UTF_8))
        val signatureBytes = Base64.decode(signatureBase64, Base64.DEFAULT)
        return publicSignature.verify(signatureBytes)
    }

    fun publicKeyToArmoredString(publicKey: PublicKey): String {
        val encoded = Base64.encodeToString(publicKey.encoded, Base64.DEFAULT).trim()
        return "-----BEGIN PGP PUBLIC KEY BLOCK-----\n\n$encoded\n-----END PGP PUBLIC KEY BLOCK-----"
    }

    fun privateKeyToArmoredString(privateKey: PrivateKey): String {
        val encoded = Base64.encodeToString(privateKey.encoded, Base64.DEFAULT).trim()
        return "-----BEGIN PGP PRIVATE KEY BLOCK-----\n\n$encoded\n-----END PGP PRIVATE KEY BLOCK-----"
    }

    fun textFromArmoredKey(armored: String): String {
        return armored
            .replace("-----BEGIN PGP PUBLIC KEY BLOCK-----", "")
            .replace("-----END PGP PUBLIC KEY BLOCK-----", "")
            .replace("-----BEGIN PGP PRIVATE KEY BLOCK-----", "")
            .replace("-----END PGP PRIVATE KEY BLOCK-----", "")
            .replace("\n", "")
            .trim()
    }
}
