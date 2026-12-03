package io.orangebuffalo.aionify.domain

import io.micronaut.security.authentication.Authentication
import jakarta.inject.Singleton

/**
 * Service for resolving the current authenticated user from a Principal.
 */
@Singleton
class CurrentUserService(
    private val userRepository: UserRepository,
) {
    /**
     * Resolves the current user from the provided principal.
     *
     * @param principal The security principal, may be null
     * @return UserWithId containing the user and their ID
     * @throws UserNotAuthenticatedException if the principal or original account is missing
     */
    fun resolveUser(principal: Authentication?): UserWithId {
        val id = (principal?.attributes?.get("userId") as? Number)?.toLong() ?: throw UserNotAuthenticatedException()
        val user = userRepository.findById(id).orElseThrow { UserNotAuthenticatedException() }
        return UserWithId(user, id, principal.attributes["sid"] as? String)
    }
}
