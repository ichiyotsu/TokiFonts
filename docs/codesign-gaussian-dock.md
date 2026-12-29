# Codesign Gaussian Dock — Test.2

Reference: https://github.com/ichiyotsu/Codesign/blob/5a5a404/docs/Codesign-Gaussian-Dock.md

- Native Haze 2.0.1 source-backed Gaussian blur; 16/32/48dp and opaque 100%, default P50. Edge overlays use a smooth mask of true Gaussian source blur, with explicit opaque surface/capsule fallback. No lens/refraction.
- Navigation 56dp; 48dp items, 4dp inset, safe system bottom; 24dp icon and 11sp label; existing independent action and wide-window rail retained. Drag and accessibility semantics retained.
- Existing two-line context headers only where meaningful, all button heights 56dp, 24dp page margins, About still no redundant title. Existing catalogue refresh, CE and About improvements preserved.
- Build and tests do not demonstrate GPU blur or real-device frame performance; physical device acceptance remains outstanding.
