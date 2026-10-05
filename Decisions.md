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

## Design system: tokens in four files, zero colour/size literals in `presentation/`
The app had no design system — it had four different spellings of what was evidently meant to be one brand colour (`0xE6D1C021` on three top bars, `0xFFD8D801` on the selected nav item, `0xFFC4C43B` in the auth gradient and incoming bubbles, `0xFFD1C021` on the favourite star), plus `Color.LightGray`/`DarkGray`/`Gray`/`Red`/`Black` scattered as semantic stand-ins, and a `Typography` block with exactly one role defined (`bodyLarge`) next to screens hardcoding `fontSize = 25.sp` and `35.sp`. Nothing had a name, so "change the theme" meant a hex-by-hex sweep with no way to distinguish a miss from a deliberate variation.

Now: `ui/theme/Color.kt` (palette + `Opacity` + extended roles), `Type.kt` (full M3 scale), `Dimens.kt` (`Spacing`/`Radius`/`IconSize`/`ComponentSize`/`Elevation`/`BorderWidth`), `Shape.kt`, wired together in `Theme.kt`. Colour literals exist only in `Color.kt`; `.sp` only in `Type.kt`; `.dp` only in `Dimens.kt`/`Shape.kt`. Full reference in `Design-System.md`; the rule is in `Rules.md`.

The part worth not relitigating: the extended-role layer (`VidChatTheme.colors`) is deliberately **not** optional sugar. Chat bubbles, the in-call chrome, the story progress bar and the nav bar are VidChat concepts with no M3 `ColorScheme` slot, and without named roles for them the only way to express them is a raw palette reference at the call site — which is exactly how hardcoded colours grow back. A screen reaching for `SkyBlue300` directly is the signal that a role is missing, not that the rule is inconvenient.

## Brand: Sky Blue primary, White secondary — and Material You turned off
Sky Blue (`#0EA5E9`) as `primary`, White as `secondary`, cool slate as the neutral ramp, Teal held in reserve as `tertiary`. Replaces the previous olive/yellow-green palette.

`ChatAppTheme` previously defaulted `dynamicColor = true`, which meant that on any Android 12+ device — i.e. the actual target — `dynamicLightColorScheme(context)` replaced the entire scheme with wallpaper-derived colours and the app's own palette was dead code. **The `dynamicColor` parameter is removed outright, not defaulted to `false`.** Leaving it as a flag invites someone to flip it back and silently discard the brand; a chat app whose primary colour is whatever the user's wallpaper happens to be has no brand. Both schemes are hand-authored instead, including the `surfaceContainer*` family, so no baseline Material purple can leak through a component default (`AlertDialog` reads `surfaceContainerHigh`, `NavigationBar` reads `surfaceContainer` — neither was being set before).

Consequence to remember: anything that *should* follow the device instead of the brand now has no mechanism to. Nothing currently needs that.

## In-call chrome stays dark in both themes
The `call*` roles in `VidChatColors` resolve to the same dark values in light and dark mode. Video reads better against a dark surround and it matches every other calling app; a light-mode call screen would be actively worse, not just inconsistent. This is why those roles exist as their own set rather than being expressed as `surface`/`onSurface` — don't "fix" them to follow the theme later.

## `MessageBubble`/`MessageInputBar` moved to `presentation/common/components`
`GroupChatScreen` imported `ReplyBox` directly out of `SingleChatScreen.kt` — a screen reaching into another screen's internals, which meant making that composable private (the obvious cleanup) broke the build. Both the bubble and the composer now live in `common/components/ChatComponents.kt` and are shared. Group Chat is still cut from v1 scope per `PRD.md`; this is a layering fix, not a resurrection of the feature.

## Error surfacing: every screen renders its ViewModel's `Event`, via `ShowEventToast`
Repository failures were already correctly modeled as `Result.failure` → `Event<String>` on the ViewModel, but that `Event` was going unrendered on several screens — Profile looked like it "worked" (confirmed 200 with the right body in logcat) while actually failing to parse its response, with zero visible signal to the user. `ShowEventToast` (`LaunchedEffect(event) { Toast }`, consuming `Event.getContentOrNull()` once) is now the standard and is wired into Login, SignUp, Profile, and Contacts. New screens should wire it in from the start, not get retrofitted after someone notices a failure is invisible — see `Memory.md`'s bug #4 for the incident this came from.
