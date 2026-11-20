package com.example.shiftsync

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal class Accounts(context: Context) {
    private val preferences = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    fun load(): List<User> {
        val rows = JSONArray(preferences.getString("users", "[]") ?: "[]")
        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            User(row.getString("id"), row.getString("name"), row.getString("password"),
                Role.valueOf(row.getString("role")), row.getInt("rate"))
        }
    }

    fun save(users: List<User>) {
        val rows = JSONArray()
        users.forEach { user ->
            rows.put(JSONObject().put("id", user.id).put("name", user.name)
                .put("password", user.password).put("role", user.role.name).put("rate", user.hourlyRate))
        }
        preferences.edit().putString("users", rows.toString()).apply()
    }
}

internal fun hashPassword(password: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" +
        Base64.encodeToString(derivePassword(password, salt), Base64.NO_WRAP)
}

internal fun passwordMatches(password: String, stored: String): Boolean {
    if (':' !in stored) return password == stored // Built-in demo accounts.
    val salt = Base64.decode(stored.substringBefore(':'), Base64.NO_WRAP)
    val expected = Base64.decode(stored.substringAfter(':'), Base64.NO_WRAP)
    return MessageDigest.isEqual(expected, derivePassword(password, salt))
}

private fun derivePassword(password: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, 600_000, 256)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}
