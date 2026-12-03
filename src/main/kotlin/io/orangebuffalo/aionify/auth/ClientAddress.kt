package io.orangebuffalo.aionify.auth

import io.micronaut.context.annotation.Value
import io.micronaut.http.HttpRequest
import io.netty.util.NetUtil
import jakarta.inject.Singleton
import java.net.InetAddress

@Singleton
class ClientAddress(
    @Value("\${aionify.auth.trusted-proxies:}") proxies: String,
) {
    private val trusted =
        proxies
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map {
                requireNotNull(literal(it)) { "Trusted proxies must be literal IP addresses" }
            }.toSet()

    fun of(request: HttpRequest<*>): String {
        val peer = request.remoteAddress.address.hostAddress
        if (peer !in trusted) return peer
        // The explicitly trusted edge must overwrite this header, never append or pass it through.
        return request.headers["X-Real-IP"]?.let(::literal) ?: peer
    }

    private fun literal(value: String): String? =
        NetUtil.createByteArrayFromIpAddressString(value)?.let { InetAddress.getByAddress(it).hostAddress }
}
