# `state/` — Domain Controllers & Runtime

9 focused domain controllers exposed directly by the slim `ChessCoachViewModel` coordinator (no flat facade mirroring):

- `GameLifecycleController.kt` — new, save, open, delete, resign, restore, match mode updates.
- `BoardInputController.kt` — tap/drag moves, promotion, safety net, navigation, variations, previews.
- `EngineLifecycleController.kt` — Stockfish start/restart, engine status, opponent move loop.
- `ReviewAnalysisController.kt` — live eval, full game review, mistake harvest, hints, threats, top-3 analysis.
- `AskController.kt` — structured Ask coach chat history & dispatch.
- `TrainController.kt` — puzzles, quizzes, drill decks, guided review state.
- `LearnController.kt` — lesson browser and completion state.
- `ProgressController.kt` — progress stats & focus goal calculation.
- `SettingsLibraryController.kt` — settings sync, PGN/FEN import/export, backup ZIP.

Shared infrastructure:
- `SessionStateHolder.kt` — active session snapshot + typed bridge sync.
- `EngineRuntime.kt` — 3-lane executor (`stateDispatcher`, `coachDispatcher`, `oppDispatcher`).
- `GameRecordMapper.kt` — pure `GameExportDto` ↔ `SavedGameRecord` mapper keeping `nativebridge/` and `data/` acyclic.
- `AppUiModels.kt` — `AppTab`, `PlayPanelTab`, `TrainSection`, and shared UI state types.
