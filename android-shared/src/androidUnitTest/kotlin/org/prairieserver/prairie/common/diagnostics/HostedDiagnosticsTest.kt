package org.prairieserver.prairie.common.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.prairieserver.prairie.network.AndroidServerRegistry
import org.prairieserver.prairie.network.DefaultIdentityTransitionBarrier
import org.prairieserver.prairie.network.EncryptedTokenManagerImpl
import org.prairieserver.prairie.network.api.HostedDiagnosticsApi
import org.prairieserver.prairie.network.api.HostedDiagnosticsApiResult
import org.prairieserver.prairie.network.api.HostedDiagnosticsCapabilities
import org.prairieserver.prairie.network.api.HostedDiagnosticsCreateReportRequest
import org.prairieserver.prairie.network.api.HostedDiagnosticsCreateReportResponse
import org.prairieserver.prairie.network.api.HostedDiagnosticsInstallationRequest
import org.prairieserver.prairie.network.api.HostedDiagnosticsInstallationResponse
import org.prairieserver.prairie.network.api.HostedDiagnosticsReportStatusResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class HostedDiagnosticsTest {
    @Test
    fun cachedCapabilitiesMustIncludeHostedSchemaV1() = runTest {
        val v2Only = HostedDiagnosticsCapabilities(
            status = org.prairieserver.prairie.network.api.HostedDiagnosticsAvailability.AVAILABLE,
            collectorId = HOSTED_DIAGNOSTICS_COLLECTOR_ID,
            acceptedSchemaVersions = listOf(2),
            maxBundleBytes = 10L * 1_024 * 1_024,
            maxManifestBytes = 64L * 1_024,
            retentionDays = HOSTED_DIAGNOSTICS_RETENTION_DAYS,
            consentNoticeVersion = 1,
        )
        val repository = HostedDiagnosticsCapabilitiesRepository(
            store = InMemoryCapabilitiesStore(v2Only),
            api = RecordingOfflineHostedApi(),
        )

        assertEquals(listOf(1), repository.local().acceptedSchemaVersions)
    }

    @Test
    fun cachedResolutionDoesNotContactCollectorButLiveCaptureFailsClosedOffline() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("hosted-offline-${System.nanoTime()}", Context.MODE_PRIVATE)
        val transitions = DefaultIdentityTransitionBarrier()
        val registry = AndroidServerRegistry(prefs, transitions)
        val serverId = registry.addOrUpdate("https://private-prairie.example")
        registry.addOrUpdate("https://saved-private-prairie.example:9443")
        registry.switchTo(serverId)
        val tokens = EncryptedTokenManagerImpl(prefs, registry, transitions)
        tokens.replaceAccountSession(serverId = serverId, accessToken = "source-access", refreshToken = "source-refresh", expiresIn = 3_600)
        tokens.setProfileId("adult-profile")
        val offlineApi = RecordingOfflineHostedApi()
        val capabilities = HostedDiagnosticsCapabilitiesRepository(
            store = InMemoryCapabilitiesStore(),
            api = offlineApi,
        )
        var accountId = "account-a"
        val bindingOwners = InMemoryBindingOwnerStore()
        var child: Boolean? = false
        val resolver = HostedDiagnosticsIdentityResolver(
            tokenManager = tokens,
            identityTransitions = transitions,
            registry = registry,
            accountProvider = DiagnosticsAccountProvider { accountId },
            profileProvider = DiagnosticsProfileProvider { child },
            capabilities = capabilities,
            bindingOwners = bindingOwners,
        )

        tokens.setProfileId(null)
        assertNull(resolver.resolve(true))
        assertNull(resolver.resolveForUpload(true))
        tokens.setProfileId("adult-profile")
        child = true
        assertEquals(false, resolver.resolve(true)?.profileEligible)
        child = null
        assertNull(resolver.resolve(true))
        child = false
        val resolved = resolver.resolve(requirePersistentCapture = true)

        assertEquals(0, offlineApi.calls, "capture path must not contact the public collector")
        assertEquals(DiagnosticsDestinationKind.HOSTED, resolved?.destinationKind)
        assertEquals(HOSTED_DIAGNOSTICS_COLLECTOR_ID, resolved?.binding?.serverInstanceId)
        assertEquals(null, resolved?.profileId, "hosted manifest attribution must remain empty")
        assertEquals("adult-profile", resolved?.sourceProfileId, "source profile is local gate state only")
        assertTrue(resolved?.profileEligible == true)
        assertTrue(1 in resolved.orThrow().acceptedSchemaVersions)
        assertEquals(30, resolved.retentionDays)
        assertNull(resolver.resolveForCapture(requirePersistentCapture = true))
        assertEquals(1, offlineApi.calls, "live capture must attest the public collector")

        val redactionTokens = DestinationAwareDiagnosticsRedactionTokenProvider(tokens, registry) {
            listOf("installation-token", "fallback-installation-token")
        }
        val hostedTokens = redactionTokens.tokens(DiagnosticsDestinationKind.HOSTED)
        assertTrue("https://private-prairie.example" in hostedTokens)
        assertTrue("private-prairie.example" in hostedTokens)
        assertTrue("https://saved-private-prairie.example:9443" in hostedTokens)
        assertTrue("saved-private-prairie.example" in hostedTokens)
        assertTrue(serverId in hostedTokens)
        assertTrue("adult-profile" in hostedTokens)
        assertTrue("installation-token" in hostedTokens)
        assertTrue("fallback-installation-token" in hostedTokens)
        val selfHostedTokens = redactionTokens.tokens(DiagnosticsDestinationKind.SELF_HOSTED)
        assertFalse("https://private-prairie.example" in selfHostedTokens)
        assertFalse(serverId in selfHostedTokens)
        assertFalse("adult-profile" in selfHostedTokens)

        tokens.saveTokens("other-account-access", "other-account-refresh", 3_600)
        val rotatedCredential = resolver.resolve(requirePersistentCapture = true)
        assertEquals(
            resolved.binding.accountUserId,
            rotatedCredential?.binding?.accountUserId,
            "token rotation must not change the hosted binding",
        )
        accountId = "account-b"
        val otherAccount = resolver.resolveForUpload(requirePersistentCapture = true)
        assertNotEquals(resolved.binding.accountUserId, otherAccount?.binding?.accountUserId)
        assertEquals(1, offlineApi.calls, "account isolation must not add collector calls")
    }

    @Test
    fun installationCredentialsRoundTripThroughDedicatedSecureStoreAbstraction() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("hosted-credentials-${System.nanoTime()}", Context.MODE_PRIVATE)
        val store: HostedDiagnosticsCredentialStore = EncryptedPreferencesHostedDiagnosticsCredentialStore(prefs)
        val credentials = HostedDiagnosticsCredentials("service-installation", "service-token")

        assertNull(store.load())
        store.save(credentials)
        assertEquals(credentials, store.load())
        val fallback = HostedDiagnosticsCredentials("fallback-installation", "fallback-token")
        store.saveFallback(fallback)
        assertEquals(listOf(fallback), store.loadFallbacks())
        assertFalse(prefs.contains("access_token"))
        assertFalse(prefs.contains("refresh_token"))
        assertFalse(prefs.contains("profile_token"))
        store.clear()
        assertNull(store.load())
    }

    private class InMemoryCapabilitiesStore(
        private var value: HostedDiagnosticsCapabilities? = null,
    ) : HostedDiagnosticsCapabilitiesStore {
        override suspend fun load(): HostedDiagnosticsCapabilities? = value
        override suspend fun save(capabilities: HostedDiagnosticsCapabilities) {
            value = capabilities
        }
    }

    private class InMemoryBindingOwnerStore : HostedDiagnosticsBindingOwnerStore {
        private val owners = mutableMapOf<String, String>()
        override suspend fun load(localServerId: String): String? = owners[localServerId]
        override suspend fun save(localServerId: String, owner: String) {
            owners[localServerId] = owner
        }
    }

    private class RecordingOfflineHostedApi : HostedDiagnosticsApi {
        var calls: Int = 0
        private fun <T> offline(): HostedDiagnosticsApiResult<T> {
            calls += 1
            return HostedDiagnosticsApiResult.NetworkError(IllegalStateException("offline"))
        }

        override suspend fun capabilities() = offline<HostedDiagnosticsCapabilities>()
        override suspend fun createInstallation(request: HostedDiagnosticsInstallationRequest) =
            offline<HostedDiagnosticsInstallationResponse>()
        override suspend fun createReport(
            installationToken: String,
            request: HostedDiagnosticsCreateReportRequest,
        ) = offline<HostedDiagnosticsCreateReportResponse>()
        override suspend fun uploadBundle(
            installationToken: String,
            reportId: String,
            uploadToken: String,
            bundle: ByteArray,
        ) = offline<HostedDiagnosticsReportStatusResponse>()
        override suspend fun reportStatus(
            installationToken: String,
            reportId: String,
        ) = offline<HostedDiagnosticsReportStatusResponse>()
        override suspend fun deleteReport(
            installationToken: String,
            reportId: String,
        ) = offline<Unit>()
    }
}

private fun DiagnosticsCaptureContext?.orThrow(): DiagnosticsCaptureContext = checkNotNull(this)
