# Dev environment and workflow report (2026-12-09)

Scope note: I ran 11 searches and fetches, so coverage is uneven. The Android, Apple and Compose/RN items are not web-verified, so they are marked LOW or MEDIUM. Tizen, Gitea runner, mobile-mcp, Maestro and flutter-tizen were checked online.

## 1. Tizen (biggest risk)
- **Apple silicon:** there is no native Tizen Studio on Apple silicon. It runs only under Rosetta 2 and the Tizen emulator is reported broken on M1/M2. The latest macOS support I found is Sonoma (Tizen Studio 5.6). HIGH on "no native build found", MEDIUM on details.
  - https://isapplesiliconready.com/app/Tizen%20Studio
  - https://forum.developer.samsung.com/t/tizen-studio-and-mac-os-issues/9279
  - https://developer.tizen.org/?p=12684
- **Recommendation:** do all Tizen work on the Windows PC. Use a real TV for testing, not the emulator.
- **Lighter tooling:** Samsung ships a VS Code extension for TV web apps. Flow: enable TV Developer Mode (host PC IP, then reboot), create a certificate profile, then Connect Device (name, IP, port), Run Project, Debug Project. USB install is no longer supported, so everything goes over the network. HIGH.
  - https://developer.samsung.com/smarttv/develop/tools/additional-tools/vscode/connecting-to-tv-device.html
  - Manual route: `sdb connect <TV-IP>`. One 2025 forum post reports port 26101 closed and a 2023 model with sideloading blocked on newer firmware. Newer firmware may break sideloading (MEDIUM). https://forum.developer.samsung.com/t/unable-to-connect-via-sdb-on-qn65qn90dafxza-with-developer-mode-enable/39639
- **Certificates:** a Samsung certificate profile is required. Error 1010 is usually a certificate problem. The certificate must include the TV's DUID, so the TV must be registered at signing time. HIGH from the Samsung doc. The DUID detail is MEDIUM.
- **Remote debugging:** the web inspector works through Tizen Studio or the VS Code Debug Project. The tool page does not describe it in detail (not found). The Web Simulator behaves differently from the TV, so test on the TV.
- **Framework fit:**
  - Web (React or any SPA, packaged as a .wgt) is the native Tizen route.
  - flutter-tizen is maintained by Samsung Research. Latest tag is 3.50.1-tizen.1.0.1, released 2026-12-01 (HIGH). Flutter apps are incompatible with 2020 and older TVs. https://github.com/flutter-tizen/flutter-tizen and https://api.github.com/repos/flutter-tizen/flutter-tizen/releases/latest
  - Tizen TV Flutter maturity (video playback, DRM) is unverified, so spike it early (LOW).
  - Compose Multiplatform has no Tizen target and React Native has no official Tizen target (LOW, not searched).
  - A web-based app (or a web build wrapped in Tizen) is the likely only low-effort path to Tizen if the main framework is not Flutter.

## 2. Android
(All from background knowledge, not web-verified. MEDIUM.)
- **Android Studio:** on the Mac, use the arm64 build. AVDs: Pixel phone, Pixel Tablet, and an Android TV (1080p/4K) image; emulate D-pad with the keyboard arrow keys.
- **Wireless adb to the TV:**
  - TV: enable Developer options, then Network debugging.
  - PC: `adb connect <TV-IP>:5555`. On Android 11+ there is a pairing code flow: `adb pair ip:port`.
  - Give the TV a DHCP reservation so the IP stays fixed.
- **Command-line observation:**
  - `adb exec-out screencap -p > s.png`
  - `adb shell uiautomator dump` for a UI tree
  - `adb shell input keyevent KEYCODE_DPAD_RIGHT` / `DPAD_CENTER` / `BACK` for D-pad input
  - scrcpy for mirroring and control; it works on TV over adb.
- **Real device vs AVD:** real TV hardware matters for video decode, HDR, and performance.

## 3. Apple (MEDIUM, background knowledge)
- **Requires the Mac:** Xcode, iOS simulator, macOS build and signing. Windows cannot build iOS or macOS.
- **Free Apple ID:** a real iPhone can run your own app with a 7-day certificate, a 3-app cap, and a rolling cap on new App IDs. SideStore/AltStore can refresh over wifi. Sources agree on 7 days and 3 apps; the "10 App IDs per 7 days" claim appears in one source only (LOW).
  - https://dev.to/1_king_0b1e1f8bfe6d1/how-ios-sideloading-actually-works-in-2025-dev-certs-altstore-and-the-eu-exception-1m2h
  - https://ipswdl.com/blog/?p=313
