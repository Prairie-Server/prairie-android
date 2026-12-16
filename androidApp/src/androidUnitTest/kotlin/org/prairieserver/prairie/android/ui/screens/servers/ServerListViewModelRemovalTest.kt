package org.prairieserver.prairie.android.ui.screens.servers

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.prairieserver.prairie.android.auth.ActiveProfileReset
import org.prairieserver.prairie.android.push.PushRemoval
import org.prairieserver.prairie.common.profiles.ProfileLaunchPreferences
import org.prairieserver.prairie.model.profile.ActiveProfileStore
import org.prairieserver.prairie.model.server.ServerEntry
import org.prairieserver.prairie.network.ServerRegistry
import org.prairieserver.prairie.network.TokenManagerImpl
import org.prairieserver.prairie.network.api.AuthApi
import org.prairieserver.prairie.network.api.ProfileApi
import org.prairieserver.prairie.network.apiv2.ApiV2Gate
import org.prairieserver.prairie.repository.AuthRepository
import org.prairieserver.prairie.repository.ProfileRepository
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Removing a saved server removes it even when removing its push registration fails. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class ServerListViewModelRemovalTest {
    private val http = HttpClient(MockEngine { respond("", HttpStatusCode.NoContent) })
    private val removed = mutableListOf<String>()

    @AfterTest fun tearDown() = http.close()

    @Test
    fun `a push removal that fails still removes the server`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = viewModel(unregisterPush = { error("unreadable push records") })
        try {
            viewModel.onRemove("cabin")

            assertEquals(listOf("cabin"), removed)
        } finally {
            viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    private fun viewModel(unregisterPush: suspend (String) -> PushRemoval?): ServerListViewModel {
        val tokens = TokenManagerImpl()
        val profiles = ProfileRepository(ProfileApi(http, ApiV2Gate.Unrestricted), tokens)
        val launchPreferences = RuntimeEnvironment.getApplication().getSharedPreferences("launch", Context.MODE_PRIVATE)
        val servers = registry()
        return ServerListViewModel(
            serverRegistry = servers,
            tokenManager = tokens,
            authRepository = AuthRepository(AuthApi(http, ApiV2Gate.Unrestricted), tokens, servers),
            lanDiscovery = org.prairieserver.prairie.discovery.LanDiscovery(org.prairieserver.prairie.network.api.HealthApi(http)),
            activeProfileReset = ActiveProfileReset(
                profiles, idle(), ProfileLaunchPreferences(launchPreferences), idle(),
                ActiveProfileStore(profiles), idle(), idle(), idle(), idle(),
            ),
            unregisterPush = unregisterPush,
        )
    }

    /** "home" is active and "cabin" saved; records what is removed. */
    private fun registry(): ServerRegistry {
        val home = ServerEntry(id = "home", url = "https://home.example")
        val entries = MutableStateFlow(listOf(home, ServerEntry(id = "cabin", url = "https://cabin.example")))
        val active = MutableStateFlow<String?>(home.id)
        return Proxy.newProxyInstance(ServerRegistry::class.java.classLoader, arrayOf(ServerRegistry::class.java)) { _, method, args ->
            when (method.name) {
                "getEntries" -> entries
                "getActiveServerId" -> active
                "getActiveEntry" -> MutableStateFlow(home)
                // No signed-in accounts: removal has none to sign out first.
                "getAccounts" -> MutableStateFlow(emptyList<org.prairieserver.prairie.model.server.AccountEntry>())
                "getActiveAccountId" -> MutableStateFlow<String?>(null)
                "remove" -> {
                    removed += args[0] as String
                    Unit
                }
                else -> error("Unexpected ${method.name}")
            }
        } as ServerRegistry
    }

    /** Collaborators the removal of an inactive server never touches. */
    private inline fun <reified T> idle(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            if (Flow::class.java.isAssignableFrom(method.returnType)) emptyFlow<Any>() else Unit
        } as T
}
