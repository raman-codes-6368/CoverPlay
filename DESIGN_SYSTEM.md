# CoverPlay design system

CoverPlay uses a graphite-first Material 3 Expressive system. Keep screen-level styling semantic: do not add one-off colors, surface fills, typography styles, or corner radii when an existing theme role or token is available.

## Design decisions

- **Foundation:** neutral graphite surfaces in dark mode and neutral cool-gray surfaces in light mode.
- **Accent behavior:** adaptive. The selected custom accent or Android wallpaper palette supplies Material primary/secondary/tertiary roles; it must not recolor the graphite surface ladder.
- **AMOLED:** preserve the pure-black background and progressively raised container ladder.
- **Glass:** subtle by default. Use restrained tint, lower blur intensity, and quiet edge highlights. Video overlays may remain more opaque where legibility requires it.
- **Typography and motion:** preserve the existing user-selectable font, font scale, and expressive/standard motion settings.

## Semantic color roles

| Use | Compose role |
|---|---|
| App canvas | `MaterialTheme.colorScheme.background` |
| Main text/icons | `onBackground` / `onSurface` |
| Standard cards and panels | `surfaceContainer` |
| Low-emphasis containers | `surfaceContainerLow` |
| Raised cards and menus | `surfaceContainerHigh` |
| Strongly raised/selected neutral containers | `surfaceContainerHighest` |
| Main actions | `primary` / `onPrimary` |
| Supporting actions | `secondary` / `onSecondary` |
| Accent emphasis | `tertiary` / `onTertiary` |
| Quiet dividers | `outlineVariant` |
| Strong boundaries | `outline` |

For palette-aware custom components, use `LocalAppUiSettings.current.palette` and the semantic `PaletteSet` fields. Do not mix hardcoded dark colors into light-mode components.

## Contrast rules

- Use `on*` roles for text and icons placed on corresponding Material fills.
- Use `Color.forWhiteContent()` only when a fill specifically needs white foreground content.
- Use `Color.withContrastOn(background)` for custom foregrounds that must be corrected against a known background.
- Never assume that darkening a foreground is always the correct contrast correction; choose the nearer valid black/white direction.
- Keep meaningful text at a 4.5:1 target where practical; large text and non-text graphics may use their applicable accessibility thresholds.

## Shapes and spacing

Use `CoverPlayShapes` for stock Material components and `CoverPlayTokens`, `CoverPlayShapeTokens`, `CoverPlaySpacingTokens`, and `CoverPlayDimens` for custom components. If a new repeated shape or spacing value is needed, add a named token rather than scattering a literal.

## Customization compatibility

Theme mode, AMOLED mode, dynamic wallpaper color, custom accent color, contrast level, font family, font scale, seekbar style/thumb, floating navigation, and existing glass/video effects remain user-controlled. Do not replace these settings with fixed visual values.