- **Paid account ($99/yr):** 1-year certs, TestFlight, no 3-app cap. Only needed if the 7-day refresh annoys you.
- **Headless Mac control (HIGH that these commands exist, not searched):**
  - `xcodebuild -scheme X -destination 'platform=iOS Simulator,name=iPhone 16' build`
  - `xcrun simctl boot|install|launch`
  - `xcrun simctl io booted screenshot x.png`
  - `xcrun simctl io booted recordVideo v.mp4`
- **PC to Mac:**
  - SSH is enough for builds. Enable Remote Login on the Mac.
  - VS Code Remote-SSH works for editing on the Mac.
  - Simulator UI needs Screen Sharing (VNC) or Parsec/AnyDesk; screenshots via simctl do not need a GUI session, but a booted simulator does need a logged-in user session.
- **Same repo, agent on each machine:** a Claude Code agent on each machine against the same Gitea remote, one branch per task. The Mac agent handles iOS/macOS builds and tests only. The `termic` peer pairing already visible in this environment (Mac peer) could coordinate this.

## 4. Letting the AI agent see and test the UI
- **mobile-mcp** (`@mobilenext/mobile-mcp`): iOS simulator and real device, Android emulator and real device. Tools: screenshot, element listing, tap, swipe, type keys, press buttons (HOME, BACK), screen recording, logs. TV is not mentioned (not found). Latest release 1.0.21, 2026-11-30. HIGH. https://github.com/mobile-next/mobile-mcp
- **Maestro:** latest cli-2.13.0, 2026-11-27 (HIGH). The Android docs cover emulators and devices over adb (iOS only as the counterpart). Android TV and D-pad support was not found in the docs, so assume it is unsupported or poorly supported and use `adb input keyevent` instead (MEDIUM). https://docs.maestro.dev/platform-support/android and https://api.github.com/repos/mobile-dev-inc/maestro/releases/latest
- **Web and desktop:** Playwright for the browser build (screenshots, keyboard events for D-pad emulation). Also usable against the Tizen web build in a desktop browser (MEDIUM).
- **Golden / screenshot tests per framework (MEDIUM):**
  - Flutter: `flutter test` golden files, headless, runs on any OS; a Linux CI runner is the stable reference for diffs.
  - Compose: Paparazzi/Roborazzi or Compose Preview screenshot tests (JVM, no device).
  - React Native: Jest snapshots (weak for visuals) or Maestro.
  - Web: Playwright screenshots.
- **TV focus testing:** hardest part is D-pad focus traversal. Cheapest check is an adb key script plus a uiautomator dump asserting the focused node.

## 5. Gitea Actions
- act_runner was renamed to **gitea/runner**; the binary is `gitea-runner`. Old URLs redirect. Homebrew has a `gitea-runner` formula with Apple silicon bottles. HIGH. https://gitea.com/gitea/runner/releases and https://formulae.brew.sh/formula/gitea-runner
- **macOS:** the docs describe a LaunchDaemon plist loaded with launchctl. https://docs.gitea.com/runner/next
- **Windows:** service support exists; host-mode labels such as `windows:host` are used. Host mode means no container isolation (MEDIUM). https://docs.gitea.com/1.20/usage/actions/act-runner
- **Hosting:** do not run runners on the Synology. Put a Linux runner on the PC (WSL/Docker) for web and Android builds, a host-mode runner on the Mac for iOS/macOS, and one on Windows for the desktop installer.
- **Distribution via Gitea:** attach APKs and installers to Gitea Releases (supported; MEDIUM, not searched). Obtainium can poll a Gitea release page as a source (MEDIUM, not searched).
- **Docs vs wiki:** keep docs in the repo as markdown (including CLAUDE.md/AGENTS.md). Agents read repo files for free, and wiki content lives in a separate git repo that agents rarely check out. MEDIUM, reasoning not sourced.
- **GitHub mirror:** Gitea push mirrors are supported (MEDIUM, not searched).

