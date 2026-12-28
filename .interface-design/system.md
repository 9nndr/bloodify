# Bloodify Android — Interface Design System

> Synthesized following craft-first design-engineering principles (`interface-design`, `ui-ux-pro-max`, `astryx` semantic tokens, and `ui-moments` motion physics).

## Visual Identity
- **Mood:** Obsidian Crimson Editorial — deep velvet-black surfaces infused with a subtle arterial crimson glow from the active artwork.
- **Typography Pairing:**
  - Display / Headings / Track Stage Title: **Instrument Serif** (`serif-title.ttf`) for unmistakable editorial warmth.
  - UI / Body / Controls / Numerals: **Geist** (`geist-regular`, `geist-medium`, `geist-bold`) with crisp tabular numerals for durations and EQ frequencies.

## Semantic Tokens (`BloodifyTokens`)
| Token | Value | Role |
|---|---|---|
| `Canvas` | `#0A0809` | Deep obsidian root background |
| `CanvasGlow` | `#2B0A10` | Ambient radial crimson wash behind Home & Stage |
| `Surface1` | `#141012` | Elevated cards, Bento tiles, list sheets |
| `Surface2` | `#1E181B` | Active pills, chips, dialogs, palette overlay |
| `Glass` | `#CC141012` | Floating mini-player & bottom navigation bar |
| `BorderSubtle` | `#24FFFFFF` | Hairline dividers & glass edges |
| `Crimson` | `#E11D48` | Primary brand accent, active state, play progress |
| `CrimsonSoft` | `#FB7185` | Highlighted timestamps, lyric focus glow |
| `InkPrimary` | `#F8F4F5` | Primary high-contrast foreground |
| `InkSecondary` | `#B7ACB0` | Artists, metadata, inactive icons |
| `InkMuted` | `#7E7276` | Track durations, subtle labels |
| `Positive` | `#34D399` | Connected Spotify status, EQ active dot |
| `Warning` | `#FBBF24` | Soloist fallback notice, flashing-light warning |

## Spacing & Shape Scale
- Touch targets: minimum `48.dp` on all transport, row, and chip controls.
- Radii: `12.dp` (cards/Bento tiles), `18.dp` (mini-player/sheets), `24.dp` (full-stage album art), `999.dp` (chips/transport pills).
- Horizontal screen gutter: `16.dp`; card spacing: `12.dp`.

## Motion Moments (`ui-moments`)
- Spring press feedback (`scale 0.96f`, `dampingRatio = 0.72f`, `stiffness = 500f`).
- Live 3-bar animated equalizer indicator inside playing rows.
- Smooth animated seekbar progress rail along the top edge of the floating mini-player.
- Cross-fade + subtle vertical slide transitions between tabs and overlays (`Command Palette`, `Equalizer`, `Visualizer`).
