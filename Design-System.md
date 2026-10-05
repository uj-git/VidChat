# VidChat Android — Design System

The single reference for colour, type, spacing and shape in this app. Four token
files under `app/src/main/java/com/umang/chatapp/ui/theme/`:

| File | Owns |
| --- | --- |
| `Color.kt` | the palette, the `Opacity` steps, and the extended `VidChatColors` roles |
| `Type.kt` | the full M3 type scale and the app font family |
| `Dimens.kt` | `Spacing`, `Radius`, `IconSize`, `ComponentSize`, `Elevation`, `BorderWidth` |
| `Shape.kt` | the M3 `Shapes` set plus the two asymmetric chat-bubble shapes |
| `Theme.kt` | binds all of the above into `ChatAppTheme` and exposes `VidChatTheme.colors` |

## The one hard rule

**No screen may contain a colour literal, a `.sp` literal, or a `.dp` literal.**

- Colour literals (`Color(0xFF…)`) exist **only** in `Color.kt`. `res/values/colors.xml`
  mirrors a handful of them for the cold-start window theme, which Compose cannot
  style — keep the two in sync.
- `.sp` exists only in `Type.kt`. Screens pass `MaterialTheme.typography.<role>`.
- `.dp` exists only in `Dimens.kt` and `Shape.kt`. Screens pass `Spacing.Default`,
  `IconSize.Large`, and so on.
- `Color.Transparent` at a call site is fine — it means "no colour", not a colour choice.

Why it's worth the discipline: before this, "the brand colour" was spelled four
different ways across the app (`0xE6D1C021`, `0xFFD8D801`, `0xFFC4C43B`,
`0xFFD1C021`) and nothing had a name, so changing the theme meant a hex-by-hex
sweep with no way to tell a miss from a deliberate variation.

## Brand

**Primary: Sky Blue. Secondary: White.**

Sky Blue (`SkyBlue500`, `#0EA5E9`) is the brand anchor — it carries top bars,
primary buttons, outgoing message bubbles, the selected nav item and all focus
states. White is the secondary: surfaces, cards, the auth form card, and
on-primary content. The neutral ramp is a cool slate, chosen so greys sit
alongside Sky Blue without reading as a second, muddier hue.

Teal (`Teal500`) is the tertiary accent. It isn't used on any screen today; it's
there so a third accent doesn't get invented ad hoc later.

## Reading a colour

Two sources, in this order of preference:

1. **`MaterialTheme.colorScheme.*`** — for anything Material already has a role
   for: `primary`, `surface`, `onSurfaceVariant`, `error`, `outlineVariant`, …
   Every role is assigned explicitly in `Theme.kt`, including the
   `surfaceContainer*` family, so no baseline Material purple can leak in
   through a component default nobody set by hand.
2. **`VidChatTheme.colors.*`** — for roles Material has no slot for. These are
   VidChat concepts, not Material ones:

   - `topBarContainer` / `onTopBarContainer` / `onTopBarContainerMuted`
   - `authGradientTop` / `authGradientBottom` / `onAuthGradient` / `onAuthGradientMuted`
   - `bubbleOutgoing` / `onBubbleOutgoing` / `bubbleIncoming` / `onBubbleIncoming` / `bubbleBorder` / `bubbleTimestamp`
   - `success` / `onSuccess` / `warning` / `favoriteActive` / `iconMuted`
   - `online` / `offline` *(defined for Phase C5; nothing renders them yet)*
   - `callBackdrop` / `callSurface` / `onCallBackdrop` / `onCallBackdropMuted` / `callControlIdle` / `callControlActive` / `callEndAction` / `onCallEndAction` / `callOverlayScrim`
   - `navBarContainer` / `navItemSelected` / `navItemUnselected` / `navIndicator`
   - `avatarRing` / `blockingScrim` / `storyBackdrop` / `storyProgressActive` / `storyProgressTrack`

