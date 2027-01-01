## Nova Browser v1.0.26

### shadcn/ui + DaisyUI Design System & Redesigned Floating Button
- **shadcn/ui Zinc Dark & Light Modes**:
  - **Dark Mode**: True Zinc-950 (`#09090B`) background, `#0F0F12` cards, `#18181B` muted surfaces, razor-sharp `1dp` Zinc-800 (`#27272A`) borders, and high-contrast signature white-on-black primary buttons (`#FAFAFA` / `#09090B`).
  - **Light Mode**: Clean Zinc-50 (`#FAFAFA`) canvas, crisp `#FFFFFF` cards, `#F4F4F5` muted surfaces, `1dp` Zinc-200 (`#E4E4E7`) borders, and sharp black-on-white primary buttons (`#09090B` / `#FAFAFA`).
  - **Incognito**: Pure matte carbon (`#050506` / `#101012`) with Zinc borders.
- **Redesigned Floating Button (Bottom Bar OFF)**:
  - Removed the ugly double gradient dot inside the collapsed circle!
  - Replaced with a crisp minimal **shadcn/ui `42dp` FAB circle** featuring a razor-sharp `↑` chevron (`KeyboardArrowUp`) and clean `1dp` border.
  - Drag anywhere smoothly (`graphicsLayer`, zero lag, saved position). When idle for 3s, snaps cleanly with spring animation to the `42dp` circle. Tap restores Bottom Bar; long-press or `⋯` opens Menu.
- **Clean Components**: Restyled cards, pills, `<TabsList>` segmented controls, Home search input (`14dp` rounded shadcn input), bottom dock, and tap VFX to crisp monochrome Zinc. Zero blur, zero neon, zero lag.
