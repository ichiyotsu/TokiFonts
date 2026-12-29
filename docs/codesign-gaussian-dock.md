# Codesign Gaussian Dock — Test.2

Reference: https://github.com/ichiyotsu/Codesign/blob/686302044f6d086351a58e7d9ce2d71da0765263/docs/Codesign-Gaussian-Dock.md

- Native Haze 2.0.1 source-backed Gaussian blur; 16/32/48dp and opaque 100%, default P50. Edge overlays use a smooth mask of true Gaussian source blur, with explicit opaque surface/capsule fallback. No lens/refraction.
- Navigation 56dp; 48dp items, 4dp inset, safe system bottom; 24dp centered icon, no visual label (TalkBack label retained); existing independent action and wide-window rail retained. Drag and accessibility semantics retained.
- Independent secondary-title capsules only where meaningful (48dp, same 24dp outer inset, single measurement), all button heights 56dp, 24dp page margins, About still no redundant title. Existing catalogue refresh, CE and About improvements preserved.
- Build and tests do not demonstrate GPU blur or real-device frame performance; physical device acceptance remains outstanding.

- Next candidate: neutral 0.5dp onSurface rim (light .06/dark .10); subtle 1.5/1dp shadow, no directional rim. Toolbar height measured without absolute header padding.
