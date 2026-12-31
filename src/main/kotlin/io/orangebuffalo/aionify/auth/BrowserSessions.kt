package io.orangebuffalo.aionify.auth

import io.micronaut.context.annotation.Property
import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.data.annotation.Query
import io.micronaut.data.connection.ConnectionDefinition
import io.micronaut.data.connection.annotation.Connectable
import io.micronaut.data.jdbc.annotation.JdbcRepository
import io.micronaut.data.model.query.builder.sql.Dialect
import io.micronaut.data.repository.CrudRepository
import io.micronaut.http.HttpRequest
import io.micronaut.security.token.Claims
import io.micronaut.security.token.jwt.validator.GenericJwtClaimsValidator
import io.orangebuffalo.aionify.domain.TimeService
import jakarta.inject.Singleton
import java.time.Instant
import java.util.UUID

@MappedEntity("browser_session")
data class BrowserSession(
    @field:Id val id: String,
    val userId: Long,
    val expiresAt: Instant,
)

@JdbcRepository(dialect = Dialect.POSTGRES)
interface BrowserSessionRepository : CrudRepository<BrowserSession, String> {
    @Query(
        """SELECT EXISTS (SELECT 1 FROM browser_session s JOIN app_user u ON s.user_id = u.id
        WHERE s.id = :id AND s.user_id = :userId AND s.expires_at > :now AND u.is_admin = :admin)""",
    )
    fun isAuthorized(
        id: String,
        userId: Long,
        admin: Boolean,
        now: Instant,
    ): Boolean

    fun deleteByUserId(userId: Long): Long

    fun deleteByExpiresAtLessThanEquals(now: Instant): Long
}

@Singleton
open class BrowserSessions(
    private val repository: BrowserSessionRepository,
    private val clock: TimeService,
    @Property(name = "aionify.auth.remember-me.expiration-days", defaultValue = "30") private val maxDays: Long,
) {
    fun create(userId: Long): String {
        val now = clock.now()
        repository.deleteByExpiresAtLessThanEquals(now)
        return repository.save(BrowserSession(UUID.randomUUID().toString(), userId, now.plusSeconds(maxDays * 86400))).id
    }

    fun active(
        id: String,
        userId: Long,
        admin: Boolean,
    ): Boolean = repository.isAuthorized(id, userId, admin, clock.now())

    // An SSE worker can inherit the event publisher's connection after its transaction has ended.
    @Connectable(propagation = ConnectionDefinition.Propagation.REQUIRES_NEW, readOnly = true)
    open fun activeForEventDelivery(
        id: String,
        userId: Long,
        admin: Boolean,
    ): Boolean = active(id, userId, admin)

    fun revoke(id: String) = repository.deleteById(id)

    fun revokeAll(userId: Long) = repository.deleteByUserId(userId)
}

/** Applied by Micronaut to every JWT, before @Secured role checks. Missing pre-upgrade session claims fail closed. */
@Singleton
class SessionClaimsValidator(
    private val sessions: BrowserSessions,
) : GenericJwtClaimsValidator<HttpRequest<*>> {
    override fun validate(
        claims: Claims,
        request: HttpRequest<*>?,
    ): Boolean {
        val sid = claims.get("sid") as? String ?: return false
        val uid = (claims.get("userId") as? Number)?.toLong() ?: return false
        val roles = claims.get("roles") as? Collection<*> ?: return false
        return sessions.active(sid, uid, "admin" in roles)
    }
}
