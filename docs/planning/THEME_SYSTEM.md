# Aura-Cracker theme system (W6)

## Semantic tokens

Shared conceptual tokens (not shared CSS):

| Token | Purpose |
|-------|---------|
| surface / surfaceElevated | Panel backgrounds |
| textPrimary / textMuted | Body and labels |
| accentPrimary / accentSecondary | Actions, links |
| success / warning / danger | Status (never color-only) |
| hudLine | Borders, dividers |
| glowIntensity | Decorative glow (0 in Low-Stimulation) |

## Colorways

1. **CIRCE / Hades Watch** — volcanic ash + amber/teal command console
2. **Ghost in the Code** — cyan diagnostic terminal
3. **Terminal Kittie** — magenta/yellow playful terminal
4. **Night City** — neon magenta/cyan/yellow night HUD
5. **EVA Command** — purple + command green + orange alert

## Low-Stimulation mode

- Sets glow intensity to zero
- No scanline/noise decoration
- Same hierarchy and contrast targets

## Persistence

- **Android:** DataStore `theme_prefs` (`ThemePreferences`)
- **Web/Electron:** `localStorage` keys `aura-colorway`, `aura-low-stimulation`

## Implementation

- Android: `AuraColorway`, `ColorwayPalettes`, `AuraCrackerTheme`
- React: `[data-colorway]` CSS selectors in `index.css`, `ColorwayProvider`
