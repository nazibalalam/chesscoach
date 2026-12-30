# Chess Coach — AI Routing & Architecture Guide

Read this file first before editing the repository. It maps every task directly to the exact small slice of files responsible, so you only inspect and modify relevant code.

> **Ignore `archive/`**: Legacy root forwarding headers, old `Makefile`/`tests/`/`tools/`, `coach_terminal.hpp`, and `BridgeParser.kt` live under `archive/`. Never edit, import, or treat files in `archive/` as active code.

## Layered Architecture (Strict One-Way Flow)

```text
Compose UI (ui/*)
    → Domain Controllers directly (state/*) via slim ChessCoachViewModel coordinator
        → 100% Typed Kotlin Bridge (nativebridge/* ↔ app/src/main/cpp/bridge/*)
            → Compiled Pure C++17 Core Library (core/include/ + core/src/ → chesscoach_core)
```

- **Concrete Core (`core/`)**: Compiled `STATIC` CMake library (`chesscoach_core`). Public headers in `core/include/chesscoach/` + compiled `.cpp` units in `core/src/`. Zero Android, JNI, JSON, terminal ANSI UI, or Compose dependencies.
- **Swappable Bridge (`app/src/main/cpp/bridge/`, `nativebridge/`)**: All JNI symbol dispatch and JSON parsing live exclusively inside `nativebridge/`. `NativeBridge` and `*Parser` objects are strictly `internal` to `nativebridge/`. All outward Kotlin APIs (`EngineBridge`, `GameBridge`, `ReviewBridge`, `AskBridge`, `ImportBridge`, `LearnBridge`, `TrainBridge`, `ProgressBridge`) return 100% typed DTOs, `BridgeResult<T>`, or `BridgeOutcome<T>`.
- **Modular State (`ChessCoachViewModel.kt`, `state/`)**: `ChessCoachViewModel` is a slim (~160-line) coordinator exposing **9 focused domain controllers directly** (`game`, `board`, `engine`, `review`, `ask`, `train`, `learn`, `progress`, `settings`) with NO flat facade mirroring. Controllers share `SessionStateHolder`, 3-lane `EngineRuntime`, and pure `GameRecordMapper` (keeps `data/` and `nativebridge/` acyclic leaf packages).
- **Modular UI (`ui/*`)**: Feature-sliced Compose screens, contracts, panels, sheets, and dialogs. Each screen contract binds only to the domain controller(s) it actually uses — zero `ChessCoachViewModel` references inside feature `ui/` packages.

## Task → Exact Files Routing Map

