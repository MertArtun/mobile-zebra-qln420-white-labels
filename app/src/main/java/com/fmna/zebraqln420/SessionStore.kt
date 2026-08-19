package com.fmna.zebraqln420

import android.content.Context

data class UserSession(
    val token: String,
    val email: String,
    val name: String,
    val role: String,
    val expiration: String
)

class SessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("fmna_mobile_session", Context.MODE_PRIVATE)

    fun save(session: UserSession) {
        preferences.edit()
            .putString("token", session.token)
            .putString("email", session.email)
            .putString("name", session.name)
            .putString("role", session.role)
            .putString("expiration", session.expiration)
            .apply()
    }

    fun load(): UserSession? {
        val token = preferences.getString("token", null)?.takeIf { it.isNotBlank() } ?: return null
        return UserSession(
            token = token,
            email = preferences.getString("email", "").orEmpty(),
            name = preferences.getString("name", "").orEmpty(),
            role = preferences.getString("role", "staff").orEmpty(),
            expiration = preferences.getString("expiration", "").orEmpty()
        )
    }

    fun clear() = preferences.edit().clear().apply()
}
