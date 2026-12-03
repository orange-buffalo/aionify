package io.orangebuffalo.aionify.api

import io.orangebuffalo.aionify.auth.AttemptWindow
import io.orangebuffalo.aionify.domain.TimeService
import jakarta.inject.Singleton
import java.time.Duration

@Singleton
class ApiRateLimitingService(
    clock: TimeService,
) {
    private val window = AttemptWindow(clock, 10, Duration.ofMinutes(10))

    fun reserve(ipAddress: String): Boolean = window.reserve(ipAddress) != null

    fun clearAttempts(ipAddress: String) = window.clear(ipAddress)

    fun clearAllAttempts() = window.clearAll()
}
