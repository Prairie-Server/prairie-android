package org.prairieserver.prairie.common.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CleartextConsentStoreTest {

    @Test
    fun approvalPersistsOnlyNormalizedOriginDigest() = runTest {
        val file = Files.createTempDirectory("cleartext-consent").resolve("preferences.preferences_pb").toFile()
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val store = DataStoreCleartextConsentStore(dataStore)
        val supplied = "HTTP://User:secret@PRAIRIE.LAN:80/private?token=credential#fragment"

        store.approve(supplied)

        assertTrue(store.isApproved("http://prairie.lan/another-path"))
        val persisted = dataStore.data.first().asMap()
        assertEquals(1, persisted.size)
        val digests = persisted.values.single() as Set<*>
        assertEquals(1, digests.size)
        assertTrue((digests.single() as String).matches(Regex("[0-9a-f]{64}")))
        val serialized = persisted.toString()
        assertFalse(serialized.contains("prairie.lan", ignoreCase = true))
        assertFalse(serialized.contains("secret", ignoreCase = true))
        assertFalse(serialized.contains("token", ignoreCase = true))
        assertFalse(serialized.contains("credential", ignoreCase = true))
    }

    @Test
    fun approvalsAreSpecificToNormalizedSchemeHostAndPort() = runTest {
        val file = Files.createTempDirectory("cleartext-origin").resolve("preferences.preferences_pb").toFile()
        val store = DataStoreCleartextConsentStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { file },
        )

        store.approve("http://PRAIRIE.LAN:8090/path")

        assertTrue(store.isApproved("http://prairie.lan:8090/other"))
        assertFalse(store.isApproved("http://prairie.lan:8091"))
        assertFalse(store.isApproved("http://other.lan:8090"))
        assertFalse(store.isApproved("https://prairie.lan:8090"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun anApprovalDuringTheFirstReadOutlivesThatReadsOlderSnapshot() = runTest {
        // In memory, so the approval's write lands on the test scheduler.
        val saved = MutableStateFlow(emptyPreferences())
        val readTaken = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var firstRead = true
        // The first read takes its snapshot, then stalls until released.
        val stalling = object : DataStore<Preferences> {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
                transform(saved.value).also { saved.value = it }

            override val data: Flow<Preferences> = flow {
                val snapshot = saved.value
                if (firstRead) {
                    firstRead = false
                    readTaken.complete(Unit)
                    release.await()
                }
                emit(snapshot)
            }
        }
        val store = DataStoreCleartextConsentStore(stalling)

        val coldRead = async { store.isApproved("http://prairie.lan") }
        readTaken.await()
        val approval = launch { store.approve("http://prairie.lan") }
        advanceUntilIdle()
        release.complete(Unit)
        coldRead.await()
        approval.join()

        assertTrue(store.isApproved("http://prairie.lan"))
    }

    @Test
    fun normalizedOriginDropsCredentialsPathQueryFragmentAndDefaultPort() {
        assertEquals(
            "http://prairie.lan",
            cleartextOrigin("HTTP://user:password@PRAIRIE.LAN:80/path?q=token#fragment"),
        )
        assertEquals("http://prairie.lan:8090", cleartextOrigin("http://PRAIRIE.LAN:8090/path"))
    }
}
