package io.orangebuffalo.aionify.auth

import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.client.sse.SseClient
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import io.orangebuffalo.aionify.TestDatabaseSupport
import io.orangebuffalo.aionify.TestTimeService
import io.orangebuffalo.aionify.domain.ActivationTokenService
import io.orangebuffalo.aionify.domain.SseTokenResponse
import io.orangebuffalo.aionify.domain.TimeLogEntry
import io.orangebuffalo.aionify.domain.TimeLogEntryEventService
import io.orangebuffalo.aionify.domain.TimeLogEntryEventType
import io.orangebuffalo.aionify.domain.User
import io.orangebuffalo.aionify.domain.UserRepository
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mindrot.jbcrypt.BCrypt
import reactor.core.publisher.Flux
import java.time.Instant
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@MicronautTest(transactional = false)
class BrowserSecurityTest {
    @Inject
    @field:Client("/")
    lateinit var sse: SseClient

    @Inject lateinit var events: TimeLogEntryEventService

    @Inject
    @field:Client("/")
    lateinit var http: HttpClient

    @Inject lateinit var db: TestDatabaseSupport

    @Inject lateinit var users: UserRepository

    @Inject lateinit var clock: TestTimeService

    @Inject lateinit var auth: AuthService

    @Inject lateinit var activation: ActivationTokenService

    private val password = "test-password-123"
    private lateinit var original: User

    @BeforeEach
    fun setup() {
        db.truncateAllTables()
        clock.setTime(Instant.parse("2026-04-01T00:00:00Z"))
        original =
            db.insert(
                User.create(
                    userName = "owner",
                    passwordHash = BCrypt.hashpw(password, BCrypt.gensalt()),
                    greeting = "Original",
                    isAdmin = true,
                    locale = Locale.US,
                ),
            )
    }

    private fun denied(
        request: HttpRequest<*>,
        status: HttpStatus = HttpStatus.UNAUTHORIZED,
    ): HttpClientResponseException {
        val failure = assertThrows(HttpClientResponseException::class.java) { http.toBlocking().exchange(request, String::class.java) }
        assertEquals(status, failure.status)
        return failure
    }

    private fun profile(token: String) = HttpRequest.GET<Any>("/api-ui/users/profile").bearerAuth(token)

    @Test
    fun `login backoff applies before password verification and expires`() {
        fun login(pw: String) = HttpRequest.POST("/api-ui/auth/login", mapOf("userName" to "owner", "password" to pw))
        repeat(5) { denied(login("wrong")) }
        val blocked = denied(login(password), HttpStatus.TOO_MANY_REQUESTS)
        assertEquals("900", blocked.response.headers["Retry-After"])
        assertTrue(
            blocked.response
                .getBody(String::class.java)
                .orElse("")
                .contains("RATE_LIMIT_EXCEEDED"),
        )
        clock.setTime(clock.now().plusSeconds(900))
        assertEquals(HttpStatus.OK, http.toBlocking().exchange(login(password), String::class.java).status)
    }

    @Test
    fun `address budget is shared across usernames and isolated across peers`() {
        val throttle = LoginThrottle(clock)
        repeat(30) { assertNotNull(throttle.reserve("attempt-$it", "client-1")) }
        assertEquals(null, throttle.reserve("fresh-account", "client-1"))
        assertNotNull(throttle.reserve("fresh-account", "client-2"))
    }

    @Test
    fun `only an explicitly trusted peer can supply the client IP`() {
        val request = HttpRequest.GET<Any>("/").header("X-Real-IP", "192.0.2.6")
        val peer = request.remoteAddress.address.hostAddress
        assertEquals(peer, ClientAddress("").of(request))
        assertEquals("192.0.2.6", ClientAddress(peer).of(request))
        assertEquals(peer, ClientAddress(peer).of(HttpRequest.GET<Any>("/").header("X-Real-IP", "invalid")))
    }

