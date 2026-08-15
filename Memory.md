# VidChat Android — Current State & Known Gotchas

Read this after `ANDROID_AUDIT.md` (the full detailed findings) — this is the condensed, action-oriented version plus anticipated pitfalls.

## Current state, condensed
- 100% Firebase-backed today: Auth, Profile, 1:1 Chat, Group Chat, Status all work against Firebase, none against the real backend.
- No HTTP client, no WebSocket client exist anywhere in the project.
- Video call screen is UI-only; Agora dependency present but unused.
- Architecture is genuinely clean (MVVM, Hilt, proper layering) — the rebuild is about the data layer and identity model, not the UI/architecture skeleton, which should mostly be preserved.

## Confirmed decisions (see `Decisions.md` for full reasoning — don't relitigate these)
- WebRTC, not Agora, for calling.
- Group Chat and Status/Stories cut from v1 (removed from nav, code kept).
- Full identity rekey to phone-number-primary.
- Single WebSocket connection/manager for chat, typing, receipts, presence, and calling.

## Anticipated gotchas, based on the real mismatches found in the audit

**1. Two different auth transports — don't build one client assuming it covers both.** REST wants the JWT as an `Authorization` header; the WebSocket wants it as a `?token=` query parameter at connection time. These need separate handling, not a single "attach auth" function reused blindly.

**2. `Long userId` is not a lookup key.** It exists in `AuthResponse` and should be stored, but every actual lookup (contacts, messages, presence) happens by phone number in the real DTOs. Don't build contact/message logic around the numeric ID out of habit from the old Firebase-UID-centric model.

**3. Timestamp format mismatch.** Old Firestore messages stored time as a stringified `Calendar` object (locale-dependent, not reliably sortable). The backend uses proper `Instant`/ISO-8601. Any new or reworked message model needs a real instant type — don't carry the old string-timestamp pattern into new code even by accident/copy-paste from the old repository implementation.

**4. Server-authoritative delivery state.** `DELIVERED` is never something the client sends — it's an automatic server response to successful routing. Building client logic that tries to set/compute this will conflict with what the server actually sends and produce confusing, inconsistent UI state.

**5. No STOMP client will work here.** If a WebSocket library defaults to or assumes STOMP-over-SockJS (some Android WebSocket/STOMP libraries do), it will not connect correctly to this backend's raw `WebSocketConfig` handler. Use a plain WebSocket client (OkHttp's `WebSocket`, for instance).

**6. Don't trust that code compiling means it's correct against the real backend.** The backend side of this project lost real time repeatedly to code that looked right but wasn't what was actually running/matching reality (see the backend's own `Memory.md` for its specific list). The general lesson transfers: after building each phase, verify against the actual running backend and real DTO shapes (check the backend source or the Postman collection directly), don't assume a shape from memory or documentation alone — docs and reality can drift.

## Ground truth references
- Exact request/response shapes: the backend's actual controller/DTO source, and `VidChatBackend.postman_collection.json` — treat these as more authoritative than this document's summaries if they ever conflict.
- Backend's own `PRD.md`, `Decisions.md`, `ARCHITECTURE.md` — for understanding *why* the backend behaves the way it does, when something here doesn't fully explain it.
