package org.prairieserver.prairie.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpResponseData
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.*
import org.prairieserver.prairie.model.catalog.LeafItemUserData
import org.prairieserver.prairie.network.*
import org.prairieserver.prairie.network.api.CatalogApi
import org.prairieserver.prairie.network.apiv2.*
import kotlin.test.*

class ItemUserDataReadsTest {
    private val owner = AuthScopeSnapshot("server", "profile", "https://example.invalid", null)
    private val tokens = object : TokenManager by TokenManagerImpl() {
        override suspend fun snapshotCurrentScope() = owner
    }

    private val batches = mutableListOf<List<String>>()
    private val singles = mutableListOf<String>()

    /** What the capability read answers; null drops the connection. */
    private var capabilities: Pair<HttpStatusCode, String>? = HttpStatusCode.OK to capabilityBody(""","items_batch_progress":true""")
    private var batch: MockRequestHandleScope.(List<String>) -> HttpResponseData = { ids -> reply(cards(ids)) }
    private var watch: MockRequestHandleScope.(String) -> HttpResponseData = { id -> reply(watchBody(id)) }

    private fun capabilityBody(extra: String = "") = """{"revision":"r","state":"ready","provider":"postgres"$extra}"""
    private fun card(id: String, extra: String = "", played: Boolean = false) =
        """{"content_id":"$id","type":"episode","title":"$id","user_state":{"played":$played}$extra}"""
    private fun cards(ids: List<String>) = """{"items":[${ids.joinToString(",") { card(it) }}],"missing_ids":[]}"""
    private fun watchBody(id: String, extra: String = "") = """{"content_id":"$id","type":"episode","title":"$id","versions":[]$extra}"""
    private fun MockRequestHandleScope.reply(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private suspend fun load(ids: List<String>): Map<String, LeafItemUserData> {
        val client = HttpClient(MockEngine { request ->
            assertEquals(owner, request.attributes[AuthScopeAttributeKey])
            val path = request.url.encodedPath
            when {
                path == "/api/v2/catalog/search/capabilities" -> {
                    val (status, body) = capabilities ?: throw IOException("offline")
                    reply(body, status)
                }
                path == "/api/v2/catalog/items/batch" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    val sent = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                        .getValue("ids").jsonArray.map { it.jsonPrimitive.content }
                    batches += sent
                    batch(sent)
                }
                path.startsWith("/api/v2/watch/") -> path.removePrefix("/api/v2/watch/").let { singles += it; watch(it) }
                else -> error("unexpected $path")
            }
        }) { install(ContentNegotiation) { json(PrairieJson) } }
        return try {
            CatalogRepository(CatalogApi(client, watchDetail = WatchDetailV2Api(client, tokens, ApiV2Gate.Unrestricted)))
                .loadItemUserData(ids, owner)
        } finally {
            client.close()
        }
    }

    @Test
    fun batchCardsTellWatchedStartedAndUntouchedApart() = runTest {
        batch = {
            reply("""{"items":[${card("watched", played = true)},${card("started", ""","position_seconds":600,"duration_seconds":2700""")},${card("untouched")}],"missing_ids":[]}""")
        }
        val data = load(listOf("watched", "started", "untouched"))
        assertTrue(data.getValue("watched").played)
        assertEquals(LeafItemUserData(isInProgress = true, positionSeconds = 600.0, durationSeconds = 2700.0), data["started"])
        assertEquals(LeafItemUserData(isInProgress = false), data["untouched"])
        assertEquals(1, batches.size)
        assertEquals(emptyList(), singles)
    }

    @Test
    fun moreThanOneBatchIsSplitAtTheServerLimit() = runTest {
        val ids = (1..250).map { "e$it" }
        assertEquals(ids.toSet(), load(ids + "e1" + "").keys)
        assertEquals(listOf(100, 100, 50), batches.map { it.size })
        assertEquals(ids, batches.flatten())
        assertEquals(emptyList(), singles)
    }

    @Test
    fun olderServerIsReadPerItemSoAStartedEpisodeIsNotTakenForUnwatched() = runTest {
        capabilities = HttpStatusCode.OK to capabilityBody()
        watch = { id -> reply(watchBody(id, if (id == "started") ""","user_data":{"played":false,"position_seconds":600}""" else "")) }
        val data = load(listOf("started", "untouched"))
        assertEquals(600.0, data.getValue("started").positionSeconds)
        assertEquals(LeafItemUserData(), data["untouched"])
        assertEquals(emptyList(), batches, "cards without progress must not be read")
        assertEquals(setOf("started", "untouched"), singles.toSet())
    }

    @Test
    fun serverWithoutTheCapabilityOrTheRouteIsReadPerItem() = runTest {
        capabilities = HttpStatusCode.NotFound to "{}"
        assertEquals(setOf("a"), load(listOf("a")).keys)
        assertEquals(emptyList(), batches)

        capabilities = HttpStatusCode.OK to capabilityBody(""","items_batch_progress":true""")
        for (status in listOf(HttpStatusCode.NotFound, HttpStatusCode.MethodNotAllowed, HttpStatusCode.NotImplemented)) {
            singles.clear()
            batch = { reply("{}", status) }
            assertEquals(setOf("a"), load(listOf("a")).keys)
            assertEquals(listOf("a"), singles)
        }
    }

    @Test
    fun unknownStateIsAbsentRatherThanUnwatched() = runTest {
        batch = { reply("""{"items":[${card("known")},{"content_id":"stateless","type":"episode","title":"x"}],"missing_ids":["gone"]}""") }
        assertEquals(setOf("known"), load(listOf("known", "stateless", "gone")).keys)

        batch = { reply("""{"items":[${card("known")}],"missing_ids":[]}""") }
        assertEquals(emptyMap(), load(listOf("known", "dropped")), "a batch that doesn't account for every id is not trusted")
        assertEquals(emptyList(), singles)
    }

    @Test
    fun failedBatchLosesOnlyItsOwnItems() = runTest {
        val ids = (1..150).map { "e$it" }
        batch = { sent -> if ("e1" in sent) reply("{}", HttpStatusCode.InternalServerError) else reply(cards(sent)) }
        assertEquals(ids.drop(100).toSet(), load(ids).keys)
        assertEquals(emptyList(), singles)
    }

    @Test
    fun offlineReadsNothingFurther() = runTest {
        capabilities = null
        assertEquals(emptyMap(), load(listOf("a", "b")))
        assertEquals(emptyList(), batches)
        assertEquals(emptyList(), singles)
    }
}
