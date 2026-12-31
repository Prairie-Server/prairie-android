package org.prairieserver.prairie.network.apiv2

import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import org.prairieserver.prairie.model.catalog.BrowseItem
import org.prairieserver.prairie.model.catalog.LeafItemUserData
import org.prairieserver.prairie.model.catalog.WatchDetail
import org.prairieserver.prairie.network.*

/** The most ids `getCatalogItemsBatch` takes in one request. */
internal const val CATALOG_ITEMS_BATCH_MAX = 100

@Serializable private data class CatalogItemsBatch(
    val items: List<BrowseItem>,
    @SerialName("missing_ids") val missingIds: List<String>,
)

/** Optional watch metadata; callers retain their original owner across local work. */
class WatchDetailV2Api(private val client: HttpClient, private val tokens: TokenManager, private val gate: ApiV2Gate) {
    suspend fun capture(): AuthScopeSnapshot? = tokens.captureProfileScope()
    suspend fun current(owner: AuthScopeSnapshot): Boolean = owner.stillOwns(tokens, OwnerPolicy.FULL)
    /** [fileId] names the file being played, so the server fills that version's on-demand markers. */
    suspend fun detail(id: String, owner: AuthScopeSnapshot, libraryId: Int? = null, fileId: Int? = null): ApiResult<WatchDetail> =
        ownedV2Call<JsonObject, WatchDetail>(gate, tokens, owner, OwnerPolicy.FULL, HttpStatusCode.OK, { scope ->
            client.get("/api/v2/watch/${id.encodeURLPathPart()}") {
                authScope(scope!!)
                requirePrairieAuth()
                libraryId?.let { parameter("library_id", it) }
                fileId?.let { parameter("file_id", it) }
            }
        }) { decodeWatchDetail(it, id) }

    /** Whether the server's batch cards carry resume progress; false from a server that predates it. */
    suspend fun batchCarriesProgress(owner: AuthScopeSnapshot): ApiResult<Boolean> =
        ownedV2Call<CatalogSearchCapabilitiesV2, Boolean>(gate, tokens, owner, OwnerPolicy.FULL, HttpStatusCode.OK, { scope ->
            client.get("/api/v2/catalog/search/capabilities") {
                authScope(scope!!)
                requirePrairieAuth()
            }
        }) { it.itemsBatchProgress }

    /**
     * Watch state for up to [CATALOG_ITEMS_BATCH_MAX] unique items, by id. An
     * item the server can't show, or whose card has no viewer state, is left
     * out. Only meaningful when [batchCarriesProgress].
     */
    suspend fun batchUserData(ids: List<String>, owner: AuthScopeSnapshot): ApiResult<Map<String, LeafItemUserData>> =
        ownedV2Call<CatalogItemsBatch, Map<String, LeafItemUserData>>(gate, tokens, owner, OwnerPolicy.FULL, HttpStatusCode.OK, { scope ->
            client.post("/api/v2/catalog/items/batch") {
                authScope(scope!!)
                requirePrairieAuth()
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { putJsonArray("ids") { ids.forEach { add(it) } } })
            }
        }) { body ->
            val answered = body.items.map { it.contentId } + body.missingIds
            require(answered.size == ids.size && answered.toSet() == ids.toSet()) { "The server returned incomplete batch cards." }
            body.items.mapNotNull { card ->
                val state = card.userState ?: return@mapNotNull null
                card.contentId to LeafItemUserData(
                    played = state.played,
                    isInProgress = (card.positionSeconds ?: 0.0) > 0,
                    positionSeconds = card.positionSeconds,
                    durationSeconds = card.durationSeconds,
                )
            }.toMap()
        }
}

/** Adapt only fields consumed by WatchDetail; do not change the legacy model wire contract. */
internal fun decodeWatchDetail(body: JsonObject, id: String): WatchDetail {
    val content = body["content_id"] as? JsonPrimitive
    check(content?.isString == true && content.content == id)
    fun numericId(value: JsonElement): JsonPrimitive {
        val text = value as? JsonPrimitive ?: error("Missing file identity")
        check(text.isString)
        return JsonPrimitive(checkedPositiveId(text.content))
    }
    fun adaptMarkers(row: MutableMap<String, JsonElement>) {
        for (key in listOf("intro", "credits", "recap", "preview")) {
            val marker = row[key]?.takeUnless { it is JsonNull }?.jsonObject ?: continue
            row[key] = buildJsonObject {
                put("start", marker.getValue("start_seconds"))
                put("end", marker.getValue("end_seconds"))
            }
        }
    }
    fun adaptOptionalId(row: MutableMap<String, JsonElement>, key: String) {
        val raw = row[key]?.takeUnless { it is JsonNull } ?: return
        val text = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (text != null && text.isBlank()) {
            row.remove(key)
        } else {
            row[key] = numericId(raw)
        }
    }
    fun adaptVersion(value: JsonElement): JsonObject {
        val row = value.jsonObject.toMutableMap()
        row["file_id"] = numericId(row.getValue("file_id"))
        val duration = row["duration_seconds"] as? JsonPrimitive ?: error("Missing duration")
        check(!duration.isString && duration.double.isFinite() && duration.double >= 0)
        row["duration"] = duration
        adaptMarkers(row)
        return JsonObject(row)
    }
    val versions = body["versions"] as? JsonArray ?: error("Missing versions")
    val adapted = body.toMutableMap()
    adapted["versions"] = JsonArray(versions.map(::adaptVersion))
    body["playback_variants"]?.takeUnless { it is JsonNull }?.jsonArray?.let { variants ->
        adapted["playback_variants"] = JsonArray(variants.map { variantEl ->
            val vRow = variantEl.jsonObject.toMutableMap()
            adaptOptionalId(vRow, "default_file_id")
            vRow["parts"]?.takeUnless { it is JsonNull }?.jsonArray?.let { parts ->
                vRow["parts"] = JsonArray(parts.map { partEl ->
                    val pRow = partEl.jsonObject.toMutableMap()
                    adaptOptionalId(pRow, "default_file_id")
                    pRow["versions"]?.takeUnless { it is JsonNull }?.jsonArray?.let { partVersions ->
                        pRow["versions"] = JsonArray(partVersions.map(::adaptVersion))
                    }
                    JsonObject(pRow)
                })
            }
            JsonObject(vRow)
        })
    }
    adaptMarkers(adapted)
    body["user_data"]?.takeUnless { it is JsonNull }?.jsonObject?.let { data ->
        val row = data.toMutableMap()
        row["last_file_id"]?.takeUnless { it is JsonNull }?.let { row["last_file_id"] = numericId(it) }
        adapted["user_data"] = JsonObject(row)
    }
    return PrairieJson.decodeFromJsonElement(JsonObject(adapted))
}
