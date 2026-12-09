SubagentHandback({message: `# Jellyfin API layer for cross-fin (KMP)

(All dates 2026. Not verified: the 1.8.0 release note that removed Ktor, exact CustomPrefs limits, the OpenAPI Generator Kotlin defaults.)

## 1. jellyfin-sdk-kotlin
- **Current:** v1.9.4, 26 Oct, min server 12.0.0, recommended 12.4.0 (HIGH). Source: https://github.com/jellyfin/jellyfin-sdk-kotlin/releases
  - Earlier: v1.9.3 on 23 Oct, v1.9.2 on 06 Oct, v1.9.1 on 15 Sep, v1.9.0 on 08 Sep ("major release built on Jellyfin 12.0").
  - v1.9.0 is no longer compatible with 10.11 and earlier. The last 10.11 release is v1.8.12 (July).
  - The server is 12.4, so SDK 1.9.4 matches exactly.
- **Modules:** jellyfin-model, jellyfin-api, jellyfin-api-okhttp, jellyfin-core, plus the openapi-generator, a CLI sample and docs. License LGPL-3.0 (HIGH). https://github.com/jellyfin/jellyfin-sdk-kotlin
- **Targets (HIGH, from the build scripts):**
  - jellyfin-api declares only \`jvm()\` (https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-api/build.gradle.kts).
  - jellyfin-core declares jvm and android (the repo describes itself as "Android and JVM"), and the HTTP layer is OkHttp.
  - Commonly shared code is only the model and the coroutine/serialization logic. There are no iOS, JS or Wasm targets.
- **Multiplatform status: refused upstream.** PR #1301 "Add iOS targets" by kraveyard (12-14 Oct) added a jellyfin-api-ktor module as the iOS HTTP client (HIGH).
  - The maintainer (nielsvanvelzen) closed it on 17 Oct as "invalid".
  - His reasons: Ktor support was removed in 1.8.0 with no intention of bringing it back, and he has no Apple hardware to maintain Darwin targets. He suggested the Swift SDK for iOS.
  - https://github.com/jellyfin/jellyfin-sdk-kotlin/pull/1301
  - Issue #208 ("Use Kotlin Multiplatform…") is closed: https://github.com/jellyfin/jellyfin-sdk-kotlin/issues/208
  - The v1.7 migration guide had already announced that the Ktor module would go: https://kotlin-sdk.jellyfin.org/migration/v1.7.html
  - I found no open issue, branch or statement planning iOS, JS or Wasm. Treat the official SDK as Android/JVM for good (HIGH).
- **Fork size (my estimate, LOW-MEDIUM):**
  - A fork needs a Ktor engine module (PR #1301 added one), target declarations on model/api/core, and replacing JVM-only pieces: the OkHttp dependency, the \`gummybears.api19\` signature check, and slf4j.
  - The generated model/API code is already common code, so the work is mostly build config plus a small Ktor adapter.
  - The real cost is rebasing a fork on every server release. Upstream publishes a new SDK roughly every 2-4 weeks (OpenAPI bumps 12.1, 12.2, 12.3, 12.4 in about 7 weeks).
  - You would need a fork-and-regenerate pipeline, which is the same work as owning your own generator setup.
- **LGPL-3.0 (MEDIUM, general knowledge, not verified against a lawyer):**
  - Android/JVM dynamic linking is fine for a closed or differently-licensed app. You must allow the library to be replaced and provide its source and license text.
  - Kotlin/Native iOS builds link statically, which makes LGPL relinking compliance awkward. This is the usual argument for avoiding LGPL on iOS and App Store distribution.
  - Moonfin is GPL-3, so licensing there is a non-issue. Own code generated from the OpenAPI spec avoids the question entirely.

## 2. Alternatives
- **OpenAPI Generator "kotlin" with the multiplatform library** (Ktor + kotlinx.serialization) (MEDIUM). https://openapi-generator.tech/docs/generators/kotlin/
  - The docs page I saw lists stale defaults (Ktor 1.6.7, kotlinx.serialization 1.2.1), so check the real output. Version 7.24.0 was current on 27 Jul.
  - Jellyfin's own SDK uses a custom generator on top of the same spec. Models are straightforward, but the spec is large and has quirks such as "required" fields.
- **Third-party KMP generators:**
  - kroegerama openapi-kmp-gen 1.3.0 (06 Apr): https://plugins.gradle.org/plugin/com.kroegerama.openapi-kmp-gen
  - Quati ogen 0.8.0 (09 Jul): https://plugins.gradle.org/plugin/de.quati.ogen
  - Fabrikt: https://github.com/fabrikt-io/fabrikt (not checked for client output)
  - kotlin-sdkgen: https://klibs.io/project/nabobery/kotlin-sdkgen
  - I did not test any of them against Jellyfin's spec, which is large and oddly shaped (LOW).
- **Ktorfit:** 2.7.5 released 07 Jun, Ktor 3.4.1 in 2.7.3, wasmJs support since 2.2.0 (MEDIUM). https://foso.github.io/Ktorfit/CHANGELOG
  - It only gives interface-style endpoints, not models. It is useful on top of a hand-written subset.
  - Ktor itself is on 3.6.1 (29 Oct): https://blog.jetbrains.com/kotlin/2026/02/ktor-3-4-0-is-now-available/
- **Hand-written Ktor client, ~40 endpoints:** this is what VibeyFin does ("thin Ktor client", MockEngine tests). https://github.com/VibeyFin/VibeyFin
- **Community KMP Jellyfin SDK:** not found. Other-language SDKs exist: official Swift (https://redirect.github.com/jellyfin/jellyfin-sdk-swift), Dart jellyfin_dart (https://pub.dev/documentation/jellyfin_dart/latest/), and the official TypeScript SDK (https://typescript-sdk.jellyfin.org). The TypeScript SDK matters for the Tizen web app (see Conclusion).

## 3. Prior art (KMP/CMP Jellyfin clients)
- **VibeyFin:** https://github.com/VibeyFin/VibeyFin
  - Shared KMP module with logic only (API, storage, repositories, ViewModels). UI is native: Compose on Android and SwiftUI on iOS. Targets androidTarget, iosArm64 and iosSimulatorArm64.
  - MPL-2.0. 3 stars, 97 commits. TV apps are only "Phase 11" on the roadmap.
  - Lesson: it uses the same hand-written Ktor approach and does not use CMP for UI.
- **Darkatek7/jellystack:** https://github.com/Darkatek7/jellystack
  - Jellyfin + Seerr client in KMP. Android phone is stable, a separate \`app-tv\` covers Android TV, Google TV and Fire TV, and \`app-ios\` is experimental. It has shared-core, shared-database and shared-network modules.
  - GPL-3.0, 34 stars. Topics include compose-multiplatform. Its HTTP layer is not named.
  - This is the closest to cross-fin's shape and worth reading (MEDIUM).
- **Others found:** all Android-only (JellyPlay, AFinity, JellyList, Yama). Wholphin is Android TV only, and it is itself stuck on SDK versions (see below).
- **Not found:** KMP Plex/Emby clients, and any Findroid or Streamyfin KMP effort.
- **Lesson (HIGH, https://github.com/damontecres/Wholphin/discussions/1640):** Wholphin postponed its move to Jellyfin 12 until at least Jan 2027. A 12.0 SDK broke on a 10.11 server because the newer SDK models have new required fields that an older server doesn't send. cross-fin should target 12.x only, or make models tolerant.

## 4. Jellyfin 12 changes
Source: https://jellyfin.org/posts/jellyfin-release-12.0/ (HIGH).
- **Auth:** deprecated auth is disabled by default. Legacy methods (\`api_key\`, \`X-Emby-Token\`, \`X-MediaBrowser-Token\`, \`X-Emby-Authorization\`) are gone. https://gist.github.com/nielsvanvelzen/ea047d9028f676185832e51ffaf12a6f
  - Use only \`Authorization: MediaBrowser Client=…, Device=…, DeviceId=…, Version=…, Token=…\`.
  - One token per DeviceId. Derive DeviceId per user if multiple users share a device.
  - Apple reserves the \`Authorization\` header for the OS (reported in comments on the gist). This could be a real trap for iOS and macOS URLSession/Darwin engines. Test it early.
  - Usernames are case-insensitive. The \`/emby/\` and \`/mediabrowser/\` prefixes are removed.
- **Removed endpoints:** \`GET /QuickConnect/Initiate\` (now POST), EasyPassword, CriticReviews, NetworkShares, MediaEncoder/Path, LiveTv/Recordings/Groups/{id}.
- **QuickConnect flow:** \`POST /QuickConnect/Initiate\` returns code and secret, then poll \`GET /QuickConnect/Connect?secret=\`, then \`POST /Users/AuthenticateWithQuickConnect\` (MEDIUM, endpoints from 10.11 docs https://webysther.github.io/jellyfin-sdk-python.github.io/api_10_11/docs/QuickConnectApi).
- **Behavior changes:**
  - \`GetItems\` is now asynchronous, and \`recursive\` is applied with filters only when \`includeItemTypes\` is set, so results differ from 10.11.
  - ItemByName responses are restricted, and people are deduplicated.
  - Clients can request responses in a specific language.
  - Playlist items are now individual rows, and collections and playlists can be filtered by library.
  - The server reports version 12.0.0 (the major "10" prefix is dropped).
  - The OpenAPI document changed, so regenerate SDKs.
- **WebSocket:** nothing in the release post. The only note I found is that SDK 1.9.1 fixed a WebSocket subscription cancellation bug. I have no evidence of a protocol change (LOW).

## 5. API pieces for cross-fin features
- **Per-user synced settings:** the server's DisplayPreferences is per user and per \`client\` (a required query param), and \`displayPreferencesId\` maps to an MD5-derived GUID (HIGH, https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/DisplayPreferencesController.cs).
  - \`CustomPrefs\` is a string-to-string map. The controller enforces no length or count limit, but the DB layer wasn't visible (limit unknown, 404 on the entity file).
  - GET returns built-in keys that win over custom ones, and some keys are parsed with \`int.Parse\`/\`bool.Parse\` and can throw (e.g. \`skipForwardLength\`, \`homesection*\`). Use your own key prefix (e.g. \`crossfin.*\`), and send a single JSON blob key to avoid per-key surprises.
  - Whether a POST replaces or merges custom prefs is not shown in the controller, so test it. Send the full set.
  - A sync plugin is the alternative. Moonfin's server plugin (MIT, README says "not meant to be used" and no releases) exposes \`GET/POST/DELETE /Moonfin/Settings\`, merge or replace mode, server wins on conflict. https://github.com/RadicalMuffinMan/moonfin-server
  - My recommendation: start with DisplayPreferences, with a plugin only if you need a size beyond that.
- **Latest added:** \`GET /Items?includeItemTypes=Movie,Series&sortBy=DateCreated&sortOrder=Descending&recursive=true\`, or \`/Items/Latest\`. **Latest released:** the same with \`sortBy=PremiereDate\`. **By tag:** \`tags=\` (pipe-delimited, per the OpenAPI text). Always set \`includeItemTypes\` on 12.x (see the recursive change above).
- **Next Up with rewatching:** \`/Shows/NextUp\` has an \`enableRewatching\` parameter. I could not confirm it in these sources (LOW, from memory). Verify it against the 12.4 spec at api.jellyfin.org.
- **Playlists and collections mixing movies and series:** this works. 12.0 made playlist items individual rows and added library filtering.
- **Mixed-content library ("Movies and shows"):** forum moderators call it a deprecated, legacy library type (MEDIUM, https://forum.jellyfin.org/t-10-11-2-auto-collections?pid=66960).
  - Metadata providers pick a movie or show search based on the library type, and the filename parser mixes up types. Shows end up treated as movies with no metadata (https://forum.jellyfin.org/printthread.php?tid=4044, https://forum.jellyfin.org/t-how-to-have-mix-movies-shows-in-one-folder?pid=7142).
  - Likely exposure: the library appears as a view with a null or "mixed" collection type. I could not confirm this, and the 404 on the CollectionType source stops me stating it as fact. Check \`/UserViews\` on your server.
  - The fix is on the server side: split into separate Movies and Shows libraries, then use a collection or a client "custom home row" to group them.

## Conclusion: recommended API layer
- **Recommended: your own Kotlin layer in commonMain.**
  - Ktor 3 client (engines: OkHttp or CIO for Android/JVM, Darwin for iOS/macOS, Js/Wasm for browser) with kotlinx.serialization.
  - Hand-written models only for fields you use (~40 endpoints, 25-40 DTOs), plus MockEngine tests. All fields nullable or defaulted to survive server drift (Wholphin lesson).
  - Do not use the official SDK for commonMain. It is Android/JVM-only, and the maintainer will not take Ktor or iOS targets.
- **Cheaper variant:** use Ktorfit for the endpoint interfaces on top of hand-written models. This is optional, since 40 endpoints are easy to write directly.
- **Optional guard:** a CI job that diffs the 12.x \`openapi.json\` fields you rely on against your DTOs, so drift is caught without full generation.
- **Maintenance cost (my estimate, LOW-MEDIUM):**
  - About 1-2 days to build the client and auth, then roughly 1-2 hours a month. Jellyfin 12.x releases are monthly, but you use ~40 stable endpoints.
  - A fork or generator pipeline costs more per release.
- **Tizen exception (MEDIUM, not verified here):** Tizen has no Kotlin or Compose target, so a web app there would use the official TypeScript SDK (https://typescript-sdk.jellyfin.org), not this layer. The Tizen app is a separate codebase either way.
- **Watch-outs:**
  - The Apple \`Authorization\` header issue (test early on a Darwin engine).
  - Regenerate or recheck DTOs when the server moves past 12.4.
  - Keep a distinct \`DeviceId\` per user.
})

---
# Fact-check

# Fact-check: "kmp-jellyfin-sdk" report

Checked 2026-12-09 at primary sources. The report's main conclusion (own Ktor layer in commonMain, official SDK not usable there) survives. Seven details are wrong or stale.

## 1. Corrections

- **Moonfin's server plugin is the wrong repo (HIGH).** The report cites `RadicalMuffinMan/moonfin-server` (MIT, "not meant to be used"). The current plugin is **Moonbase** at `Moonfin-Client/Plugin`: GPL-3.0, 521 stars, requires Jellyfin 10.10 or newer, with per-user settings sync and optional per-device profiles (TV/mobile/desktop). Its endpoints are in the wiki, which I did not read. https://github.com/Moonfin-Client/Plugin
- **Fork size is understated (HIGH).** The models are not pure common code: `UUID` and `DateTime` are `actual typealias` to `java.util.UUID` and `java.time.LocalDateTime` in jvmMain. PR #1301 had to touch 39 `.kt` files, adding iosMain serializers, `DateTimeCodec`/`UuidCodec`, kotlinx-datetime, and iosMain code for device info and discovery in core. https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-model/src/jvmMain/kotlin/org/jellyfin/sdk/model/types.kt and https://github.com/jellyfin/jellyfin-sdk-kotlin/pull/1301/files
- **Legacy auth is disabled by default, not removed (HIGH).** The server option `EnableLegacyAuthorization` still re-enables it; removal of the option is planned for "a future release". No impact on cross-fin if it sends only `Authorization: MediaBrowser`. https://github.com/jellyfin/jellyfin/pull/15559
- **The Apple `Authorization` "trap" is overstated (MEDIUM).** The one gist commenter (dmdeller, 20 Jan 2026) says he has used the header without observed problems; the maintainer replied it is a standard HTTP header. Keep it as a smoke test, not a risk. https://gist.github.com/nielsvanvelzen/ea047d9028f676185832e51ffaf12a6f
- **DisplayPreferences POST replaces, it does not merge (HIGH).** `SetCustomItemDisplayPreferences` deletes all rows for user/item/client, then inserts the new set in one transaction. `Key` and `Value` have no MaxLength; `Client` is capped at 32 characters. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Server.Implementations/Users/DisplayPreferencesManager.cs and https://raw.githubusercontent.com/jellyfin/jellyfin/master/src/Jellyfin.Database/Jellyfin.Database.Implementations/Entities/CustomItemDisplayPreferences.cs
- **`enableRewatching` exists (HIGH, report had LOW).** `GetNextUp` takes `enableRewatching` (default false), `enableResumable` (default true) and `nextUpDateCutoff`. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/TvShowsController.cs
- **Tool versions are stale:**
  - OpenAPI Generator is at v7.28.0 (26 Nov), not 7.24.0. https://github.com/OpenAPITools/openapi-generator/releases
  - Ktor "Latest" is 3.6.2 (25 Nov), not 3.6.1. https://github.com/ktorio/ktor/releases
  - Ktorfit 2.7.5 (07 Jun) is built on Ktor 3.5.0 and has had no release in six months. https://github.com/Foso/Ktorfit/releases
  - kroegerama openapi-kmp-gen is at 1.7.0-rc04 (09 Dec), not 1.3.0. https://plugins.gradle.org/plugin/com.kroegerama.openapi-kmp-gen
  - Quati ogen is at 0.19.0 (02 Dec), not 0.8.0. https://plugins.gradle.org/plugin/de.quati.ogen
- **Jellystack's HTTP layer is known (HIGH).** `shared-network` uses Ktor (OkHttp engine on Android/JVM, Darwin on iOS) with kotlinx.serialization, targets jvm/android/iosX64/iosArm64/iosSimulatorArm64, and does not depend on the official SDK. The repo has only 24 commits and no GitHub releases. https://raw.githubusercontent.com/Darkatek7/jellystack/main/shared-network/build.gradle.kts

## 2. Confirmed

- SDK v1.9.4 on 26 Oct, min 12.0.0 / recommended 12.4.0; v1.9.0 (08 Sep) drops 10.11; v1.8.12 (26 Jul) is the last 10.11 line. https://github.com/jellyfin/jellyfin-sdk-kotlin/releases
- Server 12.4 (26 Oct) is tagged Latest. https://github.com/jellyfin/jellyfin/releases
- Modules and LGPL-3.0; README says "currently available for the JVM and Android". https://github.com/jellyfin/jellyfin-sdk-kotlin
- `jellyfin-api` and `jellyfin-model` declare only `jvm()`. https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-api/build.gradle.kts
- PR #1301 was closed "as invalid" on 17 Oct, with the three quoted reasons. https://github.com/jellyfin/jellyfin-sdk-kotlin/pull/1301
- Ktor was removed in 1.8.0 ("Remove jellyfin-api-ktor", #1157); the report listed this as unverified. https://github.com/jellyfin/jellyfin-sdk-kotlin/releases/tag/v1.8.0
- Wholphin's 12.x move slipped to "at least January 2027" because the newer SDK requires fields a 10.11 server does not send. https://github.com/damontecres/Wholphin/discussions/1640
- Jellyfin 12.0 (07 Sep): `/emby` and `/mediabrowser` prefixes removed, five no-op routes removed, QuickConnect Initiate is POST only, `GetItems` recursive change limited to requests with `includeItemTypes`, API language, playlist rows. https://jellyfin.org/posts/jellyfin-release-12.0/
- DisplayPreferences: `client` is required, the ID is MD5-hashed to a GUID, built-in keys win, and `int.Parse`/`bool.Parse` can throw on built-in keys. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/DisplayPreferencesController.cs
- VibeyFin: MPL-2.0, 3 stars, 97 commits, hand-written Ktor client, native UI, TV is Phase 11. https://github.com/VibeyFin/VibeyFin
- OpenAPI Generator docs still list Ktor 1.6.7 and kotlinx.serialization 1.2.1 for `multiplatform`. https://openapi-generator.tech/docs/generators/kotlin/

## 3. Unverifiable

- The LGPL and Kotlin/Native static-linking argument is legal reasoning with no primary source to check.
- Mixed-library exposure in `/UserViews` and the forum "deprecated" statement were not checked.
- Maintenance estimates (1-2 days, 1-2 hours a month) are opinion.
- No community KMP Jellyfin SDK turned up in one web search; treat as "not found", not proven absent.
- Issue #208 was closed as completed in Aug 2021 (JVM + Android restructuring). It is not evidence of a refusal of iOS; only PR #1301 is. https://github.com/jellyfin/jellyfin-sdk-kotlin/issues/208

## 4. Missed

- **Moonbase is the main miss.** It is a maintained, GPL-3.0 settings-sync plugin with per-device-class profiles. It is the reference design, or a reusable dependency, for cross-fin's companion plugin, and its GPL-3.0 licence matters if code is copied.
- **The official TypeScript SDK lags the server.** v1.0.2 (23 Oct) targets OpenAPI 12.3.0, not 12.4. https://github.com/jellyfin/jellyfin-sdk-typescript/releases
- **A Kotlin/JS build of the commonMain API layer for the Tizen web app was not considered.** It would avoid a second API layer; I did not verify it against Tizen's engines (LOW).
