package org.prairieserver.prairie.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.prairieserver.prairie.model.catalog.LeafItemUserData
import org.prairieserver.prairie.network.ApiResult
import org.prairieserver.prairie.network.AuthScopeSnapshot
import org.prairieserver.prairie.network.apiv2.CATALOG_ITEMS_BATCH_MAX

private const val SINGLE_READS_AT_ONCE = 4

/** Statuses of a server, or a proxy in front of it, that doesn't have the route. */
private val ROUTE_MISSING = setOf(404, 405, 501)

/**
 * [owner]'s watch state for each of [ids]. An id whose state could not be read
 * is absent, which is not the same as unwatched: callers keep what they had.
 *
 * Reads whole batches when the server says its batch cards carry progress.
 * Any other server gets one read per item, because its cards can't tell a
 * started item from an untouched one.
 */
suspend fun CatalogRepository.loadItemUserData(ids: List<String>, owner: AuthScopeSnapshot): Map<String, LeafItemUserData> {
    val wanted = ids.filter { it.isNotBlank() }.distinct()
    if (wanted.isEmpty()) return emptyMap()
    when (val batched = batchCarriesProgress(owner)) {
        is ApiResult.Success -> if (!batched.data) return readOneByOne(wanted, owner)
        is ApiResult.Error -> return readOneByOne(wanted, owner)
        is ApiResult.NetworkError -> return emptyMap()
    }
    val found = mutableMapOf<String, LeafItemUserData>()
    for (chunk in wanted.chunked(CATALOG_ITEMS_BATCH_MAX)) {
        when (val result = batchUserData(chunk, owner)) {
            is ApiResult.Success -> found += result.data
            is ApiResult.Error -> if (result.code in ROUTE_MISSING) found += readOneByOne(chunk, owner)
            is ApiResult.NetworkError -> Unit
        }
    }
    return found
}

private suspend fun CatalogRepository.readOneByOne(ids: List<String>, owner: AuthScopeSnapshot): Map<String, LeafItemUserData> {
    val limit = Semaphore(SINGLE_READS_AT_ONCE)
    return coroutineScope {
        ids.map { id ->
            async {
                limit.withPermit {
                    (getWatchDetail(id, owner) as? ApiResult.Success)?.let { id to (it.data.userData ?: LeafItemUserData()) }
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }
}
