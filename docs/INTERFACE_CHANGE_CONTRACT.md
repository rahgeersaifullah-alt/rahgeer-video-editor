# Interface-only change contract

This document defines the safe boundary for all future Rahgeer Video Editor interface work.

## Single interface entry point
- The editor's Compose presentation is owned by `app/src/main/java/com/rahgeer/videoeditor/interface/EditorInterface.kt`.
- Keep the existing Kotlin package name `com.rahgeer.videoeditor` so existing screen and feature call sites remain source-compatible.
- Future layout, spacing, typography, icon, color, responsive arrangement, preview chrome, timeline appearance, and button placement changes belong in this interface module.

## Protected feature layer
Do not implement editing behavior in the interface file. Keep feature behavior in its existing modules:
- Timeline and clip operations: `VideoCut.kt`, `TimelineMapping.kt`, and `Actions.kt`.
- Audio processing and export track preparation: `AudioEditor.kt` and `ExportAudioTracks.kt`.
- Text/subtitles: `TextOverlay.kt` and `Subtitles.kt`.
- Filters/transitions/export sizing: `VideoFilters.kt`, `Transitions.kt`, and `VideoExport.kt`.
- Project persistence: `ProjectStorage.kt` and `Project.kt`.

## Button contract
- Interface buttons must call existing feature callbacks; do not duplicate feature logic in Compose UI.
- A button must not be marked ready until its action is implemented and connected.
- Unimplemented tools remain visibly unavailable with a truthful explanation.
- Keep button labels and stable tool identifiers separate from visual styling where practical.

## Safe interface change checklist
1. Change only files under the interface presentation boundary for a visual-only task.
2. Do not change project JSON keys, clip models, export composition, media URI handling, or feature state.
3. Preserve existing callbacks and public composable signatures unless a deliberate compatibility adapter is added.
4. Run `testDebugUnitTest` and `assembleDebug`.
5. Compare the result in both phone and landscape layouts before claiming visual acceptance.

## Preservation promise
This refactor moves the current interface source file without rewriting its UI or changing feature behavior. It does not claim that future visual changes are automatically risk-free; every change still requires build and regression checks.
