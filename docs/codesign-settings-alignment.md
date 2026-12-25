# TokiFonts settings / Codesign 0.2.2 alignment

Baseline: published Test.1 (independent Test APK). Reference: [TokiMusic 0.2.2](https://github.com/ichiyotsu/TokiMusic/tree/0.2.2/android/app/src/main/java/com/tokimusic/app/ui/settings), including AboutInfoCard, HiddenTestUnlock, design/testing section structure and neutral palette.

- About places the TokiFonts brand identity first, then version + Codesign Beta, build code and inline update check/progress/result. Startup update prompt, independent Test feed, license assets and repository linkage are retained.
- Design holds appearance mode and accent color followed by reduced motion. All native settings rows share the 64dp minimum height, 8dp segmented gap, 16dp inner inset, 12dp group gap. General remains an app-management area; global preview remains on settings index.
- Five intentional taps within the same 750ms inter-tap/2800ms total window unlock the local hidden Test entry at the end of Settings. Neither the palette quick action nor General exposes hidden dynamic color or visualization.
- Testing holds 25% / 50% / 75% / 100% exterior visualization, default 50%, persisted independently. Existing stored settings migrate unchanged. 100% is solid with faint shadow. Dynamic color applies only to accent roles.
- Page canvas is solid black or white including the startup window. Content fades remain a transparent edge treatment into that same solid canvas. Main nav, header, floating search/filter/subtitles share the same glass source and level; separate native popup remains readable and shape-clipped without an extra outline.
- No package identity, signing, model compatibility or root execution changes. Candidate only; release remains Test.1 until separately authorized.
