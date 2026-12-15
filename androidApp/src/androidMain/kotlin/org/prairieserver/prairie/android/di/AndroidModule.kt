@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package org.prairieserver.prairie.android.di

import org.prairieserver.prairie.android.ui.metadata.ManagementViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import org.prairieserver.prairie.model.profile.ActiveProfileStore
import org.prairieserver.prairie.common.downloads.DownloadEnqueuer
import org.prairieserver.prairie.common.downloads.DownloadSubscriptionEvaluatorFactory
import org.prairieserver.prairie.common.downloads.DownloadSubscriptionWorker
import org.prairieserver.prairie.common.downloads.OfflineMediaResolver
import org.prairieserver.prairie.common.downloads.DownloadStorage
import org.prairieserver.prairie.common.downloads.DownloadWorker
import org.prairieserver.prairie.common.cast.PrairieCastNsdBrowser
import org.prairieserver.prairie.common.pairing.PairingDeviceId
import org.prairieserver.prairie.common.pairing.CompanionDeviceLoginApprover
import org.prairieserver.prairie.common.pairing.CompanionPairingCoordinator
import org.prairieserver.prairie.common.discovery.LanServerDiscovery
import org.prairieserver.prairie.common.discovery.LanServerProbe
import org.prairieserver.prairie.common.discovery.NsdLanServiceBrowser
import org.prairieserver.prairie.common.pairing.CompanionPairingNsdBrowser
import org.prairieserver.prairie.common.pairing.CompanionPairingServerStore
import org.prairieserver.prairie.common.pairing.CompanionPairingTransportFactory
import org.prairieserver.prairie.common.pairing.RegistryCompanionPairingServerStore
import org.prairieserver.prairie.common.pairing.RepositoryCompanionDeviceLoginApprover
import org.prairieserver.prairie.common.pairing.CompanionPairingTransports
import org.prairieserver.prairie.common.player.AudioCapabilityManager
import org.prairieserver.prairie.common.player.AudioTrackManager
import org.prairieserver.prairie.common.player.AndroidSubtitlePresentation
import org.prairieserver.prairie.common.player.PlaybackCapabilityDetector
import org.prairieserver.prairie.common.player.PlaybackSessionManager
import org.prairieserver.prairie.common.player.audio.PassthroughSuppressionScope
import org.prairieserver.prairie.common.di.AUDIOBOOK_PLAYBACK_SESSION_MANAGER_QUALIFIER
import org.prairieserver.prairie.common.di.AUDIOBOOK_PLAYBACK_SESSION_LIFECYCLE_QUALIFIER
import org.prairieserver.prairie.common.player.SubtitleManager
import org.prairieserver.prairie.common.player.cast.CastPlaybackPreparer
import org.prairieserver.prairie.common.player.backend.VideoPlaybackBackendFactory
import org.prairieserver.prairie.common.player.video.VideoPlaybackSessionCoordinator
import org.prairieserver.prairie.common.player.video.VideoPlaybackStarter
import org.prairieserver.prairie.android.BuildConfig
import org.prairieserver.prairie.common.network.AndroidDeviceMetadataProvider
import org.prairieserver.prairie.common.network.PrairieClientBuildIdentity
import org.prairieserver.prairie.common.network.CleartextConsentStore
import org.prairieserver.prairie.common.network.DataStoreCleartextConsentStore
import org.prairieserver.prairie.common.settings.AndroidServerSettingsCache
import android.content.SharedPreferences
import org.prairieserver.prairie.network.AndroidServerRegistry
import org.prairieserver.prairie.network.EncryptedTokenManagerImpl
import org.prairieserver.prairie.network.ServerRegistry
import org.prairieserver.prairie.network.TokenManager
import org.prairieserver.prairie.network.CleartextOriginConsent
import org.prairieserver.prairie.network.createSecureSharedPrefs
import org.prairieserver.prairie.android.push.AndroidPushRegistrar
import org.prairieserver.prairie.android.push.AndroidPushTokenProvider
import org.prairieserver.prairie.android.push.FirebaseAndroidPushTokenProvider
import org.prairieserver.prairie.android.push.PushMessageHandler
import org.prairieserver.prairie.android.push.PushNotificationPresenter
import org.prairieserver.prairie.android.ui.screens.browse.BrowseViewModel
import org.prairieserver.prairie.android.ui.screens.collections.CollectionDetailViewModel
import org.prairieserver.prairie.android.ui.screens.collections.LibraryCollectionsViewModel
import org.prairieserver.prairie.viewmodel.CalendarViewModel
import org.prairieserver.prairie.viewmodel.CollectionsViewModel
import org.prairieserver.prairie.android.ui.screens.detail.ItemDetailViewModel
import org.prairieserver.prairie.android.ui.screens.people.PersonDetailViewModel
import org.prairieserver.prairie.android.ui.screens.auth.LoginViewModel
import org.prairieserver.prairie.android.ui.screens.auth.ServerSetupViewModel
import org.prairieserver.prairie.android.ui.screens.auth.SetupViewModel
import org.prairieserver.prairie.android.ui.screens.auth.InviteClaimViewModel
import org.prairieserver.prairie.android.ui.screens.auth.SignupViewModel
import org.prairieserver.prairie.android.ui.screens.onboarding.OnboardingTourViewModel
import org.prairieserver.prairie.android.ui.screens.MainHeaderViewModel
import org.prairieserver.prairie.viewmodel.DevicePairingViewModel
import org.prairieserver.prairie.android.ui.screens.profiles.CreateProfileViewModel
import org.prairieserver.prairie.android.ui.screens.profiles.EditProfileViewModel
import org.prairieserver.prairie.android.ui.screens.profiles.ProfileSelectionViewModel
import org.prairieserver.prairie.android.ui.screens.servers.ServerListViewModel
import org.prairieserver.prairie.android.ui.screens.downloads.DownloadsViewModel
import org.prairieserver.prairie.viewmodel.HomeViewModel
import org.prairieserver.prairie.viewmodel.PasswordChangeViewModel
import org.prairieserver.prairie.android.ui.screens.libraries.LibrariesViewModel
import org.prairieserver.prairie.viewmodel.FavoritesViewModel
import org.prairieserver.prairie.viewmodel.HistoryViewModel
import org.prairieserver.prairie.viewmodel.MyRequestsViewModel
import org.prairieserver.prairie.viewmodel.RequestDiscoverRowViewModel
import org.prairieserver.prairie.viewmodel.RecommendationsViewModel
import org.prairieserver.prairie.viewmodel.RequestDetailViewModel
import org.prairieserver.prairie.viewmodel.RequestSearchViewModel
import org.prairieserver.prairie.viewmodel.RequestsViewModel
import org.prairieserver.prairie.viewmodel.LiveTvViewModel
import org.prairieserver.prairie.viewmodel.LiveTvPlayerViewModel
import org.prairieserver.prairie.viewmodel.WatchlistViewModel
import org.prairieserver.prairie.android.ui.screens.player.MobileVideoPlaybackStarter
import org.prairieserver.prairie.android.ui.screens.player.PlayerViewModel
import org.prairieserver.prairie.android.ui.screens.search.SearchViewModel
import org.prairieserver.prairie.android.ui.screens.settings.SettingsViewModel
import org.prairieserver.prairie.android.ui.screens.settings.diagnostics.DiagnosticsViewModel
import org.prairieserver.prairie.android.cast.EncryptedPrefsPrairieCastRokuStore
import org.prairieserver.prairie.android.cast.SharedPrefsPrairieCastLastTargetStore
import org.prairieserver.prairie.android.cast.PrairieCastController
import org.prairieserver.prairie.android.cast.PrairieCastLastTargetStore
import org.prairieserver.prairie.android.cast.PrairieCastSessionManager
import org.prairieserver.prairie.android.cast.PrairieCastState
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.worker
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Android-specific Koin module.
 *
 * Provides player infrastructure (ExoPlayer factory, session manager, managers)
 * and all Android ViewModels. Player components are singletons; ViewModels use
 * the viewModel DSL for proper lifecycle integration.
 */
