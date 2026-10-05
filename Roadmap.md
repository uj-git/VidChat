# VidChat Android — Build Roadmap

Ordered so each phase's infrastructure is reused by the next, same principle as the backend's own roadmap (chat infrastructure before calling, because calling reuses it).

## Phase A — Networking foundation + Auth
### A1. Networking layer
HTTP client with an `AuthInterceptor` (attaches JWT), secure token storage (Keystore/EncryptedSharedPreferences). This is the foundation every other phase depends on.

### A2. Auth screens rebuilt
Replace `FirebaseAuth`-based register/login with calls to the backend's `POST /auth/register` and `POST /auth/login`, using the phone+username+password shape — not the existing email-first flow. Store the returned JWT via A1's secure storage.

### A3. Profile rework
`GET/PUT /users/me` wired in, `UserData` model rekeyed to match the backend's actual shape (phone primary, username immutable, optional email/displayName).

## Phase B — Contacts
### B1. Contact screens wired to real endpoints
Add (by identifier), list, favorite, block, remove — all against the real backend, replacing whatever contact-adjacent logic (if any) currently exists.

## Phase C — Real-time chat (build this fully before Phase D — calling reuses it directly)
### C1. WebSocketManager
Single connection, established once after login, token passed as `?token=` on the connection URL. Dispatches incoming `SocketMessage`s by `type` to whichever ViewModel is listening. **This exact manager gets reused as-is for call signaling in Phase D** — build it generically, not chat-specific.

### C2. Message send/receive + history
Replace `ChatRepositoryImpl`'s Firestore logic with: sending via the WebSocket manager (C1), loading history via `GET /messages/{peerPhoneNumber}`, and rendering incoming `CHAT` type messages routed through C1.

### C3. Typing indicators
Send/receive `TYPING` type messages through the same C1 manager.

### C4. Delivered/Seen receipts
Render `DELIVERED` (server-generated, arrives automatically) and send/render `SEEN` (client-sent when a message is actually viewed) in the chat UI.

### C5. Presence
`GET /presence/{phoneNumber}` for on-demand lookups, plus live presence updates if the backend pushes them over the WebSocket — check the actual message types the backend sends for this before assuming a shape.

## Phase D — 1:1 Audio/Video Calling (only after Phase C is complete and tested)
### D1. WebRTC integration
Add the `google/webrtc` Android library, set up `PeerConnectionFactory`. Remove the Agora dependency entirely at this point, not before (keep the old, non-functional Agora screen as a visual reference until the real one works, then delete it).

### D2. ICE server fetch
`GET /calls/ice-servers` at call start, feed the result into the WebRTC peer connection config.

### D3. Signaling wired through C1's WebSocketManager
`CALL_REQUEST`, `CALL_ACCEPT`, `CALL_REJECT`, `OFFER`, `ANSWER`, `ICE_CANDIDATE`, `CALL_END` — all sent/received through the exact same manager built in Phase C, not a new connection or new dispatch mechanism.

### D4. Real call UI
Replace the current fake state (`remember { mutableStateOf() }` toggles, static "Connecting..." label) with real state driven by actual signaling progress and real local/remote media surfaces. Mute/camera buttons actually affect the real `MediaStream`.

### D5. Disconnect/call-end handling
Handle the app backgrounding, network drops, and explicit `CALL_END` messages — clean up the WebRTC peer connection and reset call UI state correctly in all three cases.

## Phase U — Design system + UI pass (done; ran out of band)
Not originally in this roadmap — slotted in after C2 because every later phase adds UI, and adding it on top of four conflicting hardcoded brand colours would have multiplied the problem. Token files under `ui/theme/` (`Color.kt`, `Type.kt`, `Dimens.kt`, `Shape.kt`), Sky Blue primary / White secondary, Material You removed, every screen rebuilt on the tokens, shared components extracted to `presentation/common/components/`. See `Design-System.md`.

Phases C3–C5 and D4 should now *consume* this rather than restyle anything: typing indicators, receipts and presence all have roles or components waiting for them (`online`/`offline`, `bubbleTimestamp`, `MessageBubble`'s delivery ticks).

## Phase E — Cleanup
### E1. Remove Group Chat and Status from navigation
Per `PRD.md` — pull from the nav graph, leave the code in place, don't delete.

### E2. Remove dead Firebase code
For every feature now fully backed by the real backend, remove or clearly disable the old Firebase repository implementation — no feature should have two live data sources (see `Rules.md`).

### E3. Device token registration
Wire `PUT /users/me/device-token` — this can be built and tested now even though real FCM delivery is deferred; the backend's push hooks are already stubbed and ready to receive it.

## What "done" looks like per phase
Same standard as the backend: verified against a real running backend instance with two real authenticated devices/emulators, positive and negative cases both, before moving to the next phase — not "the code looks right."
