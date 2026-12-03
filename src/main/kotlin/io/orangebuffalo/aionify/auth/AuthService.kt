package io.orangebuffalo.aionify.auth

import io.orangebuffalo.aionify.domain.User
import io.orangebuffalo.aionify.domain.UserRepository
import io.orangebuffalo.aionify.domain.UserWithId
import jakarta.inject.Singleton
import jakarta.transaction.Transactional
import org.mindrot.jbcrypt.BCrypt

@Singleton
open class AuthService(
    private val users: UserRepository,
    private val jwt: JwtTokenService,
    private val sessions: BrowserSessions,
    private val rememberMe: RememberMeService,
) {
    private val dummyHash = BCrypt.hashpw("unused", BCrypt.gensalt())

    @Transactional
    open fun login(
        userName: String,
        password: String,
        remember: Boolean,
        agent: String?,
    ): Pair<LoginResponse, String?> {
        // Serialize credential verification and issuance with password replacement.
        val user = users.lockForLogin(userName).orElse(null)
        if (!BCrypt.checkpw(password, user?.passwordHash ?: dummyHash) || user == null) {
            throw AuthenticationException("Invalid username or password")
        }
        val id = requireNotNull(user.id)
        val sid = sessions.create(id)
        val cookie = if (remember) rememberMe.generateToken(id, agent, sid).first else null
        return response(user, sid) to cookie
    }

    fun authenticate(
        userName: String,
        password: String,
    ): LoginResponse = login(userName, password, false, null).first

    @Transactional
    open fun changePassword(
        current: UserWithId,
        currentPassword: String,
        newPassword: String,
    ) {
        if (!BCrypt.checkpw(currentPassword, current.user.passwordHash)) throw AuthenticationException("Current password is incorrect")
        if (users.replacePassword(current.id, current.user.passwordHash, BCrypt.hashpw(newPassword, BCrypt.gensalt())) != 1) {
            throw AuthenticationException("Current password is incorrect")
        }
        sessions.revokeAll(current.id)
    }

    fun refreshToken(current: UserWithId): RefreshTokenResponse {
        val sid = current.sessionId ?: throw AuthenticationException("Invalid session")
        if (!sessions.active(sid, current.id, current.user.isAdmin)) throw AuthenticationException("Invalid session")
        return RefreshTokenResponse(response(current.user, sid).token)
    }

    fun autoLogin(cookie: String): LoginResponse? {
        val credential = rememberMe.credential(cookie) ?: return null
        val sid = credential.sessionId
        val user = users.findById(credential.userId).orElse(null) ?: return null
        if (!sessions.active(sid, credential.userId, user.isAdmin)) return null
        return response(user, sid)
    }

    private fun response(
        user: User,
        sid: String,
    ): LoginResponse {
        val id = requireNotNull(user.id)
        return LoginResponse(
            jwt.generateToken(user.userName, id, user.isAdmin, user.greeting, sid),
            user.userName,
            user.greeting,
            user.isAdmin,
            user.languageCode,
            id,
        )
    }
}
