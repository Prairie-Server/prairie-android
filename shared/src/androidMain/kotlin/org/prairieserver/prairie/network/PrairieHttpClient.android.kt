package org.prairieserver.prairie.network

import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import org.prairieserver.prairie.network.localroute.localRoute

/**
 * Android platform HttpClient using the OkHttp engine.
 *
 * Concurrency tuning and the shared connection pool live in [PrairieOkHttp]; the
 * dispatcher is built fresh per client because Ktor's OkHttp engine derives a
 * new `OkHttpClient` for each Ktor client (force-resetting the dispatcher in
 * the process), and per-client dispatchers keep API, diagnostics, and image
 * traffic from queueing behind each other.
 *
 * Every client can take the active server's local route
 * ([org.prairieserver.prairie.network.localroute.LocalRouteInterceptor]), and
 * sends the app's [PrairieUserAgent] in place of Ktor's `ktor-client`.
 */
actual fun createPlatformHttpClient(retryOnConnectionFailure: Boolean, http1Only: Boolean): HttpClient {
    return HttpClient(OkHttp) {
        engine {
            config {
                dispatcher(PrairieOkHttp.newDispatcher())
                // Four HTTP/2 streams could otherwise measure a single TCP connection.
                if (http1Only) protocols(listOf(okhttp3.Protocol.HTTP_1_1))
                else connectionPool(PrairieOkHttp.connectionPool)
                retryOnConnectionFailure(retryOnConnectionFailure)
                localRoute()
            }
        }
        install(PrairieUserAgentPlugin)
    }
}
