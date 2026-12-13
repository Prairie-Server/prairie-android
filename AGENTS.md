# Prairie Android

Phone code lives in `androidApp/`, TV in `androidTvApp/`, shared Kotlin in
`shared/` and Android playback and UI in `android-shared/`. Keep unrelated
fixes separate. See `docs/playback/` for playback decisions.

## Current Product Exposure

- Reading and ebooks are phone only. Phone navigation includes Home,
  Libraries, For You, Calendar and Downloads when the profile has downloads.
  Video, Audio and Reading are library modes.
- TV keeps search on the left, then Home, the available media tabs, For You
  with Watchlist and Favorites, Calendar and the profile avatar on the right.
- When `requests_enabled` is set, expose Requests in search and the profile
  menu on both devices. Allow requesting, canceling one's own pending requests
  and checking status. Administration and moderation stay on the web. Keep
  pairing. Adding STATS, other admin tools or login session management
  requires a product decision.
- Keep Watch Party behind Settings → Experimental → Watch Party on both
  apps, including detail actions and phone invitations. Default on for debug
  and off for release. Require server room and playback capabilities. See
  [qualification](docs/watch-party-implementation-plan.md).
- Live TV (Prairie-only) is live on phone and TV, gated by `LiveTvFeatureStore` (the server has channels), and reached from the profile menu (phone `ProfileMenu` via `LocalLiveTvMenuAction`; TV profile dropdown). It is not a bottom-nav or top-menu tab.
- Upstream Silo syncs have silently dropped Prairie-only code. `scripts/check-prairie-invariants.sh` (CI job "Prairie invariants") anchors it; see `docs/upstream-sync.md`. When restoring dropped code, add an anchor.

## Skills & review agents

Task-specific guides live in `.agents/skills/` (Claude-compat copies under
`.claude/skills/`). For branch reviews, use the `code-review` skill or the
`code-reviewer` subagent (`.cursor/agents/code-reviewer.md`). Bugbot project
rules live in `.cursor/BUGBOT.md`. Portable templates for other Silo/Prairie
repos are under `.agents/code-review-kit/`.

## Build and test

For large refactors or changes to navigation, behavior or shared contracts, check
[coordination requirements](CONTRIBUTING.md#before-you-start) before editing.

Use Compose and the existing Prairie namespace. Both apps share
`org.prairieserver.prairie` as the application ID. Preserve distinct module
namespaces, touchscreen and leanback targeting, and distinct version
codes. Use [the release guide](docs/releasing.md) and `scripts/release-version.py`.

Run `./gradlew :androidApp:assembleDebug` for phone or
`./gradlew :androidTvApp:assembleDebug` for TV. Use a running Prairie server
for realistic playback, sign-in and browsing checks. Run the
[PR gate](CONTRIBUTING.md#validate-your-change) before submission.

Reserve new tests for critical shared logic unless requested. Kotlin and
JUnit tests live under `android-shared/src/androidUnitTest`.

Keep local SDK overrides, signing material, logs, generated builds,
tool state and media fixtures out of git.

## Auth / secure prefs stability

The Play `applicationId` `org.prairieserver.prairie` and the encrypted prefs file name `prairie_secure_tokens` (see `SECURE_PREFS_NAME` in `shared/…/SecureSharedPrefs.kt`) are durable upgrade identity. Changing either without a migration wipes saved servers/tokens and forces every user to log in again. Never clear that prefs file on version bump.

## Cross-client parity

For behavior users notice, check Apple, Android, Roku and Web. Track gaps
[when the PR opens](CONTRIBUTING.md#cross-client-parity).
Before changing a visible surface, check [device coverage](CONTRIBUTING.md#show-visible-changes)
so you can capture the original behavior.

## Pull requests

For an authorized PR, follow [submission](CONTRIBUTING.md#open-the-pull-request)
and the [template](.github/PULL_REQUEST_TEMPLATE.md), including AI disclosure.
Keep private data and PR media out of git.
