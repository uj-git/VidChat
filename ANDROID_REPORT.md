# VidChat Android: calls, FCM and real-time chat (2026-11-28)

**Branch:** `feature/android-calls-fcm`, branched from `feature/new-flow` @ `733227e`. Steps 0–4 are one commit each, plus two fixes found while testing on devices.
**Backend:** VidChatBackend `main` @ `61fe93c`, unchanged. Run locally as the jar against Postgres 16, Mongo 7 and Redis 7 in Docker. `FIREBASE_CREDENTIALS_PATH` was not set (see "Not verified"), TURN was not configured (STUN only), and the ring timeout was the default 45 s.
**Devices:** A = `10BD851M49001N8` (vivo V2153, Android 14) logged in as `qc_alice` / 9100000001. B = `SH5GLD25IB191003` (LAVA LXX516, Android 15) logged in as `qc_bob` / 9100000002. A third user, `qc_carol` / 9100000003, was driven from a Node WebSocket client (busy and push-woken calls). Both phones reached the backend through `adb reverse tcp:8080 tcp:8080` and shared one Wi-Fi network, so media went peer to peer on the LAN.
**Evidence:** `qa-evidence/calls/` (screenshots prefixed by step, `s0_`…`s5_`) and `backend_signaling_excerpt.txt` (server call/push/connection log lines).
**Unit tests:** 39, all passing: `CallManagerTest` (18), `WebSocketManagerTest` (11), `ChatOutboxTest` (5), `ReconnectPolicyTest` (3), `MergeMessagesTest` (2).
**Build:** `clean assembleDebug assembleRelease testDebugUnitTest` succeeds. The only warnings are two pre-existing deprecations in `Theme.kt`. The APK went from 243 MB to 65 MB once Agora was removed.

## Results

