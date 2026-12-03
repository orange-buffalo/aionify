package io.orangebuffalo.aionify.domain

import io.micronaut.core.bind.ArgumentBinder
import io.micronaut.core.convert.ArgumentConversionContext
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.bind.binders.TypedRequestArgumentBinder
import io.micronaut.security.utils.SecurityService
import jakarta.inject.Singleton
import java.util.Optional

/**
 * Binds the current authenticated user to method parameters of type [UserWithId].
 * This binder extracts the principal from the security context and resolves the
 * corresponding user from the database.
 *
 * Browser sessions, API keys and SSE tickets all supply the original account ID.
 */
@Singleton
class CurrentUserArgumentBinder(
    private val currentUserService: CurrentUserService,
    private val securityService: SecurityService,
) : TypedRequestArgumentBinder<UserWithId> {
    override fun argumentType(): Argument<UserWithId> = Argument.of(UserWithId::class.java)

    override fun bind(
        context: ArgumentConversionContext<UserWithId>,
        source: HttpRequest<*>,
    ): ArgumentBinder.BindingResult<UserWithId> {
        val authentication = securityService.authentication.orElse(null)

        val userWithId = currentUserService.resolveUser(authentication)
        return ArgumentBinder.BindingResult { Optional.of(userWithId) }
    }
}