## 6. Distribution for personal use (MEDIUM)
- **Android TV:** Obtainium or sideload with `adb install`.
- **Tizen:** a signed .wgt installed over the network (see section 1). Re-sign when the certificate expires.
- **Windows:** an installer such as MSIX or Inno Setup.
- **iOS:** SideStore with a 7-day cert, or a paid account for TestFlight.
- **Web:** static files behind Traefik. Fits the existing homelab but needs Authelia or LAN-only access; note that exposing it publicly is a homelab limit requiring explicit permission.

## 7. Per-framework summary
| | Flutter | Compose MP | React Native | Web (+wrappers) |
|---|---|---|---|---|
| Android TV | Yes (needs focus work) | Yes | Via RN TV fork | Via WebView, weak |
| Tizen | flutter-tizen (Samsung), 2021+ TVs only | None found | None found | Native |
| iOS/macOS | Yes | Yes (iOS), desktop JVM | iOS yes, macOS separate | Browser only |
| Windows | Yes | Yes (JVM) | Separate lib | Electron/WebView2 |
| Agent testing | Goldens, headless | JVM screenshot tests | Weak visual | Playwright |
Framework-specific cells are LOW to MEDIUM and mostly unverified, except flutter-tizen.

## 8. Recommended setup checklist
1. Repo on Gitea, with docs, AGENTS.md and per-platform runbooks inside it.
2. PC: Android Studio, SDK, AVDs (phone, tablet, TV), scrcpy, Playwright, Node, Tizen Studio or the Samsung VS Code extension, and the chosen framework SDK.
3. Mac: Xcode, Android Studio (arm64), Homebrew `gitea-runner` as a LaunchDaemon, Remote Login on, and an agent checkout.
4. TV setup: DHCP reservations for the Android TV and the Samsung TV, wireless adb on one, Developer Mode and a certificate profile on the other.
5. Runners: Linux (on the PC), macOS (on the Mac), Windows (on the PC), never on the NAS.
6. Spike first: a "hello video" playing on both the real Android TV and the real Samsung TV before choosing the framework. Tizen is the gating risk.
7. Agent tooling: mobile-mcp plus adb scripts for Android and simctl for iOS, Playwright for web, and golden tests in CI.
8. Release flow: CI builds artifacts, attaches them to Gitea Releases, and Obtainium and SideStore pick them up.

---
# Fact-check

# Fact-check: "dev-setup" report (checked 2026-12-09)

## 1. Corrections

- **Tizen Studio is deprecated; the report's tooling picture is a generation old.** Tizen Studio 6.1 (2025-04) was the last release, and Samsung's notice names the VS Code extension as the primary IDE from Platform 10. Tizen SDK 10.0 (2025-11-04) officially supports macOS Sequoia and Ubuntu 24.04, not just "Sonoma (5.6)". flutter-tizen's own doc says "Support for Tizen Studio has ended with version 6.1". Checklist item 2 should read "Tizen VS Code extension + CLI", not "Tizen Studio or…". HIGH.
  - https://samsungtizenos.com/release-notes/tizen-sdk-10-0/
  - https://samsungtizenos.com/blog/tizen-development-environment-focused-on-vscode/
  - https://github.com/flutter-tizen/flutter-tizen/blob/master/doc/install-tizen-sdk.md
- **Tizen emulator: x86 emulators are deprecated for Tizen 10.0+** on every host, and they need VT-x/AMD-V. "Use a real TV" therefore applies to the Windows PC too, not only the Mac. HIGH. Same SDK 10.0 URL.
- **Maestro does support Android TV D-pad.** `pressKey` documents `Remote Dpad Up/Down/Left/Right/Center`, media keys and `Remote Menu` as Android TV keys. The report's "assume unsupported" is wrong. HIGH. https://docs.maestro.dev/api-reference/commands/presskey
- **mobile-mcp does handle Android TV.** The README is silent, but the source lists `DPAD_CENTER/UP/DOWN/LEFT/RIGHT` and says "the DPAD buttons move focus on Android TV". HIGH. https://github.com/mobile-next/mobile-mcp/blob/main/src/server.ts
- **"A Samsung certificate profile is required" is too strong.** jellyfin-tizen's README says to create a plain Tizen certificate, and to fall back to a Samsung one (Samsung account, DUID, install-permit) only if installation fails. MEDIUM. https://github.com/jellyfin/jellyfin-tizen
- **Apple's free-account limits are official, not LOW.** Apple states 10 App IDs, 3 devices, 3 apps per device, all expiring after 7 days. HIGH. https://developer.apple.com/support/compare-memberships/
- **Two Gitea doc URLs are dead.** `docs.gitea.com/runner/next` and `docs.gitea.com/1.20/usage/actions/act-runner` both return 404. Current docs are at https://docs.gitea.com/runner/. That page did not show the LaunchDaemon plist or Windows service text, so those two claims are unverified.
- **Obtainium has no "Gitea" source.** It has "Forgejo (Codeberg)" with a changeable host. That will probably work against Gitea's compatible API, but it is untested. MEDIUM. https://github.com/ImranR98/Obtainium/blob/main/lib/app_sources/codeberg.dart
- **Android TV adb:** Google's docs say retail Android TV does not listen on 5555 by default, and the documented route is an initial `adb tcpip 5555` over USB. The Android 11+ pairing flow is documented for phones and Wear. Which applies depends on the TV's OEM menu; the owner says remote adb already works. MEDIUM. https://developers.google.com/cast/docs/android_tv_receiver/debugging

