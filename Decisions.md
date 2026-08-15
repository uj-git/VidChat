# VidChat Android — Decisions Log

## Calling: native WebRTC, Agora removed entirely
Keeping Agora would mean the app never actually uses the backend's own signaling system — calls would go through Agora's cloud instead of the offer/answer/ICE relay that was specifically built and debugged (including a real race-condition fix in call-state registration) on the backend. The entire point of that backend work is to be used by this app. Agora's dependency is removed from the project, not kept as a fallback or parallel option. This was a deliberate, confirmed decision, not a default.

## Group Chat: cut from v1, not deferred with a plan
The backend has no group chat (explicit v2 deferral in the backend's own `PRD.md`). Running the Android app's existing Group Chat screen against Firebase while every other feature moves to the real backend would create a confusing hybrid app — a real risk in an interview context ("is this feature using your backend or Firebase?"). Removed from the navigation graph; the existing code is left in place, not deleted, in case group chat is revisited once the backend supports it.

## Status/Stories: cut from v1, stronger reasoning than Group Chat
Group Chat is at least a planned backend feature (deferred). Status/Stories has no backend counterpart at all — it was never planned. Same treatment: removed from navigation, code left in place.

## Full identity model switch: phone number, not Firebase UID
The backend's entire identity model is phone-number-primary (see backend `Decisions.md`). The Android app's existing models are Firebase-UID-primary with a separate `number` field bolted on for chat lookup. This requires a genuine model rework across `UserData`, `ChatUser`, and everything downstream — not a field rename. Confirmed as necessary rather than working around it, since half-matching identity models would create subtle bugs in contact/message routing later.

## Single session-scoped WebSocket, replacing per-screen Firestore listeners
The backend deliberately multiplexes chat, typing, receipts, presence, and call signaling over one WebSocket connection and one message envelope (see backend `Decisions.md`'s reasoning on raw WebSocket over STOMP). The Android app's current realtime model — a `Flow` per repository wrapping a Firestore `addSnapshotListener` — has no equivalent "one connection, many concerns" concept. Building a single `WebSocketManager` (connect once at login, dispatch incoming messages by `type`) is the Android-side mirror of that same backend decision, not a new architectural idea introduced independently.

## Auth UI rework: phone + username + password, not email-first
The backend has no concept of email at registration — it's optional, added later via profile completion. The existing Android sign-up flow requires email as a first-class field. This needs a real screen redesign, confirmed as in-scope rather than something to work around by inventing a fake email server-side.

## `WebSocketManager` is a concrete singleton, not a `domain/repository` interface+impl
Every other feature follows `presentation/*ViewModel` → `domain/repository` interface → `data/repository/*Impl`, but `WebSocketManager` deliberately doesn't — it lives directly in `data/remote/websocket/` as a plain `@Singleton` class (same pattern as `TokenManager`), and owns its own DTO↔domain mapping (`SocketMessageDto` ↔ `SocketMessage`) internally rather than through a repository. Reasoning: it isn't a per-feature data source with one clear owning domain concept the way `ContactRepository` or `ChatRepository` are — it's shared session-scoped infrastructure that C2 (chat), C3 (typing), C4 (receipts), C5 (presence), and Phase D (calling) all consume directly and identically, per `Rules.md`'s "one connection, not per-feature" mandate. Wrapping it in a repository interface would need to name it after one feature when it serves five, or introduce an artificial `RealtimeRepository` domain concept that doesn't map to anything backend-side (the backend doesn't have a "realtime" resource, it has one `WebSocketConfig` handler). Don't retrofit this into the repository pattern later — it was a deliberate exception, not an oversight.

## Error surfacing: every screen renders its ViewModel's `Event`, via `ShowEventToast`
Repository failures were already correctly modeled as `Result.failure` → `Event<String>` on the ViewModel, but that `Event` was going unrendered on several screens — Profile looked like it "worked" (confirmed 200 with the right body in logcat) while actually failing to parse its response, with zero visible signal to the user. `ShowEventToast` (`LaunchedEffect(event) { Toast }`, consuming `Event.getContentOrNull()` once) is now the standard and is wired into Login, SignUp, Profile, and Contacts. New screens should wire it in from the start, not get retrofitted after someone notices a failure is invisible — see `Memory.md`'s bug #4 for the incident this came from.
