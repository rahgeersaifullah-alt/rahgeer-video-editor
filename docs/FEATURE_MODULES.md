# Rahgeer Video Editor — Feature Module Boundaries

This file is the incremental refactoring plan. Existing working code is preserved; features are extracted one at a time and validated before the next extraction.

## Rules
1. One feature owns its implementation in a focused Kotlin source file (or a small, named group of files when UI and engine responsibilities differ).
2. UI files should dispatch user actions; parsing, timing, media processing, storage, and export logic belong to feature files.
3. Shared state stays in EditorCtx only when multiple features genuinely need it. Feature-specific algorithms must not be placed in EditorUi.kt or ToolPanel.kt.
4. Keep the current package and public/internal function signatures stable during extraction to avoid breaking callers.
5. Add or retain unit tests beside each extracted feature. Run `testDebugUnitTest` and `assembleDebug` for every phase.
6. Work on a dedicated feature branch. Do not replace or rewrite the whole app for a single feature.
7. Merge a phase only after its build is green and its diff has been reviewed.

## Feature ownership map

| Feature | Target file(s) | Current phase |
| --- | --- | --- |
| Subtitle parsing, cue model, cue timing and import | `Subtitles.kt` | Phase 1: cue-shift helper extracted from ToolPanel.kt |
| Video cutting and splitting | `VideoCut.kt` | Phase 2: split/trim calculations extracted |
| Timeline mapping and playback timing | `TimelineMapping.kt` | Planned |
| Transitions | `Transitions.kt` | Phase 5: transition envelope logic extracted and unit-tested |
| Audio processing | `AudioEditor.kt` | Phase 4: PCM processing extracted |
| Video filters and color adjustments | `VideoFilters.kt` | Planned |
| Text styling and animated title primitives | `TextOverlay.kt` | Phase 8: text overlay primitives extracted |
| Export pipeline and output settings | `VideoExport.kt` | Phase 9: output dimension resolver extracted and tested |
| Export audio tracks and silence alignment | `ExportAudioTracks.kt` | Phase 10: WAV silence-track generation and stale-track cleanup extracted |
| Project persistence and recovery | `ProjectStorage.kt` | Phase 7: clip JSON serialization/restoration extracted |

## Phase 1 — Subtitles
- `SubtitleCue`, SRT parsing, subtitle import and cue shifting are owned by `Subtitles.kt`.
- `ToolPanel.kt` remains responsible for rendering subtitle controls only.
- `SrtParserTest.kt` and `SubtitleCueShiftTest.kt` protect parsing and timing behavior.
- No unrelated editor features are changed in this phase.

## Completion policy
A feature is considered complete only when its implementation, UI connection, edge-case tests, and device/build validation are complete. A green APK build alone does not prove every feature works on every device.

## Phase 2 — Video cutting
- `VideoCut.kt` owns the pure clip-splitting calculations and result model.
- Existing editor actions in `Actions.kt` keep their signatures and call the extracted functions, so UI behavior is unchanged.
- `ClipSplitTest.kt` continues to cover valid cuts, edge limits, invalid input, and minimum segment size.
- The extraction intentionally leaves timeline mutation and preview synchronization in `EditorCtx` actions until those responsibilities can be separated without changing behavior.

## Phase 3 — Timeline mapping
- `TimelineMapping.kt` owns the pure source-timeline to output-timeline conversion and segment model.
- `EditorCtx` and export actions retain their existing public-in-module call sites.
- Existing `TimelineExportMappingTest.kt` remains the regression suite for speed-aware position mapping.
- UI scroll, zoom state, and player seeking remain in `EditorCtx` because they depend on live Compose/player state.

## Phase 4 — Audio processing
- `AudioEditor.kt` owns `AudioFxProcessor`, the PCM audio processing unit used for clip gain, EQ, noise gate, and fade envelopes.
- Export orchestration and audio-track selection remain in `Actions.kt` / `EditorCtx` for now; this phase changes no call signatures.
- The processor is moved verbatim to minimize behavioral risk; validation is performed by the existing app unit-test and assemble workflow.

## Phase 5 — Transitions
- `Transitions.kt` resolves transition selection, fade durations, white/black fade mode, and opacity into a small immutable envelope.
- Export effect construction consumes that envelope without changing the existing editor controls.
- `TransitionEnvelopeTest.kt` covers black/white transitions, fast fades, fade precedence, and invalid opacity/durations.

## Phase 6 — Video filters
- `VideoFilters.kt` owns the Media3 effect construction for built-in looks, color filters, brightness, contrast, saturation, and blur.
- `Fx.kt` continues to compose filter effects with geometry, overlays, keyframes, and export effects.
- The function signature remains unchanged, so preview and export call sites continue using the same clip settings.

## Phase 7 — Project storage
- `ProjectStorage.kt` owns clip-to-JSON serialization, safe restoration/clamping of clip edit settings, and validation of project-owned sidecar assets.
- `Project.kt` retains project lifecycle, autosave orchestration, UI state, and filesystem transaction management.
- The existing project JSON keys and version remain unchanged to preserve backward compatibility.

## Phase 8 — Text overlays
- `TextOverlay.kt` owns styled text spans, static text placement, animated text behavior, and relative presentation-time tracking.
- `Fx.kt` retains overlay composition with image stickers, drawings, frames, subtitles, and watermark so the existing export composition remains unchanged.
- The helper signatures are preserved for existing callers.

## Phase 9 — Export settings
- `VideoExport.kt` owns the pure output-dimension resolver for 720p, 1080p, and 4K, including aspect-ratio fallback and even encoder dimensions.
- `Fx.kt` retains the Media3 composition/export orchestration while delegating output sizing to the module.
- `ExportDimensionsTest.kt` covers portrait, landscape, square, 4K, fallback orientation, and even dimensions.


## Phase 10 — Export audio tracks
- `ExportAudioTracks.kt` owns creation of correctly structured mono 16-bit PCM WAV silence tracks used to align music, sound effects, and voice-over on the export timeline.
- It also owns cleanup of stale silence WAV files from interrupted exports.
- `Actions.kt` retains export composition orchestration and calls the extracted helpers without changing timing or naming behavior.
- `ExportAudioTracksTest.kt` validates the WAV container header, sample format, payload size, and duration clamping.


## Phase 11 — Interface isolation
- Moved the complete Compose editor presentation source into `interface/EditorInterface.kt` without changing its package or composable declarations.
- Added `docs/INTERFACE_CHANGE_CONTRACT.md` as the dedicated interface-only design/change guide.
- Feature logic, data models, project persistence, timeline mapping, and export behavior remain in their existing feature modules.
- This is a source-boundary refactor only; no runtime feature behavior or visual layout is intentionally changed.


## Phase 15 — Video reverse
- `ReverseVideo.kt` creates a reverse-ordered video-only intermediate from the selected trim range using the maintained FFmpegKit Android engine.
- The source clip's original audio is intentionally omitted for a reversed clip; music and voice-over tracks remain separate and continue through the normal export composition.
- Reverse state is stored in the project JSON. Subtitle cue positions, fade direction, keyframe endpoints, and freeze-frame position are mirrored for the reversed timeline.
- Reverse processing is chunked to reduce peak memory use and limited to 30 seconds per clip; longer clips must be trimmed or split first.
- When reverse is enabled, a cached reversed preview is generated asynchronously and loaded into ExoPlayer; the final export reuses the same cached reverse intermediate.
- `ReverseVideoTest.kt` covers segment partitioning and FFmpeg command construction.
