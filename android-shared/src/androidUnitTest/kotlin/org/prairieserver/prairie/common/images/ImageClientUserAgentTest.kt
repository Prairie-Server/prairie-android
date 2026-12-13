package org.prairieserver.prairie.common.images

import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.prairieserver.prairie.network.ANONYMOUS_USER_AGENT
import org.prairieserver.prairie.network.PrairieOkHttp
import org.prairieserver.prairie.network.PrairieUserAgent
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ImageClientUserAgentTest {
    private val origin = MockWebServer()
    private val elsewhere = MockWebServer()

    @AfterTest
    fun tearDown() {
        origin.shutdown()
        elsewhere.shutdown()
    }

    // The full agent names the device, so an artwork redirect to another
    // origin carries only the product name.
    @Test
    fun crossOriginArtworkRedirectCarriesOnlyTheProductName() {
        PrairieUserAgent.install(product = "Prairie-Android", version = "9.9.9", build = "42", channel = "release")
        elsewhere.enqueue(MockResponse().setBody("image"))
        origin.enqueue(MockResponse().setResponseCode(302).setHeader("Location", elsewhere.url("/poster.jpg").toString()))

        PrairieOkHttp.imageClient.newCall(Request.Builder().url(origin.url("/artwork")).build()).execute().close()

        assertEquals(PrairieUserAgent.value, origin.takeRequest().getHeader("User-Agent"))
        assertEquals(ANONYMOUS_USER_AGENT, elsewhere.takeRequest().getHeader("User-Agent"))
    }
}
