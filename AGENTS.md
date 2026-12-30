# Chess Coach — AI Routing & Architecture Guide

Read this file first before editing the repository. It maps every task directly to the exact small slice of files responsible, so you only inspect and modify relevant code.

## Layered Architecture (Strict One-Way Flow)

```text
Compose UI (ui/*)
    → Coordinator & Domain Controllers (ChessCoachViewModel.kt, state/*)
        → Typed UI Bridge (nativebridge/* ↔ app/src/main/cpp/bridge/*)
            → Concrete C++17 Core (core/*)
```

- **Concrete Core (`core/`)**: Permanent, pure C++17 foundation. Zero Android, JNI, JSON, or Compose dependencies. Root `*.hpp` files are thin compatibility forwarding headers for `Makefile`, `tests/`, and `tools/`.
- **Swappable Bridge (`app/src/main/cpp/bridge/`, `nativebridge/`)**: All JSON serialization, snapshot formatting, and JNI symbol dispatch live here. Controllers use typed Kotlin gateways (`EngineBridge`, `GameBridge`, `ReviewBridge`, `AskBridge`, `ImportBridge`, `LearnBridge`, `TrainBridge`, `ProgressBridge`) instead of raw JSON strings.
- **Modular State (`ChessCoachViewModel.kt`, `state/`)**: `ChessCoachViewModel` is a thin coordinator exposing `StateFlow`s and delegating work to 7 focused domain controllers backed by a single `SessionStateHolder` and 3-lane `EngineRuntime`.
- **Modular UI (`ui/*`)**: Feature-sliced Compose screens, panels, sheets, dialogs, and shared primitives.

## Task → Exact Files Routing Map

