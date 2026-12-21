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

## Phase 12 — supplied reference layout

The landscape editor workspace follows the supplied Rahgeer reference composition: a persistent left tool rail; a dominant preview with the radial Media/Effect/Layer/Audio/REC hub to its right; and the multi-track timeline spanning the full workspace below both. The bottom editing toolbar and top project actions remain in their existing positions. This is a presentation/layout change only: it reuses the existing preview, playback, timeline, tool-panel, save, and export composables and does not change project serialization or media processing.

The supplied reference is a visual target, not evidence that every displayed control is implemented. Keep each control connected only to its existing supported action; incomplete features must remain clearly marked as unavailable rather than pretending to work. Validate with unit tests, debug assembly, and landscape device review before calling the interface finished.

## Phase 13 — isolated interface preferences

- Added a compact-layout preference stored in the dedicated `rahgeer_interface` SharedPreferences namespace, not in project JSON or clip state.
- The Settings gear opens the Interface Settings panel. Its compact switch changes only the landscape tool-rail width, radial hub width/diameter, and bottom toolbar height.
- The preference survives app restarts and does not rewrite saved projects or media settings.
- Added a dedicated Redo action beside Undo in the radial quick controls.
- The normal spacious layout remains the default and follows the supplied reference proportions.
