# VidChat Android — Current State & Known Gotchas

## Current state, condensed
- **Phase A (networking foundation, auth, profile) is done and committed.** Retrofit/OkHttp/Moshi client with an `AuthInterceptor`, secure JWT storage, `POST /auth/register` + `POST /auth/login`, `GET/PUT /users/me`, identity rekeyed to phone-number-primary.
- **Phase B1 (Contacts) is done and committed.** Add/list/favorite/block/remove all wired against the real backend and verified end-to-end with two real registered accounts (2026-08-15) — add-by-phone, list, favorite toggle, block toggle, and remove all confirmed working in both directions, including persistence across a screen reload.
- **1:1 chat, Group Chat, and Status are still 100% Firebase-backed** — untouched since before Phase A. Their ViewModels still run Firestore listeners on `init` (Group Chat/Status are cut from the nav graph, but see gotcha #2 below — cut from nav does not mean the ViewModel never runs).
- **No WebSocket client exists yet** — Phase C1 (`WebSocketManager`) hasn't started.
- Video call screen is still UI-only; the Agora dependency is present but unused.
- Architecture remains clean (MVVM, Hilt, proper layering) — new backend-integrated features (Auth, Profile, Contacts) have followed the same shape as the original Firebase ones, per `Rules.md`.

## Confirmed decisions (see `Decisions.md` for full reasoning — don't relitigate these)
- WebRTC, not Agora, for calling.
- Group Chat and Status/Stories cut from v1 (removed from nav, code kept).
- Full identity rekey to phone-number-primary.
- Single WebSocket connection/manager for chat, typing, receipts, presence, and calling.
- Errors surface via `ShowEventToast` on every screen with a ViewModel `event` — never swallowed silently.

## Real bugs hit during Phase A/B1, and the actual fix
Found by running against the live backend, not by code review — keep this section growing as new phases turn up new ones.

**1. Infinite `GET /users/me` loop from `LaunchedEffect` placement.** `ProfileScreen` had `LaunchedEffect(Unit) { authViewModel.refreshProfile() }` placed *after* an early `return` gated on `inProgress`. While the fetch was in flight the composable returned before the effect ever entered composition; the instant `inProgress` flipped back to `false`, the effect mounted for "the first time," immediately refired the fetch, flipped `inProgress` back to `true`, and tore itself down again — forever (confirmed firing every ~300ms in logcat). **Lesson: a `LaunchedEffect` placed after a state-gated early return remounts every time that gate re-opens, not just once per screen entry. Put effects that should fire once above any early return keyed on state the effect itself changes.**

**2. Legacy Firestore listeners crash the app the instant Auth moved off Firebase.** `ChatListViewModel`/`StatusViewModel`/`GroupChatViewModel`/`SingleChatViewModel` all start a live Firestore listener in `init`. Once real backend auth replaced `FirebaseAuth` sign-in, `FirebaseAuth.currentUser` became permanently null, so Firestore's security rules reject every listener with `PERMISSION_DENIED` — uncaught, this propagates out of the `callbackFlow` and crashes the app immediately after login (ChatList is the home screen). Fixed with `.catch` on each flow, surfacing as an `Event` instead of crashing. **Lesson: Group Chat/Status being cut from the nav graph does not stop their ViewModels from running — `hiltViewModel()` calls at the `NavGraph` root instantiate them regardless of whether their screen is ever navigated to. Legacy Firebase code has to survive being merely unreachable, not actually never-invoked, until Phase E removes it.**

**3. Backend timestamp fields are not uniformly `Instant`.** `GET/PUT /users/me`'s `createdAt` is `java.time.LocalDateTime` (no offset, e.g. `2026-08-14T18:27:49.452306`) — messages/presence/socket envelopes use `Instant` (offset-bearing). `Instant.parse()` throws `DateTimeParseException` on the offset-less profile string. Fixed by retyping `UserProfileResponseDto`/`UserData.createdAt` to `LocalDateTime` and adding a dedicated `LocalDateTimeJsonAdapter`, registered alongside (not instead of) `InstantJsonAdapter`. **Lesson: check the actual backend DTO/entity source per field before picking a timestamp type — don't assume one instant type covers every timestamp just because most of them happen to.** (`Rules.md` previously claimed the backend uses `Instant` everywhere — corrected.)

**4. Errors were being caught but never shown.** Repository failures correctly surfaced as `Result.failure` → `Event<String>` on the ViewModel, but nothing ever rendered that `Event` — so profile load failures (including bug #3 above) were completely silent; the screen just showed blank fields with no error. Fixed with a `ShowEventToast` composable (`LaunchedEffect(event) { Toast }`, consuming `Event.getContentOrNull()` so it only fires once) wired into every screen with a ViewModel `event` — confirmed working afterward against real negative cases ("Invalid credentials", "Phone number already registered", "Username already taken"). **Going forward: wire `ShowEventToast` into any new screen from the start, don't wait to notice a failure is invisible.**

## Environment gotchas (this dev machine specifically)
**5. This machine has ~7.4GB RAM — two Android emulators cannot run concurrently.** Running two `Pixel_8_Pro_API_34`-class emulators alongside Android Studio, IntelliJ, the Gradle daemon, and the Spring Boot backend exhausts physical RAM (confirmed: <0.3GB free, Windows already deep into memory compression) and produces a repeating "Process system isn't responding" ANR on *both* emulators simultaneously — this is host memory starvation, not an app bug. Killing one emulator to free RAM does not un-wedge the other; it needs a cold restart too. **For two-account verification, use one emulator and switch accounts sequentially (register → log out → register/log in as the other) instead of two concurrent instances.**

**6. `gradle/libs.versions.toml` corruption self-resolved mid-session (2026-08-15).** A stray character appended to a version string (`coreKtx = "1.15.0"2`) broke TOML parsing and failed the Gradle build entirely (`Unexpected '2', expected a newline or end-of-input`). It cleared itself between a Read and a retry — most likely a stray keystroke in the editor caught and corrected live. Not a recurring pattern, but if `compileDebugKotlin`/`assembleDebug` fails with a TOML parse error, check this file for stray characters before assuming a real code regression.

## Ground truth references
- Exact request/response shapes: the backend's actual controller/DTO/entity source (repo at `C:\Users\uj777\OneDrive\Desktop\VidChatBackend`), and `VidChatBackend.postman_collection.json` — treat these as more authoritative than this document's summaries if they ever conflict. Bug #3 above is a direct example of why: assuming a shape instead of checking the source cost real time.
- Backend's own `PRD.md`, `Decisions.md`, `ARCHITECTURE.md`, `Memory.md` — for understanding *why* the backend behaves the way it does, when something here doesn't fully explain it.
