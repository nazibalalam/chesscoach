# State & Domain Controllers (`state/`)

Implements Chess Coach's coordinator + domain controller architecture. `../ChessCoachViewModel.kt` wires these together and exposes immutable `StateFlow`s to Compose.

- `AppUiModels.kt` — `AppTab`, `PlayPanelTab`, `TrainSection`, pending move/safety prompts, mistake deck session model.
- `EngineRuntime.kt` — 3 dedicated single-thread lanes (`stateDispatcher`, `coachDispatcher`, `oppDispatcher`), opening asset copier, restore helper.
- `SessionStateHolder.kt` — shared reactive state container and snapshot/session guards.
- `GameBoardController.kt` — games CRUD, controller roles, board gestures, safety net, variations, previews, CvC/manual play.
- `EngineReviewController.kt` — Stockfish lifecycle, live/full review, drill harvesting, hints, auto-hint, threats, position analysis, opponent loop.
- `AskController.kt` — instant vs engine-backed Ask Q&A routing via `AskBridge`.
- `TrainController.kt` — puzzles, quizzes, mistake/threat/opening decks, guided review.
- `LearnController.kt` — lessons list, reader detail, completion.
- `ProgressController.kt` — progress refresh, single focus goal, focus outcome.
- `SettingsLibraryController.kt` — settings sync, level, PGN/FEN import, backup ZIP, action links.
