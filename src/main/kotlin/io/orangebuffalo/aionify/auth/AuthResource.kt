package io.orangebuffalo.aionify.auth

import io.micronaut.context.annotation.Property
import io.micronaut.core.annotation.Introspected
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Post
import io.micronaut.http.cookie.Cookie
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import io.micronaut.security.annotation.Secured
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.rules.SecurityRule
import io.micronaut.serde.annotation.Serdeable
import io.orangebuffalo.aionify.domain.UserWithId
import io.swagger.v3.oas.annotations.Hidden
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.security.Principal
import java.time.Duration

@Controller("/api-ui/auth")
@ExecuteOn(TaskExecutors.BLOCKING)
@Hidden
open class AuthResource(
    private val authService: AuthService,
    private val sessions: BrowserSessions,
    private val loginThrottle: LoginThrottle,
    private val clientAddress: ClientAddress,
    private val rememberMeService: RememberMeService,
    @Property(name = "aionify.auth.remember-me.cookie-name", defaultValue = "aionify_remember_me")
    private val rememberMeCookieName: String,
    @Property(name = "aionify.auth.remember-me.expiration-days", defaultValue = "30")
    private val rememberMeExpirationDays: Int,
    @Property(name = "aionify.auth.remember-me.secure", defaultValue = "true")
    private val rememberMeSecure: Boolean,
) {
    private val log = org.slf4j.LoggerFactory.getLogger(AuthResource::class.java)

    @Post("/login")
    @Secured(SecurityRule.IS_ANONYMOUS)
    open fun login(
        @Valid @Body request: LoginRequest,
        httpRequest: HttpRequest<*>,
    ): HttpResponse<*> {
        val success =
            loginThrottle.reserve(request.userName, clientAddress.of(httpRequest))
                ?: return HttpResponse
                    .status<LoginErrorResponse>(io.micronaut.http.HttpStatus.TOO_MANY_REQUESTS)
                    .header("Retry-After", "900")
                    .body(LoginErrorResponse("Too many attempts. Please try again later.", "RATE_LIMIT_EXCEEDED"))
        return try {
            val (response, token) =
                authService.login(
                    request.userName,
                    request.password,
                    request.rememberMe,
                    httpRequest.headers["User-Agent"],
                )
            success()
            log.trace("Login endpoint returned success for user: {}", request.userName)

            var httpResponse = HttpResponse.ok(response)

            // Handle remember me
            if (token != null) {
                val cookie =
                    Cookie
                        .of(rememberMeCookieName, token)
                        .httpOnly(true)
                        .secure(rememberMeSecure)
                        .sameSite(io.micronaut.http.cookie.SameSite.Strict)
                        .maxAge(Duration.ofDays(rememberMeExpirationDays.toLong()))
                        .path("/")

                httpResponse = httpResponse.cookie(cookie)
                log.debug("Set remember me cookie for user: {}", request.userName)
            }

            httpResponse
        } catch (e: AuthenticationException) {
            log.trace("Login endpoint returned unauthorized for user: {}", request.userName)
            HttpResponse
                .unauthorized<LoginErrorResponse>()
                .body(LoginErrorResponse(e.message ?: "Authentication failed"))
        }
    }

    @Post("/logout")
    @Secured(SecurityRule.IS_ANONYMOUS)
    open fun logout(
        httpRequest: HttpRequest<*>,
        principal: Principal?,
    ): HttpResponse<*> {
        // Clear remember me cookie if present
        val rememberMeCookie = httpRequest.cookies.get(rememberMeCookieName)
        ((principal as? Authentication)?.attributes?.get("sid") as? String)?.let(sessions::revoke)
        var httpResponse = HttpResponse.ok(mapOf("message" to "Logged out"))

        if (rememberMeCookie != null) {
            rememberMeService.invalidateToken(rememberMeCookie.value)

            // Clear the cookie
            val clearCookie =
                Cookie
                    .of(rememberMeCookieName, "")
                    .httpOnly(true)
                    .secure(rememberMeSecure)
                    .sameSite(io.micronaut.http.cookie.SameSite.Strict)
                    .maxAge(Duration.ZERO)
                    .path("/")

            httpResponse = httpResponse.cookie(clearCookie)
            log.debug("Cleared remember me cookie for user: {}", principal?.name)
        }

        return httpResponse
    }

    @Post("/auto-login")
    @Secured(SecurityRule.IS_ANONYMOUS)
    open fun autoLogin(httpRequest: HttpRequest<*>): HttpResponse<*> {
        // Check for remember me cookie
        val rememberMeCookie = httpRequest.cookies.get(rememberMeCookieName)
        if (rememberMeCookie == null) {
            log.trace("Auto-login: no remember me cookie found")
            return HttpResponse
                .unauthorized<LoginErrorResponse>()
                .body(LoginErrorResponse("No remember me cookie"))
        }

        // Validate the remember me token
        val token = rememberMeCookie.value
        val response = authService.autoLogin(token)

        if (response == null) {
            log.debug("Auto-login: invalid or expired remember me token")
            return HttpResponse
                .unauthorized<LoginErrorResponse>()
                .body(LoginErrorResponse("Invalid or expired remember me token"))
        }

        // Generate a JWT token for the user
        log.info("Auto-login successful for user ID: {}", response.userId)
        return HttpResponse.ok(response)
    }

    @Post("/change-password")
    @Secured(SecurityRule.IS_AUTHENTICATED)
    open fun changePassword(
        @Valid @Body request: ChangePasswordRequest,
        current: UserWithId,
    ): HttpResponse<*> {
        val userName = current.user.userName

        return try {
            authService.changePassword(current, request.currentPassword, request.newPassword)
            log.trace("Change password endpoint returned success for user: {}", userName)
            HttpResponse.ok(ChangePasswordSuccessResponse("Password changed successfully"))
        } catch (e: AuthenticationException) {
            val errorCode =
                when (e.message) {
                    "Current password is incorrect" -> "CURRENT_PASSWORD_INCORRECT"
                    else -> "UNKNOWN_ERROR"
                }
            log.trace("Change password endpoint returned error for user: {}, errorCode: {}", userName, errorCode)
            HttpResponse.badRequest(ChangePasswordErrorResponse(e.message ?: "Failed to change password", errorCode))
        }
    }

    @Post("/refresh")
    @Secured(SecurityRule.IS_AUTHENTICATED)
    open fun refresh(current: UserWithId): HttpResponse<*> {
        val userName = current.user.userName

        return try {
            val response = authService.refreshToken(current)
            log.trace("Token refresh endpoint returned success for user: {}", userName)
            HttpResponse.ok(response)
        } catch (e: AuthenticationException) {
            log.debug("Token refresh failed for user: {}", userName, e)
            HttpResponse
                .unauthorized<RefreshTokenErrorResponse>()
                .body(RefreshTokenErrorResponse(e.message ?: "Token refresh failed", "TOKEN_REFRESH_FAILED"))
        }
    }
}