| If you are modifying... | Open ONLY these files | Do NOT touch |
| :--- | :--- | :--- |
| Chess rules, SAN/PGN, SEE, legal moves | `core/engine/board.hpp` | `ui/*`, `state/*` |
| Stockfish UCI pipe / options / restarts | `core/engine/uci.hpp`, `core/session/managed_engine.hpp` | `ui/*` |
| Opening book lookup | `core/engine/book.hpp`, `app/src/main/assets/openings/` | `ui/*` |
| PGN/FEN parser | `core/engine/import.hpp` | `ui/*` |
| Tactics, threats, pins, mate patterns, sacrifices | `core/coaching/tactics_helpers.hpp`, `core/coaching/tactics_analysis.hpp` | `ui/*` |
| Move grading (Brilliant/Great/Blunder/accuracy) | `core/coaching/coach_classification.hpp`, `core/coaching/coach_review.hpp` | `ui/*` |
| Glossary, themes, teaching tips | `core/coaching/knowledge.hpp`, `core/coaching/teach.hpp` | `ui/*` |
| Lessons / Puzzles / Quiz / Progress math | `core/learning/{lessons,puzzles,puzzles_data,quiz,progress,report}.hpp` | `ui/*` |
| Ask Q&A intent parser & answers | `core/learning/ask_{parser,static,engine}.hpp`, `app/src/main/cpp/bridge/bridge_ask.hpp` | unrelated UI tabs |
| Session state, tree, previews, arrows, summary | `core/session/{tree,session_types,session_state,session_coaching}.hpp` | `ui/*` |
| C++ JSON snapshot or review payload fields | `app/src/main/cpp/bridge/bridge_snapshot.hpp`, `app/src/main/cpp/json_util.hpp`, matching `nativebridge/*Models.kt` | `core/*` |
| JNI native endpoints | `app/src/main/cpp/native_bridge.cpp`, `app/src/main/cpp/bridge/bridge_*.hpp`, `nativebridge/NativeBridge.kt`, `nativebridge/TypedBridge.kt` | `core/*` |
| Kotlin DTOs & JSON parsers | `nativebridge/{JsonExt,GameModels,CoachingModels,LearningModels,BridgeParser}.kt` | `core/*`, `ui/*` |
| Board gestures, move submit, safety net, variations, previews | `state/GameBoardController.kt` | `core/learning/*`, `ui/train/*` |
| Engine lifecycle, live/full review, hints, auto-hint, threats | `state/EngineReviewController.kt` | `ui/learn/*`, `ui/progress/*` |
| Ask chat state & dispatch | `state/AskController.kt` | `ui/play/MovesPanel.kt` |
| Puzzles, quizzes, drill decks, guided review state | `state/TrainController.kt` | `ui/play/*`, `ui/settings/*` |
| Lesson loading & completion state | `state/LearnController.kt` | `ui/play/*`, `ui/train/*` |
| Progress stats & focus goal calculation | `state/ProgressController.kt` | `ui/play/*` |
| Settings sync, PGN/FEN import, backup ZIP | `state/SettingsLibraryController.kt`, `data/{SettingsStore,GameStore,DrillDeckStore,BackupManager}.kt` | `core/*` |
| Play & Review screen shell, top/bottom bars, banners | `ui/play/PlayReviewScreen.kt`, `ui/play/PlayReviewContract.kt` | `core/*` |
| Coach review card, top-3 moves, expandable sections | `ui/play/CoachReviewPanel.kt`, `ui/play/EvalPvWidgets.kt` | `ui/play/AskPanel.kt` |
| Summary panel | `ui/play/SummaryPanel.kt` | other panels |
| Moves tree & side lines | `ui/play/MovesPanel.kt` | other panels |
| Ask panel & bottom question tray | `ui/play/AskPanel.kt` | other panels |
| New Game / Saved Games / Match Mode / Examples sheets | `ui/play/{PlayReviewSheets,MatchModeSheets,ExampleGamesDialog}.kt` | `core/*` |
| Train hub & drills UI | `ui/train/{TrainScreen,TrainContract,PuzzlesPanel,QuizPanel,DeckOverview,MistakeDeckPanel,ThreatDeckPanel,OpeningRepairPanel,GuidedReviewDialog}.kt` | `ui/play/*` |
| Learn browser & lesson reader UI | `ui/learn/{LearnScreen,LearnContract}.kt` | `ui/train/*` |
| Progress dashboard UI | `ui/progress/{ProgressScreen,ProgressContract}.kt` | `ui/play/*` |
| Settings cards, theme picker, licenses | `ui/settings/{SettingsScreen,SettingsComponents,SettingsContract,LicensesDialog}.kt` | `core/*` |
| Chess board canvas, move slides, arrows, promotion | `ui/components/{ChessBoardCanvas,BoardTransition,BoardPreviews,ArrowLayers,BoardEffects,PieceSetRegistry,BoardUtils}.kt` | `core/*` |
| Shared Studio layout, top/bottom bars, insets | `ui/studio/{StudioScaffold,StudioBoardStage,StudioPrimitives}.kt` | `core/*` |
| Themes, surfaces & invariant metrics | `ui/theme/{Theme,ThemeSpec,ThemeRegistry,SurfaceRenderer,StudioMetrics}.kt` | `core/*` |
| Home hub, routes & feature registry | `ui/home/HomeScreen.kt`, `ui/navigation/{AppRoute,AppNavigator,FeatureRegistry}.kt` | `core/*` |
| App host, snackbar offsets, import/export dialogs | `MainActivity.kt` | `core/*` |

## Non-Negotiable Rules

1. **Keep `core/` pure**: Never add Android, JNI, JSON, or UI imports inside `core/`.
2. **Keep layout & theme contracts locked**: Never hardcode hex colors in Composables (use `LocalThemeSpec.current` / `MaterialTheme.colorScheme`). Never break `StudioMetrics` spacing or `48.dp` minimum touch targets.
3. **Preserve unified edge-to-edge insets**: Keep `WindowInsets.navigationBars.union(WindowInsets.ime)` handling in `StudioScaffold.kt` and `MainActivity.kt`.
4. **Preserve `testTag`s and `contentDescription`s** on interactive controls.
5. **Preserve 3-lane threading**: Instant state/UI/content calls run on `stateDispatcher`, analysis/review/engine Ask run on `coachDispatcher`, and engine opponent moves run on `oppDispatcher`.
6. **Never touch** `debug.keystore`, signing configs, SDK versions, or create `local.properties`.

## Verification

- **C++ core syntax/tests**: `make test` (desktop/CI) or NDK `clang++ -std=c++17 -fsyntax-only -I. tests/test_{rules,content,ask,session}.cpp`.
- **Android build**: Run `compile_applet` (builds native `arm64-v8a` + `x86_64` bridge + Kotlin/Compose APK).