    @Test
    fun `changing admin role revokes remembered devices even if the role is later restored`() {
        val (response, cookie) = auth.login("owner", password, true, null)
        db.update(original.copy(isAdmin = false))
        db.update(original)
        denied(HttpRequest.GET<Any>("/api-ui/admin/users").bearerAuth(response.token))
        assertEquals(null, auth.autoLogin(cookie!!))
    }

    @Test
    fun `password change closes the UI event stream without disclosing subsequent events`() {
        val (login, cookie) = auth.login("owner", password, true, null)
        val ticket =
            http.toBlocking().retrieve(
                HttpRequest.POST("/api-ui/time-log-entries/sse-token", "").bearerAuth(login.token),
                SseTokenResponse::class.java,
            )
        val url = "/api-ui/time-log-entries/events?token=${ticket.token}"
        val opened = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val data = CopyOnWriteArrayList<String>()
        val stream =
            Flux
                .from(sse.eventStream(HttpRequest.GET<Any>(url), String::class.java))
                .doFinally { closed.countDown() }
                .subscribe { if (it.name == "heartbeat") opened.countDown() else data.add(it.data) }
        try {
            assertTrue(opened.await(5, TimeUnit.SECONDS))
            val change = mapOf("currentPassword" to password, "newPassword" to "new-password-123")
            http.toBlocking().exchange(HttpRequest.POST("/api-ui/auth/change-password", change).bearerAuth(login.token), String::class.java)
            db.inTransaction {
                val id = original.id!!
                events.emitEvent(
                    id,
                    TimeLogEntryEventType.ENTRY_STARTED,
                    TimeLogEntry(id = 1, ownerId = id, title = "private", startTime = clock.now()),
                )
            }
            assertTrue(closed.await(5, TimeUnit.SECONDS))
            assertTrue(data.isEmpty())
            assertEquals(null, auth.autoLogin(cookie!!))
            denied(profile(login.token))
            denied(HttpRequest.GET<Any>(url))
        } finally {
            stream.dispose()
        }
    }

    @Test
    fun `renaming preserves original identity and deleting revokes admin and refresh`() {
        val token = auth.authenticate("owner", password).token
        db.inTransaction { users.rename(original.id!!, "renamed") }
        db.insert(original.copy(id = null, isAdmin = false, greeting = "Replacement"))
        assertTrue(http.toBlocking().retrieve(profile(token)).contains("renamed"))
        db.inTransaction { users.deleteById(original.id!!) }
        denied(HttpRequest.GET<Any>("/api-ui/admin/users").bearerAuth(token))
        denied(HttpRequest.POST("/api-ui/auth/refresh", "").bearerAuth(token))
    }

    @Test
    fun `logout revokes only the presented session and refresh cannot extend its absolute lifetime`() {
        val (first, cookie) = auth.login("owner", password, true, null)
        val second = auth.authenticate("owner", password).token
        http.toBlocking().exchange(HttpRequest.POST("/api-ui/auth/logout", "").bearerAuth(first.token), String::class.java)
        denied(profile(first.token))
        assertEquals(null, auth.autoLogin(cookie!!))
        assertEquals(HttpStatus.OK, http.toBlocking().exchange(profile(second), String::class.java).status)
        clock.setTime(clock.now().plusSeconds(30L * 86400))
        denied(HttpRequest.POST("/api-ui/auth/refresh", "").bearerAuth(second))
    }

    @Test
    fun `exactly one reset commits and revokes all browser credentials`() {
        val (first, cookie) = auth.login("owner", password, true, null)
        val second = auth.authenticate("owner", password).token
        val token = db.inTransaction { activation.createToken(original.id!!).token }
        val passwords = listOf("new-password-one", "new-password-two")
        val results =
            Executors.newFixedThreadPool(2).use { pool ->
                pool.invokeAll(passwords.map { Callable { activation.setPasswordWithToken(token, it) } }).map { it.get() }
            }
        assertEquals(1, results.count { it })
        assertTrue(BCrypt.checkpw(passwords[results.indexOf(true)], users.findById(original.id!!).get().passwordHash))
        denied(profile(first.token))
        denied(profile(second))
        assertEquals(null, auth.autoLogin(cookie!!))
    }
}
