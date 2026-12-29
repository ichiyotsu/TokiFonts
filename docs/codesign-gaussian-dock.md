# Codesign Gaussian Dock — Test.2

Reference: https://github.com/ichiyotsu/Codesign/blob/8146bea248e820422dfa5eed8b66a783c3a7b0bd/docs/Codesign-Gaussian-Dock.md

- Native Haze 2.0.1 source-backed Gaussian blur; 16/32/48dp and opaque 100%, default P50. Edge overlays use a smooth mask of true Gaussian source blur, with explicit opaque surface/capsule fallback. No lens/refraction.
- Navigation 72dp outer; 56dp items, 8dp inset (TokiMusic 0.2.2 actual geometry), safe system bottom; 24dp centered icon, no visual label (TalkBack label retained); existing independent action and wide-window rail retained. Drag and accessibility semantics retained.
- Independent secondary-title capsules only where meaningful (48dp, same 24dp outer inset, single measurement), all button heights 56dp, 24dp page margins, About still no redundant title. Existing catalogue refresh, CE and About improvements preserved.
- Build and tests do not demonstrate GPU blur or real-device frame performance; physical device acceptance remains outstanding.

- Next candidate: neutral 0.5dp onSurface rim (light .06/dark .10); subtle 1.5/1dp shadow, no directional rim. Toolbar height measured without absolute header padding.

- Measured upper chrome remains fully blurred until the last title/accessory edge, followed by a 24dp smooth fade. Long, overflowing secondary title scrolls slowly with text-only edge fade, static ellipsis in reduced-motion mode; short title never scrolls. Long held control expands at most 1.10×/1.08× with a near-critical .98 spring; no specular overlay.