@Serdeable
@Introspected
data class LoginRequest(
    @field:Size(max = 255)
    val userName: String,
    val password: String,
    val rememberMe: Boolean = false,
)

@Serdeable
@Introspected
data class LoginResponse(
    val token: String,
    val userName: String,
    val greeting: String,
    val admin: Boolean,
    val languageCode: String,
    val userId: Long,
)

@Serdeable
@Introspected
data class LoginErrorResponse(
    val error: String,
    val errorCode: String = "INVALID_CREDENTIALS",
)

@Serdeable
@Introspected
data class ChangePasswordRequest(
    @field:NotBlank(message = "Current password cannot be empty")
    val currentPassword: String,
    @field:NotBlank(message = "New password cannot be empty")
    @field:Size(min = 12, max = 50, message = "Password must contain 12 to 50 characters")
    val newPassword: String,
)

@Serdeable
@Introspected
data class ChangePasswordSuccessResponse(
    val message: String,
)

@Serdeable
@Introspected
data class ChangePasswordErrorResponse(
    val error: String,
    val errorCode: String,
)

@Serdeable
@Introspected
data class RefreshTokenResponse(
    val token: String,
)

@Serdeable
@Introspected
data class RefreshTokenErrorResponse(
    val error: String,
    val errorCode: String,
)