## 2. Confirmed

- flutter-tizen 3.50.1-tizen.1.0.1 was published 2026-12-01. https://api.github.com/repos/flutter-tizen/flutter-tizen/releases
- flutter-tizen TV support is "Tizen 6.0 (2021) or later"; hosts listed are Linux, Windows and macOS x64 only (no arm64). https://github.com/flutter-tizen/flutter-tizen
- mobile-mcp 1.0.21 was published 2026-11-30. https://api.github.com/repos/mobile-next/mobile-mcp/releases
- Maestro cli-2.13.0 was published 2026-11-27. https://api.github.com/repos/mobile-dev-inc/maestro/releases
- The runner was renamed: repo `gitea/runner`, binary `gitea-runner`, v6.2.0 on 2026-12-05. The Homebrew formula `gitea-runner` (old name `act_runner`) has arm64 macOS bottles and a service block. https://formulae.brew.sh/formula/gitea-runner
- Samsung VS Code flow, "USB install no longer supported" and error 1010 are as described. https://developer.samsung.com/smarttv/develop/tools/additional-tools/vscode/connecting-to-tv-device.html
- A Samsung distributor certificate needs the TV's DUID and a Samsung account. https://developer.samsung.com/smarttv/develop/getting-started/setting-up-sdk/creating-certificates.html
- Jellyfin's official Tizen client is jellyfin-web wrapped as a .wgt, which supports "web is the native Tizen route" (same jellyfin-tizen URL).

## 3. Unverifiable

- Whether Tizen SDK 10 tools run natively on Apple silicon: not found. Only forum reports say the emulator fails on M1–M3.
- Whether newer Samsung firmware blocks sideloading: forum anecdotes only, no Samsung statement.
- "No Tizen target" for Compose Multiplatform and React Native: not checked.
- Gitea runner Windows service and `windows:host` label details.

## 4. Missed

- **Flutter on Tizen TV has a real video path.** `video_player_avplay` (Tizen TV only) supports DASH and PlayReady. Its limits matter for this app: `seekTo` lands on the nearest keyframe, only Cookie and User-Agent HTTP headers are passed, and it does not run on emulators. The README does not describe audio-track selection or subtitle handling, so pain points 8 and 9 need a spike. https://github.com/flutter-tizen/plugins/tree/master/packages/video_player_avplay
- **Google's Android CLI for agents** offers `android run`, `screen`, `layout`, `input` (gestures and key events), `emulator`, `preview` (Compose previews rendered to PNG without a device) and Journeys tests. It counts Claude among its agents and overlaps with the report's raw adb scripts. Version and TV behaviour were not checked. https://developer.android.com/tools/agents/android-cli
- **Xcode 26.3 ships an MCP bridge** (`xcrun mcpbridge`), added to Claude Code with `claude mcp add --transport stdio xcode -- xcrun mcpbridge`. It needs Xcode running with a project open, and macOS 26 for the agent features. Secondary sources only. https://www.infoq.com/news/2026/02/xcode-26-3-agentic-coding
- **LaunchDaemon vs simulator (my reasoning, unsourced):** the report recommends a LaunchDaemon runner and also says the simulator needs a logged-in user session. Those conflict; a per-user service (`brew services` without sudo) fits iOS jobs better.
- **Simulator name is stale:** the Homebrew bottles target macOS Tahoe, so the `name=iPhone 16` destination will likely not exist by default. Use `xcrun simctl list` to pick one.