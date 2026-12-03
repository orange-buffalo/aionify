package io.orangebuffalo.aionify.auth

import io.micronaut.http.HttpRequest
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.filters.AuthenticationFetcher
import io.orangebuffalo.aionify.domain.User
import jakarta.inject.Singleton
import reactor.core.publisher.Mono

/** Supplies the scoped principal established by the API or SSE credential filter. */
@Singleton
class AuthenticationHelper : AuthenticationFetcher<HttpRequest<*>> {
    override fun fetchAuthentication(request: HttpRequest<*>): Mono<Authentication> =
        Mono.justOrEmpty(request.getAttribute(ATTRIBUTE, Authentication::class.java))

    companion object {
        private const val ATTRIBUTE = "aionify.verifiedCredential"

        fun setAuthentication(
            request: HttpRequest<*>,
            user: User,
            sessionId: String? = null,
        ): HttpRequest<*> {
            val attributes = mutableMapOf<String, Any>("userId" to requireNotNull(user.id))
            if (sessionId != null) attributes["sid"] = sessionId
            val role = if (sessionId == null) "integration" else "event-stream"
            return request.setAttribute(ATTRIBUTE, Authentication.build(user.userName, listOf(role), attributes))
        }
    }
}
