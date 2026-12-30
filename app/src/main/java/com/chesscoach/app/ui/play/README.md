# Play & Review UI (`ui/play/`)

- `PlayReviewScreen.kt` — screen shell, top/bottom bars, progress/preview/safety banners, Ask tray slot.
- `PlayReviewContract.kt` — immutable UI state + action interface decoupling UI from `ChessCoachViewModel`.
- `CoachReviewPanel.kt` — Coach overlay header, move review card, top-3 moves, expandable sections.
- `SummaryPanel.kt` — full game summary & side accuracy breakdowns.
- `MovesPanel.kt` — move list & variation side-line rows.
- `EvalPvWidgets.kt` — eval comparison card & step-by-step PV list.
- `AskPanel.kt` — Ask chat feed & hoisted `AskQuestionTray` (rendered in `StudioScaffold.bottomBar`).
- `PlayReviewSheets.kt`, `MatchModeSheets.kt`, `ExampleGamesDialog.kt` — modal sheets & dialogs.
