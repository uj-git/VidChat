# VidChat Android — Integration PRD

## What this is
Integrating the existing Android client (Kotlin, Jetpack Compose, Hilt, MVVM — clean layering already in place) with the real VidChatBackend, replacing Firebase as the source of truth for everything the backend now owns. This is a from-scratch data-layer rebuild wearing an existing UI, not a small swap — this PRD's scope was based on a full pre-integration audit of the codebase (superseded by `Memory.md`, which tracks current state as work progresses).

## Starting state (see `Memory.md` for current state — this section is the pre-integration baseline this PRD's scope was based on, not a live status)
100% Firebase at project start: `FirebaseAuth`, `FirebaseFirestore`, `FirebaseStorage` powered Auth, Profile, 1:1 chat, Group chat, and Status/Stories. No HTTP client and no WebSocket client existed anywhere in the project. The video call screen was UI-only — the Agora dependency was included but never instantiated; no real signaling or media existed.

## v1 Scope

### In scope — rebuild against the real backend
- **Auth**: registration and login rebuilt around phone number + username + password (not email-first), JWT stored securely, attached to every authenticated request.
- **Profile**: get/update own profile matching the backend's actual shape (phone primary, username immutable, email/displayName optional).
- **Contacts**: add (by username/phone/email), list, favorite, block, remove — wired to the real endpoints.
- **1:1 real-time chat**: rebuilt on a single session-scoped WebSocket connection (not Firestore snapshot listeners), with message history loaded via REST, typing indicators, delivered/seen receipts, and presence (online/last-seen) all surfaced in the UI.
- **1:1 audio/video calling**: built from scratch using native WebRTC (`google/webrtc` Android library), signaling entirely through the backend's own offer/answer/ICE relay over the same WebSocket connection used for chat. **Agora is removed, not kept as a fallback.**
- **Device token registration**: wire `PUT /users/me/device-token` (backend's push notification hooks are already stubbed and ready for this).

### Explicitly cut from v1 (not deferred with a plan — removed from the nav graph)
- **Group Chat** — no backend counterpart exists yet (the backend's own v2 deferral). Do not keep this running against Firebase in parallel with everything else moving to the real backend; that produces a confusing hybrid app. Remove from navigation; keep the code in place for a possible future revival once the backend supports it.
- **Status/Stories** — same treatment, stronger reasoning: this has no backend counterpart at all, not even a deferred one. Remove from navigation.

### Explicitly deferred (real, but not v1)
- Real FCM push delivery (the backend's own push hooks are stubbed too — this is a matched pair of gaps, not something to solve one-sided).
- TURN-server-dependent call reliability across restrictive networks (backend currently offers STUN only, by deliberate choice — see backend's `Decisions.md`).

## Non-negotiable constraints
- **Do not build any new feature against Firebase.** Firebase SDKs may remain in the project only as long as something still genuinely depends on them; don't add new Firebase-backed data flows anywhere, even temporarily "to move faster."
- **Phone number is the primary identity key everywhere**, matching the backend exactly — not Firebase UID, not email. This is a full rekey of the existing data models, not a relabeling.
- Do not silently expand scope. If Group Chat or Status seem trivial to wire up while working nearby, don't — they're cut for a documented reason, not forgotten.