Adding a new need means **adding a role**, not reaching into the palette. If a
screen wants `SkyBlue300` directly, that's the signal a role is missing.

## Dark theme

Both schemes are hand-authored; `LightVidChatColors` / `DarkVidChatColors` are
exhaustive mirrors of each other, so every role resolves in both. Two
deliberate exceptions:

- **The in-call chrome is dark in both themes.** Video reads better against it
  and it's what every other calling app does. That's what the `call*` roles are
  for — they don't flip.
- **Dynamic colour (Material You) is off.** `ChatAppTheme` no longer takes a
  `dynamicColor` flag at all. See `Decisions.md` for why.

`res/values-night/themes.xml` mirrors the dark scheme for the cold-start window.

## Type scale

One family (`AppFontFamily = FontFamily.SansSerif`) for everything — swapping in
a bundled font later is a one-line change. The full M3 scale is defined; the
roles actually in use:

| Role | Where |
| --- | --- |
| `displaySmall` | auth headline |
| `headlineSmall` | section titles, profile name, empty-state titles |
| `headlineMedium` | remote participant name in-call |
| `titleLarge` | top app bar titles |
| `titleMedium` | chat header name, primary button, list row name |
| `titleSmall` | contact / conversation row name |
| `bodyLarge` | message text, field input, field values |
| `bodyMedium` | subtitles, field labels |
| `bodySmall` | row secondary line |
| `labelLarge` | text buttons, footer links |
| `labelMedium` | nav labels, call control labels, field label-above-value |
| `labelSmall` | timestamps, badges, PiP caption |

`FontWeight` at a call site is allowed only to emphasise within a role; sizes
never are.

## Spacing

4dp grid. `Spacing.ExtraSmall` (4) through `Spacing.Massive` (56), with
`Spacing.Default` (16) as the standard screen gutter and `Spacing.Medium` (12)
as the standard list-item gutter.

`ComponentSize` holds footprints that are part of the design rather than the
content: avatar sizes, button heights, the PiP window, call control diameters.
It also holds the two bubble-width fractions — `BubbleMaxWidthFraction` (0.82)
and `BubbleGutterFraction` (0.18), which must sum to 1 because `Row` normalises
weights and a lone weighted child would fill the whole row.

## Shared components

`presentation/common/components/` — reach for these before writing a new one:

| Component | File | Notes |
| --- | --- | --- |
| `UserAvatar` | `CommonComponents.kt` | circular; falls back to initials on `primaryContainer` rather than an empty ring (profile images aren't backend-wired yet, so the fallback is what's actually on screen) |
| `ConversationRow` | `CommonComponents.kt` | avatar + name + optional subtitle + optional trailing slot; shared by the chat list and status list |
| `EmptyState` | `CommonComponents.kt` | the standard icon + title + nudge placeholder |
| `SectionTitle` | `CommonComponents.kt` | screen-level section heading |
| `CommonProgressBar` | `CommonComponents.kt` | blocking scrim + indicator |
| `CommonDivider` | `CommonComponents.kt` | `HorizontalDivider` on `outlineVariant` |
| `ShowEventToast` | `CommonComponents.kt` | required on every screen with a ViewModel `event` — see `Decisions.md` |
| `MessageBubble` | `ChatComponents.kt` | asymmetric shape, delivery ticks, optional leading avatar |
| `MessageInputBar` | `ChatComponents.kt` | pill composer + circular send, disabled while blank |
| `Instant?.toClockTime()` | `ChatComponents.kt` | timestamps in the viewer's own zone |
| `AuthScaffold` / `AuthTextField` / `AuthPasswordField` / `AuthPrimaryButton` / `AuthFooterLink` | `auth/AuthComponents.kt` | the shared Login/SignUp chrome |

`MessageBubble` and `MessageInputBar` live in the shared package specifically so
Group Chat doesn't have to import Single Chat's internals — it used to import a
`ReplyBox` straight out of `SingleChatScreen.kt`.
