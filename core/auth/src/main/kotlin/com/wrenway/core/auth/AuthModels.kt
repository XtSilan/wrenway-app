package com.wrenway.core.auth

import com.wrenway.core.model.User

data class AuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochSeconds: Long,
    val user: User? = null,
)

interface TokenStore {
    fun load(): AuthSession?
    fun save(session: AuthSession)
    fun clear()
}
