package io.orangebuffalo.aionify.auth

import io.orangebuffalo.aionify.domain.TimeService
import jakarta.inject.Singleton
import java.time.Duration

@Singleton
class LoginThrottle(
    clock: TimeService,
) {
    private val accounts = AttemptWindow(clock, 5, Duration.ofMinutes(15))
    private val addresses = AttemptWindow(clock, 30, Duration.ofMinutes(15))

    fun reserve(
        account: String,
        address: String,
    ): (() -> Unit)? {
        val refundAddress = addresses.reserve(address) ?: return null
        val refundAccount = accounts.reserve(account) ?: return null
        return {
            refundAddress()
            refundAccount()
        }
    }
}