val androidModule = module {
    single<CleartextConsentStore> { DataStoreCleartextConsentStore(androidContext()) }
    single<CleartextOriginConsent> { get<CleartextConsentStore>() }
    // Single encrypted prefs handle shared between the server registry and the
    // token manager — opening it twice means two MasterKey lookups + decryption
    // passes on cold start.
    single<SharedPreferences> { createSecureSharedPrefs(androidContext()) }

    // External sign-in (OIDC): the one native flow the phone may have in
    // flight. Its own scope, so redeeming a code outlives the activity that
    // received the redirect.
    single<org.prairieserver.prairie.android.auth.PendingNativeSignInStore> {
        org.prairieserver.prairie.android.auth.SharedPrefsPendingNativeSignInStore(get())
    }
    single {
        org.prairieserver.prairie.android.auth.NativeSignInCoordinator(
            store = get(),
            completer = org.prairieserver.prairie.android.auth.RepositoryNativeSignInCompleter(get(), get(), get()),
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO),
            accountChoices = org.prairieserver.prairie.android.auth.SharedPrefsAccountChoiceStore(get()),
        )
    }

    // Multi-server registry. Loaded synchronously in init so MainActivity's
    // `runBlocking { resolveStartDestination() }` reads consistent state.
    single<ServerRegistry> { AndroidServerRegistry(get(), get()) }

    // Persistent (EncryptedSharedPreferences-backed) replacement for the
    // commonMain in-memory TokenManager. Koin 3.1+ replaces same-key bindings
    // when the redefining module is loaded after the original — sharedModules()
    // is registered first in PrairieApplication, so this wins.
    single { EncryptedTokenManagerImpl(get(), get(), get()) }
    single<TokenManager> { get<EncryptedTokenManagerImpl>() }
    single<org.prairieserver.prairie.network.DurableLoginAuthorityProvider> { get<EncryptedTokenManagerImpl>() }
    single<org.prairieserver.prairie.repository.port.MembershipPort> {
        org.prairieserver.prairie.common.data.sync.RoomMembershipPort(
            get<org.prairieserver.prairie.common.data.db.PrairieDatabase>(),
            get(), get(), get(), get(), get(),
        )
    }
    single { org.prairieserver.prairie.android.ui.screens.onboarding.OnboardingTourLocalCache(androidContext()) }

    // Offline-first Room store (Track B). Bound after sharedModules() so the
    // commonMain PersonalDataRepository's `getOrNull<UserItemStatePort>()` picks
    // up the Room-backed port and writes optimistic projection + outbox rows.
    single { org.prairieserver.prairie.common.data.db.PrairieDatabase.build(androidContext()) }
    single<org.prairieserver.prairie.common.data.sync.OutboxSyncScheduler> {
        val appContext = androidContext().applicationContext
        org.prairieserver.prairie.common.data.sync.OutboxSyncScheduler {
            org.prairieserver.prairie.common.data.sync.SyncWorker.enqueue(appContext)
        }
    }
    single<org.prairieserver.prairie.repository.port.UserItemStatePort> {
        val tokenManager: TokenManager = get()
        org.prairieserver.prairie.common.data.repository.RoomUserItemStateRepository(
            db = get(), ebookAuthorities = get(), identityTransitions = get(),
            snapshotProvider = { tokenManager.snapshotCurrentScope() },
            // Drain is requested only when a write is left pending (resolve RETRIABLE).
            syncScheduler = get(),
        )
    }
    single<org.prairieserver.prairie.repository.ArtworkLayout> {
        val resources = androidContext().resources
        val scope = this
        org.prairieserver.prairie.android.ui.util.PhoneArtworkLayout(
            screen = {
                org.prairieserver.prairie.android.ui.util.PhoneArtworkLayout.Screen(
                    resources.configuration.screenWidthDp,
                    resources.configuration.screenHeightDp,
                    resources.displayMetrics.density,
                )
            },
            // The saved card size, seeded from its local cache before the
            // first reads (startup's Home warm-up runs before the UI loads it).
            posterScale = {
                val cards = scope.get<org.prairieserver.prairie.common.settings.CardPresentationStore>()
                cards.seedFromCache()
                cards.state.value.presentation.posterSize.posterScale
            },
        )
    }
    single<org.prairieserver.prairie.repository.port.HomeCachePort> {
        val tokenManager: TokenManager = get()
        org.prairieserver.prairie.common.data.repository.RoomHomeCacheRepository(
            db = get(),
            snapshotProvider = { tokenManager.snapshotCurrentScope() },
            identityTransitions = get(),
            artwork = get(),
        )
    }
    single<org.prairieserver.prairie.repository.port.CatalogCachePort> {
        val tokenManager: TokenManager = get()
        org.prairieserver.prairie.common.data.repository.RoomCatalogCacheRepository(
            db = get(),
            snapshotProvider = { tokenManager.snapshotCurrentScope() },
            identityTransitions = get(),
            artwork = get(),
        )
    }
    single<org.prairieserver.prairie.repository.port.DownloadDeletionPort> {
        org.prairieserver.prairie.common.data.repository.RoomDownloadDeletionStore(db = get(), authorities = get(), devices = get(), identityTransitions = get())
    }
    single<org.prairieserver.prairie.repository.port.RevokedDownloadCleanupPort> {
        org.prairieserver.prairie.common.downloads.RevokedDownloadCleanup(androidContext(), get(), get())
    }
    single<org.prairieserver.prairie.repository.DownloadSubscriptionRepository> {
        org.prairieserver.prairie.common.data.repository.RoomDownloadSubscriptionRepository(db = get())
    }
    single {
        val tokenManager: TokenManager = get()
        org.prairieserver.prairie.common.data.sync.SyncEngine(
            db = get(),
            personalDataApi = get(),
            memberships = get(),
            ebookReaderApi = get(), ebookAuthorities = get(),
            snapshotProvider = { tokenManager.snapshotCurrentScope() },
        )
    }

    // App-wide services
    single<AndroidServerSettingsCache> { AndroidServerSettingsCache(androidContext()) }
    // The one place the phone app's BuildConfig crosses into android-shared:
    // every collaborator that reports client identity (headers, playback
    // context, diagnostics) resolves this rather than deriving its own answer.
    single { PrairieClientBuildIdentity(BuildConfig.BUILD_NUMBER, BuildConfig.RELEASE_CHANNEL) }
    // Settings → Experimental → Watch Party: on by default only in debug builds.
    single {
        org.prairieserver.prairie.common.watchparty.WatchPartyExperiment(
            prefs = androidContext().getSharedPreferences(
                org.prairieserver.prairie.common.watchparty.WatchPartyExperiment.PREFS_NAME,
                android.content.Context.MODE_PRIVATE,
            ),
            defaultEnabled = BuildConfig.DEBUG,
            onDisabled = { get<org.prairieserver.prairie.watchtogether.RoomSession>().depart() },
        )
    }
    single<org.prairieserver.prairie.model.feature.WatchPartyExposure> {
        get<org.prairieserver.prairie.common.watchparty.WatchPartyExperiment>()
    }
    single<org.prairieserver.prairie.network.DeviceMetadataProvider> {
        AndroidDeviceMetadataProvider(
            androidContext(),
            platform = "android",
            buildIdentity = get(),
        )
    }
    single { PrairieCastNsdBrowser(androidContext()) }
    single { CompanionPairingNsdBrowser(androidContext()) }
    // Prairie servers on the local network, for server setup. One per screen visit.
    single { LanServerProbe() }
    factory {
        val probe = get<LanServerProbe>()
        LanServerDiscovery(
            browser = NsdLanServiceBrowser(androidContext()),
            probeIdentity = probe::identity,
            fetchName = probe::name,
        )
    }
    // Saved servers with their accounts; each account approves with its own credentials.
    single<CompanionPairingServerStore> { RegistryCompanionPairingServerStore(get(), get(), identityTransitions = get()) }
    single<CompanionDeviceLoginApprover> {
        val authRepository = get<org.prairieserver.prairie.repository.AuthRepository>()
        // The nearby approval card names the account approving signs the TV in as.
        RepositoryCompanionDeviceLoginApprover(get(), get(), accountNameOf = { scope -> accountNameOn(authRepository, scope) })
    }
    // TLS-PSK to Apple TV and Android TV, plain TCP to a Roku.
    single<CompanionPairingTransportFactory> { CompanionPairingTransports }
    single {
        CompanionPairingCoordinator(
            serverStore = get(),
            deviceLoginApprover = get(),
            transportFactory = get(),
            // serverIdentity + endpoints in pushServer, and st=login matching.
            identitySource = org.prairieserver.prairie.common.pairing.RegistryCompanionServerIdentitySource(
                registry = get(),
                identities = get(),
                identityApi = get(),
                identityTransitions = get(),
            ),
        )
    }
    single<PrairieCastLastTargetStore> { SharedPrefsPrairieCastLastTargetStore(androidContext()) }
    single {
        val activeProfiles = get<ActiveProfileStore>()
        PrairieCastController(
            browser = get(),
            serverRegistry = get(),
            tokenManager = get(),
            deviceLoginApi = get(),
            catalogRepository = get(),
            lastTargetStore = get(),
            deviceNameProvider = {
                android.os.Build.MODEL?.trim()?.ifBlank { null } ?: "Android Phone"
            },
            deviceIdProvider = { PairingDeviceId.stable(androidContext()) },
            profileNameProvider = { profileId ->
                activeProfiles.activeProfile.value?.takeIf { it.id == profileId }?.name
            },
            serverIdentities = get(),
            // Roku pairing keys live in the encrypted preferences.
            rokuStore = EncryptedPrefsPrairieCastRokuStore(get()),
        )
    }
    single<AndroidPushTokenProvider> { FirebaseAndroidPushTokenProvider(androidContext()) }
    single {
        AndroidPushRegistrar(
            tokenProvider = get(),
            repository = get(),
            deviceIdProvider = { PairingDeviceId.stable(androidContext()) },
            authorities = get(),
            store = org.prairieserver.prairie.android.push.FilePushInstallationStore(androidContext()),
        )
    }
    single {
        PushNotificationPresenter(
            context = androidContext(),
            notificationsRepository = get(),
            tokenManager = get(),
            targets = org.prairieserver.prairie.android.push.PushTargetResolver(
                installations = { get<AndroidPushRegistrar>().installations() },
                authorities = get(),
                registry = get(),
                entriesWithIdentity = { serverId, candidates ->
                    get<org.prairieserver.prairie.repository.ServerIdentityRepository>().entriesFor(serverId, candidates)
                },
            ),
            registry = get(),
        )
    }
    single { PushMessageHandler(presenter = get()) }

    // Player infrastructure
    single {
        SubtitleManager(
            libassBridge = get(),
            presentation = AndroidSubtitlePresentation.Phone,
        )
    }
    single { AudioTrackManager() }
    single {
        VideoPlaybackBackendFactory(
            playerFactory = get(),
            audioTrackManager = get(),
            subtitleManager = get(),
        )
    }
    single { AudioCapabilityManager(androidContext()) }
    single { PlaybackCapabilityDetector(androidContext(), get(), get(), get()) }
    single(AUDIOBOOK_PLAYBACK_SESSION_MANAGER_QUALIFIER) {
        PlaybackSessionManager(
            playbackRepository = get(),
            tokenManager = get(),
            networkEvidenceProvider = get(),
            passthroughSuppression = PassthroughSuppressionScope.None,
        )
    }
    // Google Cast (Chromecast) — phone only. The session manager owns the Cast
    // SDK lifecycle; the preparer opens the separate Tier-2 cast-capability
    // playback session so the raw phone stream is never cast.
    single { PrairieCastSessionManager(androidContext()) }
    single {
        // No network evidence: the phone's measured throughput describes its
        // own link, not the receiver's, so cast starts carry no estimate.
        CastPlaybackPreparer(
            context = androidContext(),
            playbackRepository = get(),
            tokenManager = get(),
        )
    }
    factory<VideoPlaybackStarter>(named("mobileVideoPlaybackStarter")) {
        MobileVideoPlaybackStarter(
            catalogRepository = get(),
            playbackSessionManager = get(),
            profileRepository = get(),
            capabilityDetector = get(),
            playerSettingsStore = get(),
            sessionLifecycle = get(),
            reachabilityMonitor = get(),
            userItemStatePort = get(),
            networkEvidenceProvider = get(),
            seriesTrackChoiceWriter = get(),
            activeProfileStore = get(),
            mediaTransportClient = get(org.prairieserver.prairie.common.di.PLAYER_TRANSPORT_OKHTTP_QUALIFIER),
        )
    }
    factory {
        VideoPlaybackSessionCoordinator(
            starter = get(named("mobileVideoPlaybackStarter")),
        )
    }

    // Offline downloads — public MediaStore bytes plus private sidecars.
    // Media files keep original names so other Android readers/players can
    // discover them under Downloads/Silo.
    single { DownloadStorage(androidContext()) }
    // Download metadata now lives in Room (replaces the .record.json sidecars).
    single { org.prairieserver.prairie.common.downloads.DownloadMetadataStore(get()) }
    // One-time import of the legacy .record.json sidecar tree into Room.
    single { org.prairieserver.prairie.common.downloads.LegacyDownloadImporter(androidContext().filesDir, get()) }
    single { OfflineMediaResolver(get(), get(), get()) }
    single { DownloadEnqueuer(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    single { DownloadSubscriptionEvaluatorFactory(get(), get(), get()) }
    // CoroutineWorker constructed by Koin's WorkerFactory — see
    // PrairieApplication.onCreate `workManagerFactory()` call.
    worker {
        DownloadWorker(
            appContext = androidContext(),
            params = get(),
            repository = get(),
            storage = get(),
            metadataStore = get(),
            httpClient = get(),
            authorities = get(),
            devices = get(),
            transitions = get(),
            gate = get(),
        )
    }
    worker {
        org.prairieserver.prairie.common.downloads.DownloadStatusWorker(
            appContext = androidContext(),
            params = get(),
            repository = get(),
            authorities = get(),
            devices = get(),
        )
    }
    worker {
        DownloadSubscriptionWorker(
            appContext = androidContext(),
            params = get(),
            repository = get(),
            evaluatorFactory = get(),
            serverRegistry = get(),
            profileRepository = get(),
        )
    }
    worker {
        org.prairieserver.prairie.common.downloads.OfflineSubtitleRefreshWorker(
            appContext = androidContext(),
            params = get(),
            metadataStore = get(),
            storage = get(),
            httpClient = get(),
            authorities = get(),
            transitions = get(),
            gate = get(),
        )
    }
    // Kept for consistency, but DEAD AT RUNTIME: Koin's WorkManager factory
    // returns null on WM 2.10 + Koin 4.1.0, so AppWorkerFactory does the real
    // injection (see AppWorkerFactory). Update both if SyncWorker's deps change.
    worker {
        org.prairieserver.prairie.common.data.sync.SyncWorker(
            appContext = androidContext(),
            params = get(),
            syncEngine = get(),
        )
    }

    // ViewModels
    viewModel {
        PlayerViewModel(
            videoPlaybackCoordinator = get(),
            catalogRepository = get(),
            playbackSessionManager = get(),
            playbackAnalytics = get(),
            profileRepository = get(),
            personalDataRepository = get(),
            capabilityDetector = get(),
            offlineMediaResolver = get(),
            serverRegistry = get(),
            serverReachabilityMonitor = get(),
            playerSettingsStore = get(),
            introAutoSkipController = get(),
            // A factory binding: this is a second, independent instance.
            segmentSkipController = get(),
            sessionLifecycle = get(),
            sleepTimer = get(),
            subtitlesRepository = get(),
            userItemStatePort = get(),
            finalPlaybackPositionWriter = get(),
            sectionRepository = get(),
            castPlaybackPreparer = get(),
            qualityLadderClient = get(),
            seekIntervalStore = get(),
            activeProfileStore = get(),
            shuffleFeatureStore = get(),
            networkEvidenceProvider = get(),
            throughputMeter = get(),
            seriesTrackChoiceWriter = get(),
            trickplayManifests = get(),
        )
    }
    viewModel { HomeViewModel(get(), get(), get(), get(), getOrNull(), get(), get(), catalogLanguage = get(), startShown = false, homeLayoutChanges = get(), homeLayouts = get()) }
    viewModel { MainHeaderViewModel(get()) }
    viewModel { ManagementViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel {
        LibrariesViewModel(
            get(), get(), get(),
            getOrNull<org.prairieserver.prairie.repository.port.UserItemStatePort>() ?: org.prairieserver.prairie.repository.port.NoOpUserItemStatePort,
            get(),
            get<org.prairieserver.prairie.common.settings.BrowsePrefsStore>(),
            catalogLanguage = get(),
        )
    }
    viewModel { RecommendationsViewModel(get(), catalogLanguage = get()) }
    viewModel { SearchViewModel(get()) }
    single {
        org.prairieserver.prairie.common.settings.BrowsePrefsStore(
            context = get(),
            serverRegistry = get(),
        )
    }
    single<org.prairieserver.prairie.repository.LegacyHomeLayoutStore> {
        org.prairieserver.prairie.android.ui.screens.home.LegacyPhoneHomeLayout(androidContext())
    }
    viewModel { org.prairieserver.prairie.viewmodel.HomeSectionsEditorViewModel(get(), get()) }
    viewModel { params ->
        BrowseViewModel(
            get(),
            params.get(),
            getOrNull<org.prairieserver.prairie.repository.port.UserItemStatePort>() ?: org.prairieserver.prairie.repository.port.NoOpUserItemStatePort,
            get(),
        )
    }
    viewModel { params ->
        ItemDetailViewModel(
            get(), get(), get(), get(), get(), get(), get(), params.get(),
            getOrNull<org.prairieserver.prairie.repository.port.UserItemStatePort>() ?: org.prairieserver.prairie.repository.port.NoOpUserItemStatePort,
            seriesTrackChoiceWriter = get(),
        )
    }
    viewModel { params -> PersonDetailViewModel(get(), params.get(), get()) }
    // Box set id, then its library id.
    viewModel { params -> org.prairieserver.prairie.viewmodel.BoxSetViewModel(get(), params[0], params[1]) }
    viewModel { params -> LibraryCollectionsViewModel(get(), params.get()) }
    viewModel { FavoritesViewModel(get(), get()) }
    viewModel { WatchlistViewModel(get(), get()) }
    // Sort/filter for one saved list; callers scope it to the Activity keyed
    // by source so the For You grid and the standalone screens share it.
    viewModel { params ->
        org.prairieserver.prairie.android.ui.screens.personal.PersonalListControlsViewModel(
            source = params.get(),
            catalogRepository = get(),
        )
    }
    viewModel { HistoryViewModel(get(), get()) }
    viewModel { CollectionsViewModel(get()) }
    viewModel { params -> CollectionDetailViewModel(get(), get(), params.get()) }
    viewModel { params -> org.prairieserver.prairie.viewmodel.SectionBrowseViewModel(get(), params.get()) }
    viewModel { RequestsViewModel(get()) }
    viewModel { RequestSearchViewModel(get()) }
    viewModel { MyRequestsViewModel(get(), featureStore = get()) }
    viewModel { params -> RequestDiscoverRowViewModel(get(), params[0], params[1]) }
    // Platform supplies "today" and the IANA timezone; the shared ViewModel's
    // week math stays deterministic in commonTest (no Clock.System default).
    viewModel {
        CalendarViewModel(
            repository = get(),
            timezoneId = java.util.TimeZone.getDefault().id,
            todayProvider = { java.time.LocalDate.now().toString() },
            filterStore = org.prairieserver.prairie.android.ui.screens.calendar.CalendarPrefsStore(androidContext()),
        )
    }
    viewModel { params ->
        val args = params.get<Pair<String, Int>>()
        RequestDetailViewModel(
            repository = get(),
            mediaType = args.first,
            tmdbId = args.second,
            featureStore = get(),
        )
    }
    single {
        org.prairieserver.prairie.android.auth.SignOutTeardown(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            unregisterPush = { serverId, accountId -> get<AndroidPushRegistrar>().unregisterDevice(serverId, accountId) },
            restorePush = { get<AndroidPushRegistrar>().restoreRegistration(it) },
        )
    }
    single {
        org.prairieserver.prairie.android.auth.ProfileSwitchTeardown(get(), get(), get(), get(), get(), get(), get())
    }
    // Profile Selection (Apple Settings → General → Profile Selection): the
    // choice kept on this device, the tracker MainActivity drives from
    // onStop/onStart, and the reset that drops the active profile when it asks.
    single {
        org.prairieserver.prairie.common.profiles.ProfileLaunchPreferences(
            androidContext(),
            org.prairieserver.prairie.common.profiles.ProfileLaunchPreferences.PHONE_PREFS_NAME,
        )
    }
    single {
        val cast = get<PrairieCastSessionManager>()
        // Casting counts as use only while the receiver plays (a rebuffer
        // included): a session left connected after a pause or the end of a
        // title does not hold the profile.
        fun PrairieCastState.castPlaying() = isConnected && isPlaybackActive
        org.prairieserver.prairie.common.profiles.ProfileAwayTracker(
            get(),
            get(),
            isCasting = { cast.castState.value.castPlaying() },
        ).also { tracker ->
            // Cast playback that stops or disconnects while Prairie is hidden
            // starts the away clock then, as a local player's stop does.
            cast.castState.map { it.castPlaying() }.distinctUntilChanged().drop(1)
                .onEach { tracker.onRemotePlaybackChanged() }
                .launchIn(
                    kotlinx.coroutines.CoroutineScope(
                        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate,
                    ),
                )
        }
    }
    single { org.prairieserver.prairie.android.auth.ActiveProfileReset(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { DiagnosticsViewModel(get()) }
    viewModel { DownloadsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { org.prairieserver.prairie.android.ui.screens.pairing.CompanionPairingViewModel(get(), get(), get()) }
    viewModel {
        val tokens = get<org.prairieserver.prairie.network.TokenManager>()
        ServerSetupViewModel(get(), get(), hasSession = { !tokens.getAccessToken().isNullOrBlank() })
    }
    viewModel {
        val signOut = get<org.prairieserver.prairie.android.auth.SignOutTeardown>()
        val downloads = get<org.prairieserver.prairie.common.downloads.DownloadMetadataStore>()
        LoginViewModel(
            get(), get(), get(), get(), get(), get(),
            signOutAccount = { serverId, accountId -> signOut.signOutAccount(serverId, accountId) },
            downloadSummary = { serverId, accountId -> downloads.downloadSummary(serverId, accountId) },
        )
    }
    viewModel {
        org.prairieserver.prairie.android.ui.screens.settings.SignInSettingsViewModel(get(), get(), get(), get(), get())
    }
    viewModel { SetupViewModel(get()) }
    viewModel { SignupViewModel(get()) }
    viewModel { InviteClaimViewModel(get(), get()) }
    viewModel { OnboardingTourViewModel(get(), get(), get(), get(), get()) }
    viewModel {
        ProfileSelectionViewModel(
            get(), get(),
            profileVerificationRecovery = getOrNull(),
            registry = get(),
            tokenManager = get(),
            profilesRefresher = get(),
        )
    }
    viewModel {
        val signOut = get<org.prairieserver.prairie.android.auth.SignOutTeardown>()
        org.prairieserver.prairie.android.ui.screens.servers.ChangeAccountViewModel(
            registry = get(),
            authRepository = get(),
            tokenManager = get(),
            profileRepository = get(),
            profilesRefresher = get(),
            flushPendingSettings = { signOut.flushPendingSettings() },
            clearProfileCaches = profileCacheReset(),
        )
    }
    viewModel { PasswordChangeViewModel(get<org.prairieserver.prairie.repository.AuthRepository>()) }
    viewModel { CreateProfileViewModel(get()) }
    viewModel { EditProfileViewModel(get()) }
    viewModel {
        val signOut = get<org.prairieserver.prairie.android.auth.SignOutTeardown>()
        val downloads = get<org.prairieserver.prairie.common.downloads.DownloadMetadataStore>()
        ServerListViewModel(
            get(), get(), get(), get(), get(),
            unregisterPush = { get<AndroidPushRegistrar>().unregisterDevice(it) },
            restorePush = { get<AndroidPushRegistrar>().restoreRegistration(it) },
            signOutAccount = { serverId, accountId -> signOut.signOutAccount(serverId, accountId) },
            downloadSummary = { serverId, accountId -> downloads.downloadSummary(serverId, accountId) },
            flushPendingSettings = { signOut.flushPendingSettings() },
            clearProfileCaches = profileCacheReset(),
        )
    }
    viewModel { params ->
        val args = params.get<Pair<String?, String?>>()
        val authRepository = get<org.prairieserver.prairie.repository.AuthRepository>()
        DevicePairingViewModel(
            repository = get(),
            initialToken = args.first,
            initialCode = args.second,
            // "Sign in a TV" approves on a chosen saved server (active one
            // preselected) through that server's own account scope.
            servers = org.prairieserver.prairie.viewmodel.RegistryDeviceApprovalServers(
                registry = get(),
                tokenManager = get(),
                identityTransitions = get(),
                // Each server's account, read through that server's own scope
                // (renewing its access token first when it is expiring).
                accountNameOf = { scope -> accountNameOn(authRepository, scope) },
            ),
            initialServerId = params.getOrNull<String>(),
            // A link named the server: approve there without switching.
            lockServer = params.getOrNull<Boolean>() ?: false,
        )
    }

    // Audiobook bookmarks store — per-(server, profile, contentId) JSON
    // files under filesDir/audiobook_bookmarks. Local-only for v1.
    single {
        org.prairieserver.prairie.common.audiobook.AudiobookBookmarksStore(androidContext().filesDir)
    }
    // Audiobook position now flows through the Track B outbox (UserItemStatePort)
    // — the old AudiobookPositionStore + AudiobookProgressSyncer were removed.
    // Still owns ebook bookmarks + display settings; reading POSITION now flows
    // through the Track B outbox (EbookProgressSyncer was removed).
    single {
        org.prairieserver.prairie.common.ebook.EbookLocalStateStore(androidContext().filesDir)
    }

    // The phone's audiobook session, scoped to the activity. It creates the
    // player view model itself, passing the route's arguments as the
    // SavedStateHandle, so the book outlives its player route. The session
    // ends when the signed-in server, account or profile changes.
    viewModel {
        org.prairieserver.prairie.android.ui.screens.audiobook.AudiobookSessionViewModel(
            identity = get<ServerRegistry>().activeEntry
                .map { Triple(it?.url, it?.accountId, it?.profileId) }
                .distinctUntilChanged(),
            createPlayer = { savedStateHandle ->
                get<org.prairieserver.prairie.common.player.AudiobookPlayerViewModel> {
                    org.koin.core.parameter.parametersOf(savedStateHandle)
                }
            },
        )
    }
    // Audiobook + book readers. Only AudiobookSessionViewModel creates the
    // audiobook player, passing its SavedStateHandle as a parameter.
    viewModel { params ->
        org.prairieserver.prairie.common.player.AudiobookPlayerViewModel(
            catalogRepository = get(),
            playbackSessionManager = get(AUDIOBOOK_PLAYBACK_SESSION_MANAGER_QUALIFIER),
            playbackSessionLifecycle = get(AUDIOBOOK_PLAYBACK_SESSION_LIFECYCLE_QUALIFIER),
            capabilityDetector = get(),
            bookmarksStore = get(),
            userItemStatePort = get(),
            outboxSyncScheduler = get(),
            finalPlaybackPositionWriter = get(),
            serverRegistry = get(),
            profileRepository = get(),
            offlineMediaResolver = get(),
            audiobookSettings = get(),
            seekIntervalStore = get(),
            audiobookSeekRouter = get(),
            savedStateHandle = params.get(),
        )
    }
    viewModel {
        org.prairieserver.prairie.android.ui.screens.reader.ReaderViewModel(
            catalogRepository = get(),
            ebookReaderRepository = get(), ebookAuthorities = get(), ebookV2 = get(), identityTransitions = get(),
            offlineMediaResolver = get(),
            localStateStore = get(),
            userItemStatePort = get(),
            outboxSyncScheduler = get(),
            serverRegistry = get(),
            profileRepository = get(),
            savedStateHandle = get(),
        )
    }
    // Watch Party (phone). The shared ViewModels own the state; the handoff
    // carries invitations and detail-page items to the hub in memory.
    single { org.prairieserver.prairie.android.ui.screens.watchparty.WatchPartyHandoff() }
    viewModel {
        val registry = get<org.prairieserver.prairie.network.ServerRegistry>()
        org.prairieserver.prairie.viewmodel.WatchPartyHubViewModel(
            repository = get(),
            roomSession = get(),
            availability = get(),
            recents = get(),
            isCurrentServer = { url ->
                org.prairieserver.prairie.common.watchparty.watchPartyServerMatches(
                    linkServerUrl = url,
                    activeServerUrl = registry.activeEntry.value?.url,
                )
            },
        )
    }
    viewModel { params ->
        org.prairieserver.prairie.viewmodel.WatchPartyLobbyViewModel(
            roomId = params.get(),
            repository = get(),
            roomSession = get(),
            availability = get(),
        )
    }
    viewModel {
        val catalog = get<org.prairieserver.prairie.repository.CatalogRepository>()
        org.prairieserver.prairie.viewmodel.WatchPartyPickerViewModel(
            catalog = catalog,
            repository = get(),
            availability = get(),
            search = { query ->
                when (val result = catalog.browse(query = query, limit = 30)) {
                    is org.prairieserver.prairie.network.ApiResult.Success ->
                        org.prairieserver.prairie.network.ApiResult.Success(result.data.items)
                    is org.prairieserver.prairie.network.ApiResult.Error -> result
                    is org.prairieserver.prairie.network.ApiResult.NetworkError -> result
                }
            },
        )
    }
    viewModel {
        org.prairieserver.prairie.android.ui.screens.watchparty.WatchPartyDetailViewModel(
            repository = get(),
            handoff = get(),
        )
    }

    viewModel {
        LiveTvViewModel(
            repository = get(),
            nowMillisProvider = { System.currentTimeMillis() },
        )
    }
    viewModel { LiveTvPlayerViewModel(get()) }
}

/**
 * The account signed in on [scope]'s server, read with that server's own
 * credentials (renewing its access token first when it is expiring). Null
 * when it can't be read; throws when the provider couldn't re-check the
 * session, so a card that can say so does.
 */
private suspend fun accountNameOn(
    authRepository: org.prairieserver.prairie.repository.AuthRepository,
    scope: org.prairieserver.prairie.network.AuthScopeSnapshot,
): String? = when (val me = authRepository.getCurrentUser(scope)) {
    is org.prairieserver.prairie.network.ApiResult.Success -> me.data.username
    is org.prairieserver.prairie.network.ApiResult.NetworkError ->
        if (org.prairieserver.prairie.network.PrairieAuthUnavailableException.isProviderUnavailable(me.exception)) {
            throw me.exception
        } else {
            null
        }
    is org.prairieserver.prairie.network.ApiResult.Error -> null
}

/**
 * Drops the per-profile caches after another account becomes active, as the
 * server switch does, so its shell can't render (or write back) the previous
 * profile's values. The picker re-hydrates them once a profile is chosen.
 */
private fun org.koin.core.scope.Scope.profileCacheReset(): () -> Unit {
    val overlays = get<org.prairieserver.prairie.common.settings.OverlayPrefsStore>()
    val activeProfile = get<org.prairieserver.prairie.model.profile.ActiveProfileStore>()
    val cards = get<org.prairieserver.prairie.common.settings.CardPresentationStore>()
    return {
        overlays.clear()
        activeProfile.reset()
        cards.clear()
    }
}
