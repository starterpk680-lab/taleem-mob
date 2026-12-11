# App design (TaleemERP mobile)

The app follows the design handoff "TaleemERP Mobile" (`03-design-system.md`). The tokens and shared
building blocks live in `core/.../designsystem`:

- `Theme.kt` — exact colours (light and dark), the type scale and corner radii. `Tk` holds the raw
  tokens with the handoff's names (`Green600`, `Navy900`, `Gold400` …); `LocalTaleemColors` holds the
  extra colours Material has no slot for (success/warning/danger backgrounds, borders, gold, hero).
- `Kit.kt` — the components every screen is built from: `TCard` (white, 1px border, radius 16, no
  shadow), `Hero` (navy with grid and teal glow) + `HeroHeadline` (gold serif accent), `QuickTile`,
  `StatCard`, `Pill` (badges), `ChipRow`/`SelectChip` (navy when selected), `MarkToggle` (P/A/L),
  `SegmentedControl` (sliding thumb), `SegmentTile`, `StickyBar`, `LargeTitle`, `ScreenHeader`,
  `Avatar`, `DashedCard`, `DarkSummary`, `TextInput`, `SearchField`, `DayTile`.
- App frame (`app/.../home/HomeShell.kt`): `TaleemTabBar` (5 columns; a green pill glides under the
  active tab, the icon bounces, colours cross-fade; pages slide in from the side of the tapped tab) and
  `MoreMenu` (the rest of the menu as a dark grid, grouped like the website sidebar).

Motion: presses scale to 0.98 in 120 ms; chips, toggles and tiles cross-fade colours (160–200 ms);
the tab pill and segmented thumb use a soft spring; counts roll when they change.

Honesty rules still apply: no figure is shown that the server did not send (e.g. the student list shows
the father's name, not an invented fee status), and features the backend does not have (one-time code
sign-in, online fee payment) are not drawn.

## Fonts

Bundled in `core/src/main/res/font` (no download at start):

- Plus Jakarta Sans 400/500/600/700 — © The Plus Jakarta Sans Project Authors, SIL Open Font License 1.1.
- Instrument Serif Italic — © The Instrument Serif Project Authors, SIL Open Font License 1.1.

Only the Latin subset is bundled; Urdu text falls back to the phone's own font.