| Feature | Works/Broken | Evidence |
|---|---|---|
| **0. Stabilise** | | |
| System Back in a chat leaves the chat (conversation no longer wiped) | Works | `s0_A_system_back_leaves_chat.png` |
| Logout clears the back stack; Back afterwards exits the app with no 401 | Works | `s0_A_after_logout.png`; the launcher was top after Back |
| 401 on an authenticated REST call → session cleared → Login | Works | A stale token from an earlier JWT secret: `/users/me` returned 401 and both phones landed on Login |
| 401 at the WebSocket handshake → session cleared → Login | Works | Backend restarted with a new secret: "handshake rejected with 401; ending the session" on both, then Login |
| `BASE_URL`/`WS_URL` from BuildConfig, debug `http://localhost:8080`, override via `vidchat.debugBaseUrl` | Works | Generated BuildConfig; release is `https://…` and the build refuses `http` |
| Cleartext only in debug | Works | Merged release `network_security_config` has `cleartextTrafficPermitted="false"` |
| Status tab hidden; Status and Group code removed; tabs read "Chats"/"Profile" | Works | `s0_A_back_from_chat_lands_on_chats.png` |
| JWT not written to logcat | Works | The WS URL is logged as `?token=<redacted>`; HTTP logging is off in release |
| **1. WebSocket layer** | | |
| Auto-reconnect, exponential backoff + jitter | Works | Backend stopped: retries at 765 → 1514 → 3272 → 5614 → 9686 → 18499 ms on A (different values on B), reconnecting once the backend was back |
| Reconnect on foreground | Works | Foreground during backoff → immediate retry; unit-tested |
| Reconnect on network change | Works (unit) / not isolated on device | `ConnectivityManager` callback → `retryNow()`. On device all traffic went through the USB tunnel, so toggling Wi-Fi didn't affect it |
| Never two sockets | Works (unit) | `WebSocketManagerTest`: old socket cancelled first; late callbacks ignored by generation |
| Socket closed cleanly 15 s after going to the background (unless a call holds it) | Works | Server: `Connection closed for 9100000002 (code=1000, Client disconnect)` 10 s after Home |
| ERROR frames surfaced by code | Works | `server ERROR CALL_NOT_FOUND …` logged; outbox reports the code; calls end with it |
| Incoming CHAT de-duplicated by id | Works (unit) | |
| Outgoing CHAT: client UUID, queued offline, resent with the same id | Works | Backend down → bubble shows the clock (`s1_B_pending_backend_down.png`); after restart Mongo has `_id 98395f1a…` and it was DELIVERED to A (`s1_A_received_after_both_reconnected.png`) |
| Queue dropped at session end | Works | **Found on device:** a message queued before a 401 was sent after the next login. Fixed and unit-tested |
| **2. Chat** | | |
| Chat both ways | Works | `s5_A_final_chat_both_ways.png`, `s5_B_final_chat_both_ways.png` |
| Ticks: clock → SENT → DELIVERED → SEEN | Works | One tick while B was away (`s2_A_one_tick_recipient_offline.png`), two after replay (`s2_A_two_ticks_after_replay.png`), SEEN on open |
| SEEN only when visible (list on screen and RESUMED) | Works | B's ticks turned SEEN live the moment A opened the chat (`s2_B_ticks_seen_live.png`); Mongo status `SEEN` |
| Offline replay on reconnect | Works | B offline → A sends → B foregrounds → message appears, unread 1 (`s2_B_chatlist_unread_after_replay.png`) |
| Typing (throttled send, auto-clearing display) | Works | `s2_B_header_typing.png` ("typing…"; back to "online" after send) |
| Chat list from `GET /conversations` (last message, unread count) | Works | `s2_A_chatlist_unread_badge.png` |
| Paged history (newest first, `since=` on reconnect) | Works | 60 seeded messages: page 0, then page 1 on scrolling to the top (`s2_A_history_paged_older_loaded.png`). **Found:** page 1 loaded before the initial scroll; fixed |
| Presence in the header; 403 shows nothing | Works | "online" / "last seen today at 16:14"; blocked peer shows only the number (`s5_A_blocked_one_tick_no_presence.png`) |
| **3. FCM** | | |
| POST_NOTIFICATIONS prompt (13+) | Works | `s3_B_post_notifications_prompt.png` |
| USE_FULL_SCREEN_INTENT check (14+) | Works | Granted on both phones; the app offers the Settings page if it isn't |
| `PUT /users/me/device-token` on login / start / onNewToken | Works | Token stored in Postgres for both users |
| `DELETE /users/me/device-token` on logout | Works | 204; column NULL; re-registered after the next login |
| Message push → notification → tap opens that chat | Works (client) | Foreground push → notification (`s3_B_message_notification_in_shade.png`) → tap → chat (`s3_B_notification_tap_opens_chat.png`) |
| Killed-app message push | Works (client) / FCM delivery not verified | Backend logged `[PUSH-STUB] … CHAT from 9100000001`. Process killed; launching with the tray notification's extras cold-started into the chat (`s3_B_cold_start_from_message_notification_opens_chat.png`) |
| Call push → phoneCall FGS + CallStyle full-screen notification + socket + replay | Works (client) | Killed app woke and showed "Incoming video call" once the server replayed (`s3_A_incoming_call_notification_shade.png`). Over the lock screen: `s3_B_fullscreen_incoming_over_lockscreen.png`. FGS types `0xC4` (phoneCall\|mic\|camera) after answering |
| **4. WebRTC calls** | | |
| Video call, both directions | Works | `s4_A_video_call_active.png`, `s4_B_video_call_active.png` (each shows the other's camera, own camera in PiP). ICE connected in about 100 ms |
| Audio-only call (no camera opened) | Works | Camera service: no clients; route earpiece; proximity lock held (`s4_A_voice_call_active.png`) |
| Mute / camera on-off / flip / speaker / end | Works | Mute shows "Unmute"; camera off → camera released and peer sees black (`s4_B_sees_A_camera_off_black.png`; **found:** peer froze on the last frame, fixed); flip (`s4_B_sees_A_rear_camera.png`); speaker → route `speaker`, proximity released |
| Audio mode/focus restored after the call | Works | `MODE_IN_COMMUNICATION` (owned by our PID) during the call, `MODE_NORMAL` after |
| ICE servers fetched before each call, TTL honoured | Works | `GET /calls/ice-servers` before each call (STUN only here: `ttlSeconds` null) |
| Reject | Works | A: REJECTED "Call declined" (`s4_A_call_declined.png`); B: DECLINED |
| Busy | Works | Carol called A mid-call → server `CALL_REJECT payload:"busy"`; A's call unaffected. Client-side busy (second call while ringing) unit-tested |
| Missed (45 s) | Works | Both ended MISSED at about 45 s (`s5_A_missed.png`, `s5_B_missed.png`) |
| Hang up from each side | Works | Caller hung up → callee REMOTE_HUNG_UP; callee hung up → caller REMOTE_HUNG_UP |
| Incoming call while the app is in the foreground | Works | **Found:** it only produced a heads-up; it now opens the call screen (`s4_B_incoming_video_foreground.png`) |
| Call screen opened while the call was still being set up | Works | **Found:** CallActivity closed itself on its first (Idle) frame; fixed |
| **5. Scenarios** | | |
| Block: blocked side sees nothing | Works | B blocked A: A's message got only SENT and B's list didn't change; presence hidden; A's call rang out "No answer" and B got no notification (`s5_A_blocked_call_missed.png`; server "blocked by callee, suppressed") |
| One side's app killed mid-call | Works | `am force-stop` on B → A ended PEER_DISCONNECTED within about 1 s (`s5_A_peer_killed_midcall.png`) |
| Callee app killed, then called from the app | Works (client) | Server "callee offline, ringing via push" → push relayed → replay → answered → video (`s5_B_killed_then_answered_video.png`) |
| Callee locked 5+ minutes, then called | Works as designed; does not ring without FCM | See below |

### Callee locked for 5+ minutes

B was killed to the background and locked at 17:19:06, with no battery-optimisation exemption. **The server did not think the socket was open.** The app had closed it cleanly at 17:19:16 (code 1000). At 17:24:51, after 5 m 45 s locked, A called. The server logged `callee offline, ringing via push` and `[PUSH-STUB] Would push to 9100000002`. B did **not** ring (`s5_B_locked_5min_not_ringing_push_stubbed.png`), because the backend sends no real push without Firebase credentials. That is the only missing link.

I then delivered that push's exact data map through the debug receiver. A broadcast lacks the high-priority FCM exemption, so Android 15 refused the foreground-service start (`ForegroundServiceStartNotAllowedException`). The fallback full-screen notification still woke the screen into the incoming-call UI over the lock screen (`s5_B_locked_5min_push_rings_fullscreen.png`). The server replayed the request, and the call connected (`s5_B_locked_5min_answered.png`).

**Found and fixed:** on that fallback path there was no ringtone or vibration. `CallActivity` now starts the service once it is visible (allowed, since the app is then TOP), and the phone vibrated for the 4.5 s until the decline (B was in vibrate mode).

## Not verified

- **Real FCM delivery** (killed-app message push, call push, the lock-screen case end to end). There was no Firebase service-account JSON for project `chat-app-89cc5`, so the backend only logged `[PUSH-STUB]`. Everything after delivery was tested by feeding the same data map into the same `PushHandler`. Not tested: Google delivering the message, FCM high priority in Doze, and the high-priority FGS-start exemption itself (only the fallback for when it's missing). To close this: set `FIREBASE_CREDENTIALS_PATH` and rerun the killed-app and 5-minute-lock cases.
- **TURN / different networks.** Both phones were on the same Wi-Fi, so ICE used host candidates. TURN credentials, their TTL during a long call, and symmetric NAT were not exercised. There is no ICE restart, so a call outlives neither a network switch nor an expired TURN credential.
- **Network-change reconnect on device.** Traffic went over the USB `adb reverse` tunnel, so toggling Wi-Fi didn't affect it. The logic is unit-tested.
- **Audio quality and echo.** The connection was verified; whether speech is audible was not checked by ear.
- **Bluetooth headsets.** The route prefers a headset when one is present, but none was attached.
- The 401 that ends a session is only triggered by the backend's real behaviour. A deliberately expired token (24 h) wasn't waited out; a token signed with a different secret took the same path.

## Backend issues (backend not changed)

1. **No server-side liveness check on WebSockets (risk; not reproduced with this client).** `PresenceHeartbeat` refreshes presence for every socket the server *thinks* is open, and nothing pings clients. A client that loses its network silently (Doze freeze, Wi-Fi drop without FIN) stays "online" until TCP gives up, which can take minutes. Meanwhile CHATs are written into the dead socket and acked DELIVERED, so no push is sent and there is no replay. CALL_REQUESTs ring nothing, and the call ends "missed". This app avoids the common case by closing its socket 15 s after backgrounding and pinging every 20 s, and it catches up via `GET /messages?since=` on reconnect, so no message is ever lost from view. A server-side ping/pong with a short timeout would close the gap for good.
2. **(Minor) Stale CALL_END produces ERROR.** If the caller's local 45 s timer and the server's "missed" race, the caller's own `CALL_END` arrives after the server has ended the call and gets `ERROR CALL_NOT_FOUND`. It's harmless (the client ignores errors for calls already ended), but CALL_END for a call that just ended could be accepted silently.

No contract mismatch with the README was found: every frame type, ERROR code path exercised, and the blocking rules behaved as documented.

## Environment notes

- `main` already contained `feature/new-flow` plus one `.gitignore` commit (`a3d5fda`), so it was not behind the branch the brief described.
- Docker Desktop stopped by itself at about 16:47 mid-test, taking Postgres, Mongo and Redis with it. Both phones' calls ended CONNECTION_LOST, which is correct behaviour, and the sockets reconnected once the containers and backend were restarted. That test was rerun.
- On the vivo, `uiautomator dump` hangs while video renders, and after reinstalls the app's logcat output was sometimes suppressed. Call-screen evidence is therefore screenshots plus server logs.