| If you are modifying... | Open ONLY these files | Do NOT touch |
| :--- | :--- | :--- |
| Chess rules, SAN/PGN, SEE, legal moves | `core/include/chesscoach/engine/board.hpp`, `core/src/engine/board.cpp` | `ui/*`, `state/*`, `archive/*` |
| Stockfish UCI pipe / options / restarts | `core/include/chesscoach/engine/uci.hpp`, `core/src/engine/uci.cpp`, `core/include/chesscoach/session/managed_engine.hpp`, `core/src/session/managed_engine.cpp` | `ui/*`, `archive/*` |
| Opening book lookup | `core/include/chesscoach/engine/book.hpp`, `core/src/engine/book.cpp`, `app/src/main/assets/openings/` | `ui/*` |
| PGN/FEN parser | `core/include/chesscoach/engine/import.hpp`, `core/src/engine/import.cpp` | `ui/*` |
| Tactics, threats, pins, mate patterns, sacrifices | `core/include/chesscoach/coaching/tactics_{helpers,analysis}.hpp`, `core/src/coaching/tactics_{helpers,analysis}.cpp` | `ui/*` |
| Move grading (Brilliant/Great/Blunder/accuracy) | `core/include/chesscoach/coaching/coach_{classification,review}.hpp`, `core/src/coaching/coach_{classification,review}.cpp` | `ui/*` |
| Glossary, themes, teaching tips | `core/include/chesscoach/coaching/{knowledge,teach}.hpp`, `core/src/coaching/{knowledge,teach}.cpp` | `ui/*` |
| Lessons / Puzzles / Quiz / Progress / PGN report | `core/include/chesscoach/learning/{lessons,puzzles,puzzles_data,quiz,progress,report}.hpp`, `core/src/learning/*.cpp` | `ui/*` |
| Ask Q&A intent parser & answers | `core/include/chesscoach/learning/ask_{parser,static,engine}.hpp`, `core/src/learning/ask_*.cpp`, `app/src/main/cpp/bridge/bridge_ask.hpp` | unrelated UI tabs |
| Session state, tree, previews, arrows, summary | `core/include/chesscoach/session/{tree,session_types,session_state,session_coaching}.hpp`, `core/src/session/*.cpp` | `ui/*` |
| C++ JSON snapshot or review payload fields | `app/src/main/cpp/bridge/bridge_snapshot.hpp`, `app/src/main/cpp/json_util.hpp`, matching `nativebridge/*Models.kt` | `core/*` |
| JNI native endpoints | `app/src/main/cpp/native_bridge.cpp`, `app/src/main/cpp/bridge/bridge_*.hpp`, `nativebridge/NativeBridge.kt`, `nativebridge/TypedBridge.kt` | `core/*` |
| Typed Kotlin DTOs, `BridgeResult`/`BridgeOutcome`, internal parsers | `nativebridge/{JsonExt,BridgeResults,GameModels,CoachingModels,LearningModels,TypedBridge}.kt` | `core/*`, `ui/*` |
| Game save/export DTO ↔ storage record mapping | `state/GameRecordMapper.kt` | `nativebridge/*`, `data/*` |
| Game CRUD, new/open/delete/resign/restore | `state/GameLifecycleController.kt` | `core/learning/*`, `ui/train/*` |
| Board tap/drag, promo, safety net, nav, variation, preview | `state/BoardInputController.kt` | `core/learning/*`, `ui/train/*` |
| Engine start/restart & opponent move loop | `state/EngineLifecycleController.kt` | `ui/learn/*`, `ui/progress/*` |
| Live eval, full review, drill harvest, hints, threats, analysis | `state/ReviewAnalysisController.kt` | `ui/learn/*`, `ui/progress/*` |
| Ask chat state & dispatch | `state/AskController.kt` | `ui/play/MovesPanel.kt` |
| Puzzles, quizzes, drill decks, guided review state | `state/TrainController.kt` | `ui/play/*`, `ui/settings/*` |
| Lesson loading & completion state | `state/LearnController.kt` | `ui/play/*`, `ui/train/*` |
| Progress stats & focus goal calculation | `state/ProgressController.kt` | `ui/play/*` |
| Settings sync, PGN/FEN import, backup ZIP | `state/SettingsLibraryController.kt`, `data/{SettingsStore,GameStore,DrillDeckStore,BackupManager}.kt` | `core/*` |
| App shell, share intents, import/FEN dialogs | `MainActivity.kt`, `ui/app/{AppShell,ImportDialogs,ShareIntentHandler}.kt` | `core/*` |
| Play & Review screen shell, top/bottom bars, banners | `ui/play/{PlayReviewScreen,PlayReviewTopBar,PlayReviewBottomBar,PlayReviewContract}.kt` | `core/*` |
| Coach review card, top-3 moves, expandable sections, glossary dialog | `ui/play/{CoachReviewPanel,MoveReviewCard,MoveReviewSections,EvalPvWidgets}.kt` | `ui/play/AskPanel.kt` |
| Summary panel | `ui/play/SummaryPanel.kt` | other panels |
| Moves tree & side lines | `ui/play/MovesPanel.kt` | other panels |
| Ask chat feed & bottom question tray | `ui/play/{AskPanel,AskQuestionTray}.kt` | other panels |
| New Game, Saved Games, Match Mode, Examples, confirm dialogs | `ui/play/{NewGameModal,SavedGamesModal,GameConfirmDialogs,MatchModeSheets,ExampleGamesDialog}.kt` | `core/*` |
| Train hub & drills UI | `ui/train/{TrainScreen,TrainContract,PuzzlesPanel,QuizPanel,DeckOverview,MistakeDeckPanel,ThreatDeckPanel,OpeningRepairPanel,GuidedReviewDialog}.kt` | `ui/play/*` |
| Learn browser & lesson reader UI | `ui/learn/{LearnScreen,LearnContract}.kt` | `ui/train/*` |
| Progress dashboard UI | `ui/progress/{ProgressScreen,ProgressContract}.kt` | `ui/play/*` |
| Settings scroll host & focused cards | `ui/settings/{SettingsScreen,SettingsContract,SettingsComponents,CoachingSettingsCard,EngineSettingsCard,AppearanceSettingsCard,BoardArrowSettingsCard,ExperienceSettingsCards,LicensesDialog}.kt` | `core/*` |
| Chess board canvas, move slides, arrows, promotion | `ui/components/{ChessBoardCanvas,BoardTransition,BoardPreviews,ArrowLayers,BoardEffects,PieceSetRegistry,BoardUtils}.kt` | `core/*` |
| Shared Studio layout, top/bottom bars, insets | `ui/studio/{StudioScaffold,StudioBoardStage,StudioPrimitives}.kt` | `core/*` |
| Themes, surfaces & invariant metrics | `ui/theme/{Theme,ThemeSpec,ThemeRegistry,SurfaceRenderer,StudioMetrics}.kt` | `core/*` |
| Home hub, routes & feature registry | `ui/home/HomeScreen.kt`, `ui/navigation/{AppRoute,AppNavigator,FeatureRegistry}.kt` | `core/*` |

## Non-Negotiable Rules

1. **Ignore `archive/`** for all reads, searches, and edits.
2. **Keep `core/` pure**: Never add Android, JNI, JSON, terminal ANSI (`ui::`), `std::cout`, or Compose imports inside `core/`.
3. **Keep `nativebridge/` encapsulated**: Never make `NativeBridge` or `*Parser` public, and never import `org.json` outside `nativebridge/`.
4. **No flat ViewModel facade**: Feature UI contracts bind directly to the domain controller(s) they need.
5. **Keep layout & theme contracts locked**: Never hardcode hex colors in Composables (use `LocalThemeSpec.current` / `MaterialTheme.colorScheme`). Never break `StudioMetrics` spacing or `48.dp` minimum touch targets.
6. **Preserve unified edge-to-edge insets**: Keep `WindowInsets.navigationBars.union(WindowInsets.ime)` handling in `StudioScaffold.kt` and `AppShell.kt`.
7. **Preserve `testTag`s and `contentDescription`s** on interactive controls.
8. **Preserve 3-lane threading**: Instant state/UI/content calls run on `stateDispatcher`, analysis/review/engine Ask run on `coachDispatcher`, and engine opponent moves run on `oppDispatcher`.
9. **Never touch** `debug.keystore`, signing configs, SDK versions, or create `local.properties`.

## Verification

- **Android + C++ build**: Run `compile_applet` (compiles `chesscoach_core` static lib + `chesscoach_native` JNI bridge for `arm64-v8a` & `x86_64` + Kotlin/Compose APK).
