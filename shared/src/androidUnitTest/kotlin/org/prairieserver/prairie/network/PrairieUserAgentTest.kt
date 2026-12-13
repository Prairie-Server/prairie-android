package org.prairieserver.prairie.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.http.headersOf
import io.ktor.http.HttpStatusCode
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import org.prairieserver.prairie.network.api.createHostedDiagnosticsClient
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.test.runTest
import okhttp3.Headers.Companion.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals

class PrairieUserAgentTest {

    @Test
    fun formatsVersionBuildChannelAndDevice() {
        assertEquals(
            "Prairie-Android-TV/1.2.0 (build 14; release; Android 15; NVIDIA SHIELD Android TV)",
            PrairieUserAgent.format("Prairie-Android-TV", "1.2.0", "14", "release", "15", "NVIDIA SHIELD Android TV"),
        )
        assertEquals(
            "Prairie-Android/0.0.0 (dev; Android 14)",
            PrairieUserAgent.format("Prairie-Android", "0.0.0", null, "dev", "14", " "),
        )
    }

    // OkHttp throws on a header value outside printable ASCII, which would fail
    // every request from a device that reports such a model.
    @Test
    fun reducesDeviceAndVersionToALegalHeaderValue() {
        val agent = PrairieUserAgent.format("Prairie-Android", "1.2.0 beta/1", null, "dev", "16", "Xiaomi 小米 (Pro; 5G)\n")

        assertEquals("Prairie-Android/1.2.0beta1 (dev; Android 16; Xiaomi Pro 5G)", agent)
        headersOf(HttpHeaders.UserAgent, agent)
    }

    @Test
    fun ktorRequestsCarryTheAgentUnlessTheySetTheirOwn() = runTest {
        val sent = mutableListOf<String?>()
        val client = HttpClient(MockEngine { request ->
            sent += request.headers[HttpHeaders.UserAgent]
            respondOk()
        }) {
            install(PrairieUserAgentPlugin)
        }

        client.get("https://prairie.test/api")
        client.get("https://prairie.test/api") { header(HttpHeaders.UserAgent, "custom/1") }

        assertEquals<List<String?>>(listOf(PrairieUserAgent.value, "custom/1"), sent)
    }

    // The full agent follows the device-metadata rule: the user's server gets
    // it, and an address that has not proven it is that server does not.
    @Test
    fun authPluginSendsOnlyTheProductNameAwayFromTheServer() = runTest {
        PrairieUserAgent.installValue(FULL_AGENT)
        val tokenManager = TokenManagerImpl().apply {
            setServerUrl("https://prairie.test")
            saveTokens("access", "refresh", 3600)
        }
        val sent = mutableMapOf<String, String?>()
        val client = HttpClient(MockEngine { request ->
            sent[request.url.host + request.url.encodedPath] = request.headers[HttpHeaders.UserAgent]
            respondOk("{}")
        }) {
            install(PrairieUserAgentPlugin)
            install(PrairieAuthPlugin) { this.tokenManager = tokenManager }
        }

        client.get("https://prairie.test/api/v2/system/info")
        client.get("https://peer.test/api/v2/system/identity") { skipPrairieAuth() }
        client.get("https://elsewhere.test/poster.jpg")

        assertEquals<Map<String, String?>>(
            mapOf(
                "prairie.test/api/v2/system/info" to FULL_AGENT,
                "peer.test/api/v2/system/identity" to ANONYMOUS_USER_AGENT,
                "elsewhere.test/poster.jpg" to ANONYMOUS_USER_AGENT,
            ),
            sent,
        )
    }

    // Ktor follows redirects itself, so each hop goes through the auth
    // plugin's send checks rather than an OkHttp interceptor.
    @Test
    fun redirectAwayFromTheServerCarriesOnlyTheProductName() = runTest {
        PrairieUserAgent.installValue(FULL_AGENT)
        val tokenManager = TokenManagerImpl().apply {
            setServerUrl("https://prairie.test")
            saveTokens("access", "refresh", 3600)
        }
        val sent = mutableMapOf<String, String?>()
        val client = HttpClient(MockEngine { request ->
            sent[request.url.host + request.url.encodedPath] = request.headers[HttpHeaders.UserAgent]
            if (request.url.host == "prairie.test") {
                respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://elsewhere.test" + request.url.encodedPath))
            } else {
                respondOk("{}")
            }
        }) {
            install(PrairieUserAgentPlugin)
            install(PrairieAuthPlugin) { this.tokenManager = tokenManager }
        }

        client.get("https://prairie.test/api/v2/downloads/1/file")
        client.get("https://prairie.test/api/v2/system/identity") { skipPrairieAuth() }

        assertEquals<Map<String, String?>>(
            mapOf(
                "prairie.test/api/v2/downloads/1/file" to FULL_AGENT,
                "elsewhere.test/api/v2/downloads/1/file" to ANONYMOUS_USER_AGENT,
                "prairie.test/api/v2/system/identity" to FULL_AGENT,
                "elsewhere.test/api/v2/system/identity" to ANONYMOUS_USER_AGENT,
            ),
            sent,
        )
    }

    // Capability lookups run before upload consent is checked.
    @Test
    fun hostedDiagnosticsSendsOnlyTheProductName() = runTest {
        PrairieUserAgent.installValue(FULL_AGENT)
        var sent: String? = null
        val platform = HttpClient(MockEngine { request ->
            sent = request.headers[HttpHeaders.UserAgent]
            respondOk("{}")
        }) {
            install(PrairieUserAgentPlugin)
        }

        createHostedDiagnosticsClient("http://127.0.0.1", platform).get("/v1/capabilities")

        assertEquals(ANONYMOUS_USER_AGENT, sent)
    }

    private companion object {
        const val FULL_AGENT = "Prairie-Android/9.9.9 (build 42; release; Android 16; Test Device)"
    }
}
