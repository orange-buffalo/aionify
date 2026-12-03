package io.orangebuffalo.aionify.domain

import io.orangebuffalo.aionify.auth.AttemptWindow
import jakarta.inject.Singleton
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat

@Singleton
class RateLimitingService(
    clock: TimeService,
) {
    private val clients = AttemptWindow(clock, 60, Duration.ofMinutes(15))
    private val tokens = AttemptWindow(clock, 5, Duration.ofMinutes(15))

    fun allow(
        client: String,
        token: String,
    ): Boolean {
        clients.reserve(client) ?: return false
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        return tokens.reserve(HexFormat.of().formatHex(digest)) != null
    }
}
