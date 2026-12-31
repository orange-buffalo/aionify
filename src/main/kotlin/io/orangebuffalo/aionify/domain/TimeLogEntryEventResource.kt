package io.orangebuffalo.aionify.domain

import io.micronaut.core.annotation.Introspected
import io.micronaut.http.HttpRequest
import io.micronaut.http.MediaType
import io.micronaut.http.MutableHttpResponse
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Filter
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Post
import io.micronaut.http.filter.HttpServerFilter
import io.micronaut.http.filter.ServerFilterChain
import io.micronaut.http.sse.Event
import io.micronaut.security.annotation.Secured
import io.micronaut.security.rules.SecurityRule
import io.micronaut.serde.annotation.Serdeable
import io.orangebuffalo.aionify.auth.AuthenticationHelper
import io.orangebuffalo.aionify.auth.BrowserSessions
import io.swagger.v3.oas.annotations.Hidden
import jakarta.inject.Singleton
import org.reactivestreams.Publisher
import org.slf4j.LoggerFactory
import reactor.core.publisher.Flux
import reactor.core.scheduler.Schedulers

/**
 * Server-Sent Events (SSE) endpoint for real-time time log entry updates.
 * Allows authenticated users to subscribe to updates for their time log entries.
 *
 * Note: Since EventSource doesn't support custom headers, authentication is handled
 * via short-lived tokens that are generated on-demand and passed in query parameters.
 */
@Controller("/api-ui/time-log-entries")
@Secured(SecurityRule.IS_AUTHENTICATED)
@Hidden
class TimeLogEntryEventResource(
    private val eventService: TimeLogEntryEventService,
    private val sseTokenService: SseTokenService,
    private val sessions: BrowserSessions,
) {
    private val log = LoggerFactory.getLogger(TimeLogEntryEventResource::class.java)

    /**
     * Whether to send heartbeat events. Can be disabled for testing purposes.
     * Defaults to true for production use.
     */
    @Volatile
    var heartbeatEnabled: Boolean = true

    /**
     * Generates a short-lived token for SSE authentication.
     * The token expires after 30 seconds.
     */
    @Post("/sse-token")
    fun generateSseToken(currentUser: UserWithId): SseTokenResponse {
        val token = sseTokenService.generateToken(currentUser.id, currentUser.sessionId ?: throw UserNotAuthenticatedException())
        log.debug("Generated SSE token for user {}", currentUser.id)
        return SseTokenResponse(token)
    }

    /**
     * SSE endpoint that streams time log entry events to the authenticated user.
     * Keeps connection alive with periodic heartbeat events.
     *
     * Recheck the issuing session before delivering each change or heartbeat.
     */
    @Get(uri = "/events", produces = [MediaType.TEXT_EVENT_STREAM])
    @Secured(SecurityRule.IS_AUTHENTICATED)
    fun streamEvents(currentUser: UserWithId): Flux<Event<*>> {
        val userId = currentUser.id
        val sid = currentUser.sessionId ?: throw UserNotAuthenticatedException()
        log.debug("User {} subscribing to time log entry events", userId)

        val eventFlux =
            eventService
                .getEventFlux(userId)
                .map { change ->
                    Event.of(
                        TimeLogEntryEvent(
                            type = change.eventType,
                            entryId = requireNotNull(change.entry.id) { "Entry ID must not be null" },
                            title = change.entry.title,
                        ),
                    )
                }.doOnCancel {
                    log.debug("User {} unsubscribed from events", userId)
                    // Note: We don't cleanup here as user might have multiple tabs open
                }.doOnError { error ->
                    log.error("Error in event stream for user {}", userId, error)
                }

        val heartbeatFlux = if (heartbeatEnabled) SseHeartbeat.flux() else Flux.empty()

        // Merge event stream with heartbeat
        return Flux
            .merge<Event<*>>(eventFlux, heartbeatFlux)
            .publishOn(Schedulers.boundedElastic())
            .takeWhile { sessions.activeForEventDelivery(sid, userId, currentUser.user.isAdmin) }
    }
}

/**
 * Response containing a short-lived SSE token.
 */
@Serdeable
@Introspected
data class SseTokenResponse(
    val token: String,
)

/**
 * HTTP filter that validates short-lived SSE tokens from query parameters.
 * This is necessary because EventSource API doesn't support custom headers.
 *
 * Security Note: The short-lived tokens (30 second TTL) reduce security risks
 * compared to passing long-lived JWT tokens in URL query parameters.
 */
@Filter("/api-ui/time-log-entries/events")
@Singleton
class SseTokenFilter(
    private val sseTokenService: SseTokenService,
    private val userRepository: UserRepository,
    private val sessions: BrowserSessions,
) : HttpServerFilter,
    io.micronaut.core.order.Ordered {
    private val log = LoggerFactory.getLogger(SseTokenFilter::class.java)

    override fun getOrder(): Int = io.micronaut.core.order.Ordered.HIGHEST_PRECEDENCE + 1

    override fun doFilter(
        request: HttpRequest<*>,
        chain: ServerFilterChain,
    ): Publisher<MutableHttpResponse<*>> {
        // Check if token is provided in query parameter
        val tokenParam = request.parameters.get("token", String::class.java)

        return if (tokenParam.isPresent) {
            val token = tokenParam.get()
            val ticket = sseTokenService.validateToken(token)

            if (ticket != null) {
                val userId = ticket.userId
                // Token is valid - fetch user and create authentication
                val user = userRepository.findById(userId).orElse(null)

                if (user != null && sessions.active(ticket.sessionId, userId, user.isAdmin)) {
                    log.trace("SSE token validated for user {}", userId)
                    chain.proceed(AuthenticationHelper.setAuthentication(request, user, ticket.sessionId))
                } else {
                    log.debug("User {} not found for valid SSE token", userId)
                    chain.proceed(request)
                }
            } else {
                log.debug("Invalid or expired SSE token")
                chain.proceed(request)
            }
        } else {
            log.debug("No token found in query parameter for SSE request")
            chain.proceed(request)
        }
    }
}
