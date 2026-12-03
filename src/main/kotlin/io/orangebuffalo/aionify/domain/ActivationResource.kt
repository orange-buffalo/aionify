package io.orangebuffalo.aionify.domain

import io.micronaut.core.annotation.Introspected
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Post
import io.micronaut.security.annotation.Secured
import io.micronaut.security.rules.SecurityRule
import io.micronaut.serde.annotation.Serdeable
import io.orangebuffalo.aionify.auth.ClientAddress
import io.swagger.v3.oas.annotations.Hidden
import jakarta.transaction.Transactional
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@Controller("/api-ui/activation")
@Hidden
@Secured(SecurityRule.IS_ANONYMOUS)
@Transactional
open class ActivationResource(
    private val activationTokenService: ActivationTokenService,
    private val rateLimitingService: RateLimitingService,
    private val clientAddress: ClientAddress,
) {
    private val log = org.slf4j.LoggerFactory.getLogger(ActivationResource::class.java)

    @Post("/validate")
    open fun validateToken(
        @Valid @Body body: ValidateTokenRequest,
        request: HttpRequest<*>,
    ): HttpResponse<*> {
        val token = body.token

        // Check rate limiting
        if (!rateLimitingService.allow(clientAddress.of(request), token)) {
            return HttpResponse
                .status<ValidateTokenErrorResponse>(HttpStatus.TOO_MANY_REQUESTS)
                .body(
                    ValidateTokenErrorResponse(
                        error = "Too many validation attempts. Please try again later.",
                        errorCode = "RATE_LIMIT_EXCEEDED",
                    ),
                )
        }

        // Validate token
        val user = activationTokenService.validateToken(token)

        return if (user != null) {
            log.trace("Token validation successful for user: {}", user.userName)
            HttpResponse.ok(
                ValidateTokenResponse(
                    valid = true,
                    userName = user.userName,
                    greeting = user.greeting,
                ),
            )
        } else {
            log.debug("Token validation failed: invalid or expired token")
            HttpResponse.ok(
                ValidateTokenResponse(
                    valid = false,
                    userName = null,
                    greeting = null,
                ),
            )
        }
    }

    @Post("/set-password")
    open fun setPassword(
        @Valid @Body request: SetPasswordRequest,
        httpRequest: HttpRequest<*>,
    ): HttpResponse<*> {
        // Check rate limiting
        if (!rateLimitingService.allow(clientAddress.of(httpRequest), request.token)) {
            return HttpResponse
                .status<SetPasswordErrorResponse>(HttpStatus.TOO_MANY_REQUESTS)
                .body(
                    SetPasswordErrorResponse(
                        error = "Too many attempts. Please try again later.",
                        errorCode = "RATE_LIMIT_EXCEEDED",
                    ),
                )
        }

        // Set password
        val success = activationTokenService.setPasswordWithToken(request.token, request.password)

        return if (success) {
            log.trace("Set password endpoint returned success")
            HttpResponse.ok(SetPasswordSuccessResponse("Password set successfully"))
        } else {
            log.debug("Set password failed: invalid or expired token")
            HttpResponse.badRequest(
                SetPasswordErrorResponse(
                    error = "Invalid or expired token",
                    errorCode = "INVALID_TOKEN",
                ),
            )
        }
    }
}

@Serdeable
@Introspected
data class ValidateTokenRequest(
    @field:NotBlank @field:Size(max = 255) val token: String,
)

@Serdeable
@Introspected
data class ValidateTokenResponse(
    val valid: Boolean,
    val userName: String?,
    val greeting: String?,
)

@Serdeable
@Introspected
data class ValidateTokenErrorResponse(
    val error: String,
    val errorCode: String,
)

@Serdeable
@Introspected
data class SetPasswordRequest(
    @field:NotBlank(message = "Token is required")
    @field:Size(max = 255)
    val token: String,
    @field:NotBlank(message = "Password cannot be empty")
    @field:Size(min = 12, max = 50, message = "Password must contain 12 to 50 characters")
    val password: String,
)

@Serdeable
@Introspected
data class SetPasswordSuccessResponse(
    val message: String,
)

@Serdeable
@Introspected
data class SetPasswordErrorResponse(
    val error: String,
    val errorCode: String,
)
